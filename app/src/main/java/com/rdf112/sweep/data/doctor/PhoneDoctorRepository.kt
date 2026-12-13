package com.rdf112.sweep.data.doctor

import android.app.ActivityManager
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.Settings
import com.rdf112.sweep.data.media.AndroidMediaFingerprintStore
import com.rdf112.sweep.data.memory.DocumentSearchRepository
import com.rdf112.sweep.domain.doctor.BatteryHealth
import com.rdf112.sweep.domain.doctor.PhoneHealthAnalyzer
import com.rdf112.sweep.domain.doctor.PhoneHealthMetrics
import com.rdf112.sweep.domain.doctor.PhoneHealthReport
import com.rdf112.sweep.domain.doctor.DoctorRepairTarget
import com.rdf112.sweep.domain.doctor.LocalDataCoverage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads only local Android system metrics and the app's local document/fingerprint indexes. */
class PhoneDoctorRepository(context: Context) {
    private val appContext = context.applicationContext
    private val documentRepository = DocumentSearchRepository(appContext)
    private val fingerprintStore = AndroidMediaFingerprintStore.getInstance(appContext)

    suspend fun diagnose(): PhoneHealthReport = withContext(Dispatchers.IO) {
        val stat = runCatching { StatFs(Environment.getExternalStorageDirectory().absolutePath) }.getOrNull()
        val storageTotal = stat?.totalBytes?.coerceAtLeast(0L) ?: 0L
        val storageFree = stat?.availableBytes?.coerceAtLeast(0L) ?: 0L

        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        runCatching { activityManager?.getMemoryInfo(memoryInfo) }
        val ramTotal = memoryInfo.totalMem.coerceAtLeast(0L)
        val ramAvailable = memoryInfo.availMem.coerceAtLeast(0L)

        val battery = readBatterySnapshot()
        val mediaSnapshot = readLocalMediaSnapshot()
        val categoryCountsResult = runCatching { documentRepository.categoryCounts() }
        val categoryCounts = categoryCountsResult.getOrDefault(emptyMap())
        val unprotectedResult = runCatching { documentRepository.unprotectedCount() }
        val unprotectedDocs = unprotectedResult.getOrDefault(0)
        val documentCoverage = when {
            categoryCountsResult.isFailure || unprotectedResult.isFailure -> LocalDataCoverage.UNAVAILABLE
            else -> LocalDataCoverage.COMPLETE_ACCESSIBLE
        }
        val metrics = PhoneHealthMetrics(
            storageTotalBytes = storageTotal,
            storageFreeBytes = storageFree,
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvailable,
            batteryPercent = battery.percent,
            batteryTemperatureCelsius = battery.temperatureCelsius,
            batteryHealth = battery.health,
            largeFileCount = mediaSnapshot.largeFileCount,
            confirmedDuplicateGroupCount = mediaSnapshot.confirmedDuplicateGroupCount,
            unprotectedIndexedDocumentCount = unprotectedDocs,
            mediaCoverage = mediaSnapshot.coverage,
            documentCoverage = documentCoverage,
        )
        PhoneHealthAnalyzer.analyze(metrics)
    }

    private data class BatterySnapshot(val percent: Int?, val temperatureCelsius: Float?, val health: BatteryHealth)

    private fun readBatterySnapshot(): BatterySnapshot {
        val manager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val propertyPercent = runCatching {
            manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
        }.getOrNull()
        val intent = runCatching { appContext.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val percent = propertyPercent ?: intent?.let {
            val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) (level * 100f / scale).toInt().coerceIn(0, 100) else null
        }
        val temperature = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            ?.takeIf { it >= 0 }?.div(10f)
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealth.GOOD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealth.OVERHEAT
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealth.DEAD
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealth.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealth.FAILURE
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealth.COLD
            else -> BatteryHealth.UNKNOWN
        }
        return BatterySnapshot(percent, temperature, health)
    }

    private data class MediaSnapshot(
        val largeFileCount: Int,
        val confirmedDuplicateGroupCount: Int,
        val coverage: LocalDataCoverage,
    )
    private data class MediaMeta(val uri: String, val sizeBytes: Long, val modifiedSec: Long)

    private fun readLocalMediaSnapshot(): MediaSnapshot {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE,
        )
        val rows = mutableListOf<MediaMeta>()
        val largeThresholdBytes = 100L * 1024L * 1024L
        var large = 0
        var wasCapped = false
        val cursor = try {
            appContext.contentResolver.query(collection, projection, null, null, "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC")
        } catch (_: SecurityException) {
            return MediaSnapshot(0, 0, LocalDataCoverage.PERMISSION_RESTRICTED)
        } catch (_: RuntimeException) {
            return MediaSnapshot(0, 0, LocalDataCoverage.UNAVAILABLE)
        } ?: return MediaSnapshot(0, 0, LocalDataCoverage.UNAVAILABLE)
        try {
            cursor.use {
                val idCol = it.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val sizeCol = it.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val modifiedCol = it.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = it.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                if (idCol >= 0 && sizeCol >= 0 && modifiedCol >= 0) {
                    while (it.moveToNext()) {
                        if (rows.size >= MAX_MEDIA_ROWS) {
                            wasCapped = true
                            break
                        }
                        val id = it.getLong(idCol)
                        val size = it.getLong(sizeCol).coerceAtLeast(0L)
                        val modified = it.getLong(modifiedCol).coerceAtLeast(0L)
                        if (size >= largeThresholdBytes) large++
                        val mime = if (mimeCol >= 0) it.getString(mimeCol).orEmpty() else ""
                        val typedCollection = when {
                            mime.startsWith("image/") -> MediaStore.Images.Media.getContentUri("external")
                            mime.startsWith("video/") -> MediaStore.Video.Media.getContentUri("external")
                            mime.startsWith("audio/") -> MediaStore.Audio.Media.getContentUri("external")
                            else -> collection
                        }
                        rows += MediaMeta(Uri.withAppendedPath(typedCollection, id.toString()).toString(), size, modified)
                    }
                }
            }
        } catch (_: SecurityException) {
            return MediaSnapshot(0, 0, LocalDataCoverage.PERMISSION_RESTRICTED)
        } catch (_: RuntimeException) {
            return MediaSnapshot(0, 0, LocalDataCoverage.UNAVAILABLE)
        }
        val expected = rows.associate { it.uri to (it.sizeBytes to it.modifiedSec) }
        val validHashes = runCatching { fingerprintStore.getValidBatch(expected) }.getOrDefault(emptyMap())
            .values.asSequence()
            .mapNotNull { entry -> entry.sha256?.takeIf(AndroidMediaFingerprintStore::isValidSha256Hex) }
            .groupingBy { it.lowercase() }
            .eachCount()
        val exactGroups = validHashes.count { (_, count) -> count > 1 }
        val mediaPermissionCoverage = readPermissionCoverage()
        val coverage = when {
            wasCapped -> LocalDataCoverage.PARTIAL
            mediaPermissionCoverage != LocalDataCoverage.COMPLETE_ACCESSIBLE -> mediaPermissionCoverage
            else -> LocalDataCoverage.COMPLETE_ACCESSIBLE
        }
        return MediaSnapshot(large, exactGroups, coverage)
    }

    private fun readPermissionCoverage(): LocalDataCoverage {
        fun granted(permission: String) = appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> {
                if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) LocalDataCoverage.COMPLETE_ACCESSIBLE
                else LocalDataCoverage.PERMISSION_RESTRICTED
            }
            Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) &&
                (!granted(Manifest.permission.READ_MEDIA_IMAGES) || !granted(Manifest.permission.READ_MEDIA_VIDEO)) -> LocalDataCoverage.PARTIAL
            !granted(Manifest.permission.READ_MEDIA_IMAGES) && !granted(Manifest.permission.READ_MEDIA_VIDEO) &&
                !granted(Manifest.permission.READ_MEDIA_AUDIO) -> LocalDataCoverage.PERMISSION_RESTRICTED
            !granted(Manifest.permission.READ_MEDIA_IMAGES) || !granted(Manifest.permission.READ_MEDIA_VIDEO) ||
                !granted(Manifest.permission.READ_MEDIA_AUDIO) -> LocalDataCoverage.PARTIAL
            else -> LocalDataCoverage.COMPLETE_ACCESSIBLE
        }
    }

    companion object {
        private const val MAX_MEDIA_ROWS = 10_000
    }
}

/** Opens only public Settings screens and tries the next documented action if an OEM omits one. */
class SystemRepairNavigator(private val context: Context) {
    fun open(target: DoctorRepairTarget): Boolean = when (target) {
        DoctorRepairTarget.STORAGE_SETTINGS -> launchFirst(
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            Intent("android.os.storage.action.MANAGE_STORAGE"),
        )
        DoctorRepairTarget.MANAGE_APPS -> launchFirst(
            Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
        )
        DoctorRepairTarget.BATTERY_SETTINGS -> launchFirst(
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
            Intent("android.intent.action.POWER_USAGE_SUMMARY"),
        )
        DoctorRepairTarget.PRIVACY_SETTINGS -> launchFirst(
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
        DoctorRepairTarget.NONE -> false
    }

    private fun launchFirst(vararg intents: Intent): Boolean {
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: android.content.ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        return false
    }
}
