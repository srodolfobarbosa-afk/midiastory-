package com.rdf112.sweep.work

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.provider.MediaStore
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rdf112.sweep.MainActivity
import com.rdf112.sweep.R
import com.rdf112.sweep.data.security.LocalCryptoVault
import com.rdf112.sweep.domain.doctor.ActiveAppProcessSample
import com.rdf112.sweep.domain.doctor.BatteryHealth
import com.rdf112.sweep.domain.doctor.BatteryHealthAnalyzer
import com.rdf112.sweep.domain.doctor.BatteryHealthAssessment
import com.rdf112.sweep.domain.doctor.BatteryTelemetrySample
import com.rdf112.sweep.domain.doctor.ProactiveNotificationKind
import com.rdf112.sweep.domain.doctor.ProactiveShieldDecision
import com.rdf112.sweep.domain.doctor.ProactiveShieldEvaluationInput
import com.rdf112.sweep.domain.doctor.ProactiveShieldEvaluator
import com.rdf112.sweep.domain.doctor.StoragePressureStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Schedules and triggers [ProactivePerformanceWorker] strictly via standard [WorkManager]
 * plus lightweight debounced recalculation on app/widget activation.
 * Never requests `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (Google Play Policy compliance).
 */
object ProactivePerformanceScheduler {
    const val UNIQUE_PERIODIC_WORK_NAME = "midiastore_proactive_performance_shield_v1"
    const val UNIQUE_RECALC_WORK_NAME = "midiastore_proactive_recalc_once_v1"
    const val CHANNEL_ID = "midiastore_proactive_shield"
    const val NOTIFICATION_ID = 3101

    internal const val VAULT_KEY_LAST_KIND = "proactive_shield_last_kind_v1"
    internal const val VAULT_KEY_LAST_EPOCH_MS = "proactive_shield_last_epoch_ms_v1"

    private const val PERIODIC_INTERVAL_HOURS = 6L
    private const val MIN_ACTIVE_RECALC_DEBOUNCE_MS = 15L * 60L * 1000L // 15 minutes
    private val lastActiveRecalcScheduledAtMs = AtomicLong(0L)

    fun schedulePeriodic(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            val constraints = Constraints.Builder().build()
            val periodicRequest = PeriodicWorkRequestBuilder<ProactivePerformanceWorker>(
                PERIODIC_INTERVAL_HOURS,
                TimeUnit.HOURS,
            )
                .setInitialDelay(1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest,
            )
        }
    }

    /**
     * Invoked when the app enters foreground or when the Jetpack Glance widget refreshes.
     * Debounced to protect battery and Android Vitals wake-lock budgets.
     */
    fun onAppOrWidgetActive(context: Context, nowEpochMs: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        schedulePeriodic(appContext)

        val previous = lastActiveRecalcScheduledAtMs.get()
        if (previous > 0L && (nowEpochMs - previous) < MIN_ACTIVE_RECALC_DEBOUNCE_MS) {
            return
        }
        if (!lastActiveRecalcScheduledAtMs.compareAndSet(previous, nowEpochMs)) {
            return
        }

        runCatching {
            val immediateRequest = OneTimeWorkRequestBuilder<ProactivePerformanceWorker>().build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_RECALC_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                immediateRequest,
            )
        }
    }
}

/**
 * Midiastore v3.1 Anti-Freeze Space Shield & Real-Time Thermal Protection (`>= 42°C`):
 * - Preventive alert at 85% storage occupied (`<= 15%` free) when real recoverable benefit exists.
 * - Urgent alert at 90% storage occupied (`<= 10%` free).
 * - Real-time thermal alert starting at `42.0°C`, surfacing recently active foreground apps
 *   strictly through official Android APIs (`BatteryManager`, `PowerManager`, `UsageStatsManager`).
 * - Strictly at most 1 actionable notification per evaluation cycle.
 */
class ProactivePerformanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val nowMs = System.currentTimeMillis()
        if (!areNotificationsPermitted(ctx)) {
            return@withContext Result.success()
        }

        val storageSnapshot = readSharedStorageBytes()
        val storageStage = ProactiveShieldEvaluator.classifyStoragePressure(
            totalBytes = storageSnapshot.first,
            availableBytes = storageSnapshot.second,
        )

        val batteryAssessment = readOfficialBatteryAndThermalAssessment(ctx, nowMs)
        if (storageStage == StoragePressureStage.HEALTHY && !batteryAssessment.isThermalAlertActive) {
            return@withContext Result.success()
        }

        val estimatedRecoverableBytes = if (storageStage != StoragePressureStage.HEALTHY) {
            estimateActionableRecoverableBytes(ctx, storageStage)
        } else {
            0L
        }

        val vault = LocalCryptoVault.getInstance(ctx)
        val lastKind = vault.getSensitiveString(ProactivePerformanceScheduler.VAULT_KEY_LAST_KIND)
            ?.let { raw -> runCatching { ProactiveNotificationKind.valueOf(raw) }.getOrNull() }
        val lastEpochMs = vault.getSensitiveLong(ProactivePerformanceScheduler.VAULT_KEY_LAST_EPOCH_MS, 0L)

        val decision = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = nowMs,
                notificationsEnabled = true,
                storageTotalBytes = storageSnapshot.first,
                storageAvailableBytes = storageSnapshot.second,
                estimatedRecoverableBytes = estimatedRecoverableBytes,
                batteryAssessment = batteryAssessment,
                lastNotificationKind = lastKind,
                lastNotificationEpochMs = lastEpochMs,
            ),
        )

        if (decision is ProactiveShieldDecision.Notify) {
            if (postSingleActionableNotification(ctx, decision)) {
                vault.putSensitiveString(ProactivePerformanceScheduler.VAULT_KEY_LAST_KIND, decision.kind.name)
                vault.putSensitiveLong(ProactivePerformanceScheduler.VAULT_KEY_LAST_EPOCH_MS, nowMs)
            }
        }

        Result.success()
    }

    private fun areNotificationsPermitted(ctx: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted &&
            runCatching { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }.getOrDefault(false)
    }

    private fun readSharedStorageBytes(): Pair<Long, Long> = runCatching {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(0L)
        val free = stat.availableBytes.coerceIn(0L, total)
        total to free
    }.getOrDefault(0L to 0L)

    private fun readOfficialBatteryAndThermalAssessment(
        ctx: Context,
        nowMs: Long,
    ): BatteryHealthAssessment {
        val batteryManager = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val capacityProp = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
        }.getOrNull()

        val stickyIntent = runCatching {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val percent = capacityProp ?: stickyIntent?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else null
        }

        val tempCelsius = stickyIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            ?.takeIf { it > 0 }
            ?.div(10f)

        val voltageMv = stickyIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            ?.takeIf { it > 0 }

        val cycleCount = stickyIntent?.getIntExtra(EXTRA_BATTERY_CYCLE_COUNT, -1)
            ?.takeIf { it >= 0 }

        val status = stickyIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val health = when (stickyIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealth.GOOD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealth.OVERHEAT
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealth.DEAD
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealth.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealth.FAILURE
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealth.COLD
            else -> BatteryHealth.UNKNOWN
        }

        val powerManager = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val systemThermalSeverity = mapSystemThermalStatus(
            runCatching { powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
                .getOrDefault(PowerManager.THERMAL_STATUS_NONE),
        )

        val preliminaryThermal = BatteryHealthAnalyzer.classifyThermalLevel(
            temperatureCelsius = tempCelsius,
            health = health,
            systemThermalSeverity = systemThermalSeverity,
        )
        val shouldInspectActiveApps = preliminaryThermal == com.rdf112.sweep.domain.doctor.ThermalProtectionLevel.ALERT_42C ||
            preliminaryThermal == com.rdf112.sweep.domain.doctor.ThermalProtectionLevel.CRITICAL_45C

        val activeApps = if (shouldInspectActiveApps) {
            queryActiveForegroundAppsOfficial(ctx, nowMs)
        } else {
            emptyList()
        }

        return BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = percent,
                temperatureCelsius = tempCelsius,
                health = health,
                isCharging = isCharging,
                voltageMillivolts = voltageMv,
                cycleCount = cycleCount,
                systemThermalSeverity = systemThermalSeverity,
                selfPackageName = ctx.packageName,
                activeForegroundApps = activeApps,
            ),
        )
    }

    private fun mapSystemThermalStatus(thermalStatus: Int): Int = when (thermalStatus) {
        PowerManager.THERMAL_STATUS_MODERATE -> BatteryHealthAnalyzer.SYSTEM_THERMAL_MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> BatteryHealthAnalyzer.SYSTEM_THERMAL_SEVERE
        PowerManager.THERMAL_STATUS_CRITICAL,
        PowerManager.THERMAL_STATUS_EMERGENCY,
        PowerManager.THERMAL_STATUS_SHUTDOWN,
        -> BatteryHealthAnalyzer.SYSTEM_THERMAL_CRITICAL
        else -> 0
    }

    private fun queryActiveForegroundAppsOfficial(
        ctx: Context,
        nowMs: Long,
    ): List<ActiveAppProcessSample> {
        if (!hasUsageStatsAccess(ctx)) return emptyList()
        val usageStatsManager = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val pm = ctx.packageManager
        val launcherPackage = resolveDefaultLauncherPackage(pm)
        val windowStartMs = nowMs - TimeUnit.MINUTES.toMillis(ACTIVE_USAGE_WINDOW_MINUTES)

        val stats = runCatching {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, windowStartMs, nowMs)
        }.getOrNull().orEmpty()

        return stats.asSequence()
            .filter { stat ->
                stat.packageName.isNotBlank() &&
                    stat.packageName != ctx.packageName &&
                    stat.packageName != launcherPackage &&
                    stat.lastTimeUsed >= windowStartMs &&
                    stat.totalTimeInForeground >= MIN_FOREGROUND_DURATION_MS
            }
            .groupBy { it.packageName }
            .mapNotNull { (pkg, entries) ->
                val totalFg = entries.sumOf { it.totalTimeInForeground.coerceAtLeast(0L) }
                val latestUsed = entries.maxOfOrNull { it.lastTimeUsed } ?: 0L
                if (totalFg <= 0L) return@mapNotNull null
                val label = runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString().trim()
                }.getOrDefault("").ifBlank { pkg }
                ActiveAppProcessSample(
                    packageName = pkg,
                    appLabel = label,
                    recentForegroundDurationMs = totalFg,
                    lastActiveEpochMs = latestUsed,
                )
            }
            .toList()
    }

    private fun resolveDefaultLauncherPackage(pm: PackageManager): String? = runCatching {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }.getOrNull()

    private fun hasUsageStatsAccess(ctx: Context): Boolean = runCatching {
        val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            ctx.packageName,
        )
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private fun hasAnyMediaReadPermission(ctx: Context): Boolean {
        fun granted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        } else {
            granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                granted(Manifest.permission.READ_MEDIA_VIDEO) ||
                (Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
        }
    }

    /**
     * Bounded, fast scan that halts immediately once [ProactiveShieldEvaluator.MIN_ACTIONABLE_RECOVERABLE_BYTES]
     * is reached so background CPU/IO remains negligible.
     */
    private fun estimateActionableRecoverableBytes(
        ctx: Context,
        stage: StoragePressureStage,
    ): Long {
        val targetBytes = ProactiveShieldEvaluator.MIN_ACTIONABLE_RECOVERABLE_BYTES
        if (!hasAnyMediaReadPermission(ctx)) {
            // If storage is urgently below 10% free and media permission was not granted yet,
            // opening Midiastore provides immediate actionable guidance (permissions + Heavy Apps Radar).
            return if (stage == StoragePressureStage.URGENT_90_OCCUPIED) targetBytes else 0L
        }

        var accumulated = 0L
        accumulated += sumLargeMediaBytesBounded(
            ctx = ctx,
            collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            minItemSizeBytes = 20L * 1024L * 1024L,
            stopAtBytes = targetBytes * 2,
        )
        if (accumulated >= targetBytes) return accumulated

        accumulated += sumLargeMediaBytesBounded(
            ctx = ctx,
            collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            minItemSizeBytes = 10L * 1024L * 1024L,
            stopAtBytes = (targetBytes * 2) - accumulated,
        )
        if (accumulated >= targetBytes) return accumulated

        accumulated += sumLargeMediaBytesBounded(
            ctx = ctx,
            collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            minItemSizeBytes = 2L * 1024L * 1024L,
            stopAtBytes = (targetBytes * 2) - accumulated,
        )
        return accumulated
    }

    private fun sumLargeMediaBytesBounded(
        ctx: Context,
        collectionUri: Uri,
        minItemSizeBytes: Long,
        stopAtBytes: Long,
    ): Long {
        if (stopAtBytes <= 0L) return 0L
        var total = 0L
        val projection = arrayOf(MediaStore.MediaColumns.SIZE)
        val selection = "${MediaStore.MediaColumns.SIZE} >= ?"
        val selectionArgs = arrayOf(minItemSizeBytes.toString())
        val sortOrder = "${MediaStore.MediaColumns.SIZE} DESC"
        runCatching {
            ctx.contentResolver.query(collectionUri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                var scanned = 0
                while (cursor.moveToNext() && scanned < MAX_CURSOR_ROWS_PER_QUERY && total < stopAtBytes) {
                    total += cursor.getLong(0).coerceAtLeast(0L)
                    scanned++
                }
            }
        }
        return total
    }

    private fun postSingleActionableNotification(
        ctx: Context,
        decision: ProactiveShieldDecision.Notify,
    ): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        val channel = NotificationChannel(
            ProactivePerformanceScheduler.CHANNEL_ID,
            ctx.getString(R.string.proactive_shield_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = ctx.getString(R.string.proactive_shield_channel_desc)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)

        val locale = ctx.resources.configuration.locales[0] ?: Locale.getDefault()
        val recoverableFormatted = Formatter.formatFileSize(ctx, decision.estimatedRecoverableBytes)

        val (title, body, openDoctor) = when (decision.kind) {
            ProactiveNotificationKind.STORAGE_PREVENTIVE_85 -> Triple(
                ctx.getString(R.string.proactive_storage_preventive_title, decision.freeStoragePercent),
                ctx.getString(R.string.proactive_storage_preventive_body, recoverableFormatted),
                false,
            )
            ProactiveNotificationKind.STORAGE_URGENT_90 -> Triple(
                ctx.getString(R.string.proactive_storage_urgent_title),
                ctx.getString(
                    R.string.proactive_storage_urgent_body,
                    decision.freeStoragePercent,
                    recoverableFormatted,
                ),
                false,
            )
            ProactiveNotificationKind.THERMAL_PROTECTION_42C -> {
                val tempLabel = decision.temperatureCelsius?.let {
                    String.format(locale, "%.1f°C", it)
                } ?: "42°C+"
                val appsList = decision.topActiveApps
                    .map { it.appLabel.ifBlank { it.packageName } }
                    .filter(String::isNotBlank)
                    .take(3)
                val bodyText = if (appsList.isNotEmpty()) {
                    ctx.getString(R.string.proactive_thermal_alert_body_apps, appsList.joinToString(", "))
                } else {
                    ctx.getString(R.string.proactive_thermal_alert_body_generic)
                }
                Triple(
                    ctx.getString(R.string.proactive_thermal_alert_title, tempLabel),
                    bodyText,
                    true,
                )
            }
        }

        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openDoctor) {
                putExtra("open_phone_doctor", true)
            } else {
                putExtra("open_tab", "clean")
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            ctx,
            ProactivePerformanceScheduler.NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val priority = if (decision.kind == ProactiveNotificationKind.STORAGE_URGENT_90) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(ctx, ProactivePerformanceScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_apple_clean)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            nm.notify(ProactivePerformanceScheduler.NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val EXTRA_BATTERY_CYCLE_COUNT = "android.os.extra.CYCLE_COUNT"
        const val ACTIVE_USAGE_WINDOW_MINUTES = 30L
        const val MIN_FOREGROUND_DURATION_MS = 15_000L
        const val MAX_CURSOR_ROWS_PER_QUERY = 600
    }
}
