package com.rdf112.sweep.domain.doctor

data class PhoneHealthMetrics(
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val ramTotalBytes: Long,
    val ramAvailableBytes: Long,
    val batteryPercent: Int?,
    val batteryTemperatureCelsius: Float?,
    val batteryHealth: BatteryHealth,
    val largeFileCount: Int,
    val confirmedDuplicateGroupCount: Int,
    val unprotectedIndexedDocumentCount: Int,
    val mediaCoverage: LocalDataCoverage,
    val documentCoverage: LocalDataCoverage,
)

enum class LocalDataCoverage { COMPLETE_ACCESSIBLE, PARTIAL, PERMISSION_RESTRICTED, UNAVAILABLE }

enum class BatteryHealth { UNKNOWN, GOOD, OVERHEAT, DEAD, OVER_VOLTAGE, FAILURE, COLD }

enum class DoctorRepairTarget {
    STORAGE_SETTINGS,
    MANAGE_APPS,
    BATTERY_SETTINGS,
    PRIVACY_SETTINGS,
    NONE,
}

enum class DoctorDiagnosticCode {
    STORAGE_LOW,
    LARGE_FILES,
    CONFIRMED_DUPLICATES,
    RAM_PRESSURE,
    BATTERY_LOW,
    BATTERY_HOT,
    BATTERY_HEALTH,
    UNPROTECTED_DOCUMENTS,
}

data class PhoneDoctorDiagnostic(
    val code: DoctorDiagnosticCode,
    val priority: Int,
    val repairTarget: DoctorRepairTarget,
    val quantity: Int? = null,
)

data class PhoneHealthReport(
    val score: Int,
    val metrics: PhoneHealthMetrics,
    val diagnostics: List<PhoneDoctorDiagnostic>,
    val completedAtMillis: Long,
)

/** Deterministic score from current local measurements; it is a device snapshot, not a medical claim. */
object PhoneHealthAnalyzer {
    fun analyze(metrics: PhoneHealthMetrics, nowMillis: Long = System.currentTimeMillis()): PhoneHealthReport {
        val diagnostics = buildList {
            val storageRatio = if (metrics.storageTotalBytes > 0L) {
                metrics.storageFreeBytes.toDouble() / metrics.storageTotalBytes
            } else 1.0
            if (storageRatio < 0.05) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.STORAGE_LOW, 100, DoctorRepairTarget.STORAGE_SETTINGS))
            else if (storageRatio < 0.12) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.STORAGE_LOW, 90, DoctorRepairTarget.STORAGE_SETTINGS))
            if (metrics.batteryHealth !in setOf(BatteryHealth.UNKNOWN, BatteryHealth.GOOD)) {
                add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.BATTERY_HEALTH, 95, DoctorRepairTarget.BATTERY_SETTINGS))
            }
            metrics.batteryTemperatureCelsius?.takeIf { it >= BatteryHealthAnalyzer.THERMAL_ALERT_THRESHOLD_CELSIUS }?.let {
                add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.BATTERY_HOT, 90, DoctorRepairTarget.BATTERY_SETTINGS))
            }
            metrics.batteryPercent?.takeIf { it <= 15 }?.let {
                add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.BATTERY_LOW, 80, DoctorRepairTarget.BATTERY_SETTINGS, it))
            }
            val ramRatio = if (metrics.ramTotalBytes > 0L) {
                metrics.ramAvailableBytes.toDouble() / metrics.ramTotalBytes
            } else 1.0
            if (ramRatio < 0.10) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.RAM_PRESSURE, 75, DoctorRepairTarget.MANAGE_APPS))
            if (metrics.largeFileCount > 0) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.LARGE_FILES, 65, DoctorRepairTarget.STORAGE_SETTINGS, metrics.largeFileCount))
            if (metrics.confirmedDuplicateGroupCount > 0) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.CONFIRMED_DUPLICATES, 60, DoctorRepairTarget.STORAGE_SETTINGS, metrics.confirmedDuplicateGroupCount))
            if (metrics.unprotectedIndexedDocumentCount > 0) add(PhoneDoctorDiagnostic(DoctorDiagnosticCode.UNPROTECTED_DOCUMENTS, 55, DoctorRepairTarget.PRIVACY_SETTINGS, metrics.unprotectedIndexedDocumentCount))
        }.sortedByDescending(PhoneDoctorDiagnostic::priority).take(4)

        var penalty = 0
        val storageRatio = if (metrics.storageTotalBytes > 0L) metrics.storageFreeBytes.toDouble() / metrics.storageTotalBytes else 1.0
        penalty += when {
            storageRatio < 0.05 -> 30
            storageRatio < 0.12 -> 20
            storageRatio < 0.20 -> 10
            else -> 0
        }
        val ramRatio = if (metrics.ramTotalBytes > 0L) metrics.ramAvailableBytes.toDouble() / metrics.ramTotalBytes else 1.0
        penalty += when {
            ramRatio < 0.10 -> 18
            ramRatio < 0.20 -> 10
            else -> 0
        }
        penalty += when {
            metrics.batteryPercent != null && metrics.batteryPercent <= 10 -> 12
            metrics.batteryPercent != null && metrics.batteryPercent <= 20 -> 7
            else -> 0
        }
        if ((metrics.batteryTemperatureCelsius ?: 0f) >= BatteryHealthAnalyzer.THERMAL_ALERT_THRESHOLD_CELSIUS || metrics.batteryHealth !in setOf(BatteryHealth.UNKNOWN, BatteryHealth.GOOD)) penalty += 15
        penalty += (metrics.largeFileCount.coerceAtMost(10) * 2)
        penalty += (metrics.confirmedDuplicateGroupCount.coerceAtMost(8) * 2)
        penalty += (metrics.unprotectedIndexedDocumentCount.coerceAtMost(10))

        return PhoneHealthReport(
            score = (100 - penalty).coerceIn(0, 100),
            metrics = metrics,
            diagnostics = diagnostics,
            completedAtMillis = nowMillis,
        )
    }
}
