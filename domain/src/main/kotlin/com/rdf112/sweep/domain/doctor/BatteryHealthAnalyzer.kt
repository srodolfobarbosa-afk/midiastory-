package com.rdf112.sweep.domain.doctor

/**
 * Sample of a user-facing app recently active in the foreground, obtained strictly from
 * official Android public APIs (e.g. UsageStatsManager when PACKAGE_USAGE_STATS is granted).
 */
data class ActiveAppProcessSample(
    val packageName: String,
    val appLabel: String,
    val recentForegroundDurationMs: Long,
    val lastActiveEpochMs: Long,
)

/**
 * Pure domain snapshot of official Android BatteryManager + PowerManager thermal signals.
 * Never fabricates capacity wear or hidden kernel metrics when the OEM omits them.
 */
data class BatteryTelemetrySample(
    val levelPercent: Int?,
    val temperatureCelsius: Float?,
    val health: BatteryHealth = BatteryHealth.UNKNOWN,
    val isCharging: Boolean = false,
    val voltageMillivolts: Int? = null,
    val cycleCount: Int? = null,
    val systemThermalSeverity: Int = 0,
    val selfPackageName: String? = null,
    val activeForegroundApps: List<ActiveAppProcessSample> = emptyList(),
)

enum class ThermalProtectionLevel {
    NORMAL,
    WARM,
    ALERT_42C,
    CRITICAL_45C,
}

/**
 * Honest, Play-Policy-compliant actions. Never promises placebo "CPU cooling" or "RAM killing".
 */
enum class BatteryActionCode {
    REVIEW_ACTIVE_APPS_IN_SETTINGS,
    PAUSE_CHARGING_WHILE_HOT,
    OPEN_SYSTEM_BATTERY_USAGE,
    INSPECT_HARDWARE_BATTERY_STATUS,
}

data class BatteryHealthAssessment(
    val healthScore: Int,
    val thermalLevel: ThermalProtectionLevel,
    val isThermalAlertActive: Boolean,
    val normalizedLevelPercent: Int?,
    val temperatureCelsius: Float?,
    val normalizedVoltageMillivolts: Int?,
    val reportedCycleCount: Int?,
    val topActiveApps: List<ActiveAppProcessSample>,
    val recommendedActions: List<BatteryActionCode>,
)

/**
 * Deterministic, placebo-free battery and thermal analyzer for Midiastore v3.1+.
 * Triggers real-time thermal protection starting at 42.0°C and surfaces active apps
 * reported by official system APIs without background task-killing claims.
 */
object BatteryHealthAnalyzer {
    const val WARM_THRESHOLD_CELSIUS: Float = 39.0f
    const val THERMAL_ALERT_THRESHOLD_CELSIUS: Float = 42.0f
    const val THERMAL_CRITICAL_THRESHOLD_CELSIUS: Float = 45.0f

    const val SYSTEM_THERMAL_MODERATE: Int = 2
    const val SYSTEM_THERMAL_SEVERE: Int = 3
    const val SYSTEM_THERMAL_CRITICAL: Int = 4

    private const val MIN_PLAUSIBLE_TEMP_CELSIUS: Float = -30.0f
    private const val MAX_PLAUSIBLE_TEMP_CELSIUS: Float = 95.0f
    private const val MAX_TOP_ACTIVE_APPS: Int = 3

    fun analyze(sample: BatteryTelemetrySample): BatteryHealthAssessment {
        val safePercent = sample.levelPercent?.takeIf { it in 0..100 }
        val safeTemp = sample.temperatureCelsius?.takeIf {
            !it.isNaN() && it in MIN_PLAUSIBLE_TEMP_CELSIUS..MAX_PLAUSIBLE_TEMP_CELSIUS
        }
        val safeVoltageMv = normalizeVoltageMillivolts(sample.voltageMillivolts)
        val safeCycleCount = sample.cycleCount?.takeIf { it >= 0 }

        val thermalLevel = classifyThermalLevel(
            temperatureCelsius = safeTemp,
            health = sample.health,
            systemThermalSeverity = sample.systemThermalSeverity,
        )
        val thermalAlertActive = thermalLevel == ThermalProtectionLevel.ALERT_42C ||
            thermalLevel == ThermalProtectionLevel.CRITICAL_45C

        val topActiveApps = sample.activeForegroundApps
            .asSequence()
            .filter { it.packageName.isNotBlank() && it.recentForegroundDurationMs > 0L }
            .filterNot { sample.selfPackageName != null && it.packageName == sample.selfPackageName }
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<ActiveAppProcessSample> { it.recentForegroundDurationMs }
                    .thenByDescending { it.lastActiveEpochMs }
                    .thenBy { it.packageName },
            )
            .take(MAX_TOP_ACTIVE_APPS)
            .toList()

        val actions = buildList {
            if (thermalAlertActive) {
                if (sample.isCharging) {
                    add(BatteryActionCode.PAUSE_CHARGING_WHILE_HOT)
                }
                if (topActiveApps.isNotEmpty()) {
                    add(BatteryActionCode.REVIEW_ACTIVE_APPS_IN_SETTINGS)
                }
                add(BatteryActionCode.OPEN_SYSTEM_BATTERY_USAGE)
            } else if (safePercent != null && safePercent <= 15 && !sample.isCharging) {
                add(BatteryActionCode.OPEN_SYSTEM_BATTERY_USAGE)
            }

            if (sample.health in setOf(BatteryHealth.DEAD, BatteryHealth.OVER_VOLTAGE, BatteryHealth.FAILURE)) {
                add(BatteryActionCode.INSPECT_HARDWARE_BATTERY_STATUS)
                if (BatteryActionCode.OPEN_SYSTEM_BATTERY_USAGE !in this) {
                    add(BatteryActionCode.OPEN_SYSTEM_BATTERY_USAGE)
                }
            }
        }

        val score = computeDeterministicScore(
            percent = safePercent,
            thermalLevel = thermalLevel,
            health = sample.health,
            isCharging = sample.isCharging,
            cycleCount = safeCycleCount,
        )

        return BatteryHealthAssessment(
            healthScore = score,
            thermalLevel = thermalLevel,
            isThermalAlertActive = thermalAlertActive,
            normalizedLevelPercent = safePercent,
            temperatureCelsius = safeTemp,
            normalizedVoltageMillivolts = safeVoltageMv,
            reportedCycleCount = safeCycleCount,
            topActiveApps = topActiveApps,
            recommendedActions = actions,
        )
    }

    fun classifyThermalLevel(
        temperatureCelsius: Float?,
        health: BatteryHealth,
        systemThermalSeverity: Int = 0,
    ): ThermalProtectionLevel {
        if (
            health == BatteryHealth.OVERHEAT ||
            (temperatureCelsius != null && temperatureCelsius >= THERMAL_CRITICAL_THRESHOLD_CELSIUS) ||
            systemThermalSeverity >= SYSTEM_THERMAL_CRITICAL
        ) {
            return ThermalProtectionLevel.CRITICAL_45C
        }
        if (
            (temperatureCelsius != null && temperatureCelsius >= THERMAL_ALERT_THRESHOLD_CELSIUS) ||
            systemThermalSeverity >= SYSTEM_THERMAL_SEVERE
        ) {
            return ThermalProtectionLevel.ALERT_42C
        }
        if (
            (temperatureCelsius != null && temperatureCelsius >= WARM_THRESHOLD_CELSIUS) ||
            systemThermalSeverity >= SYSTEM_THERMAL_MODERATE
        ) {
            return ThermalProtectionLevel.WARM
        }
        return ThermalProtectionLevel.NORMAL
    }

    private fun normalizeVoltageMillivolts(rawVoltage: Int?): Int? {
        if (rawVoltage == null || rawVoltage <= 0) return null
        return when {
            rawVoltage in 2..10 -> rawVoltage * 1_000
            rawVoltage in 2_000..10_000 -> rawVoltage
            else -> null
        }
    }

    private fun computeDeterministicScore(
        percent: Int?,
        thermalLevel: ThermalProtectionLevel,
        health: BatteryHealth,
        isCharging: Boolean,
        cycleCount: Int?,
    ): Int {
        var penalty = 0
        penalty += when (thermalLevel) {
            ThermalProtectionLevel.CRITICAL_45C -> if (isCharging) 35 else 30
            ThermalProtectionLevel.ALERT_42C -> if (isCharging) 22 else 18
            ThermalProtectionLevel.WARM -> 6
            ThermalProtectionLevel.NORMAL -> 0
        }
        penalty += when (health) {
            BatteryHealth.DEAD, BatteryHealth.FAILURE -> 40
            BatteryHealth.OVER_VOLTAGE -> 30
            BatteryHealth.OVERHEAT -> 25
            BatteryHealth.COLD -> 12
            BatteryHealth.GOOD, BatteryHealth.UNKNOWN -> 0
        }
        if (percent != null && !isCharging) {
            penalty += when {
                percent <= 10 -> 12
                percent <= 15 -> 6
                else -> 0
            }
        }
        if (cycleCount != null) {
            penalty += when {
                cycleCount >= 800 -> 12
                cycleCount >= 500 -> 6
                else -> 0
            }
        }
        return (100 - penalty).coerceIn(0, 100)
    }
}

enum class StoragePressureStage {
    HEALTHY,
    PREVENTIVE_85_OCCUPIED,
    URGENT_90_OCCUPIED,
}

enum class ProactiveNotificationKind {
    STORAGE_PREVENTIVE_85,
    STORAGE_URGENT_90,
    THERMAL_PROTECTION_42C,
}

enum class ProactiveSuppressionReason {
    NOTIFICATIONS_DISABLED,
    NO_THRESHOLD_REACHED,
    NO_ACTIONABLE_BENEFIT,
    COOLDOWN_ACTIVE,
}

data class ProactiveShieldEvaluationInput(
    val nowEpochMs: Long,
    val notificationsEnabled: Boolean,
    val storageTotalBytes: Long,
    val storageAvailableBytes: Long,
    val estimatedRecoverableBytes: Long,
    val batteryAssessment: BatteryHealthAssessment,
    val lastNotificationKind: ProactiveNotificationKind? = null,
    val lastNotificationEpochMs: Long = 0L,
)

sealed interface ProactiveShieldDecision {
    data class Notify(
        val kind: ProactiveNotificationKind,
        val usedStoragePercent: Int,
        val freeStoragePercent: Int,
        val estimatedRecoverableBytes: Long,
        val temperatureCelsius: Float?,
        val topActiveApps: List<ActiveAppProcessSample>,
    ) : ProactiveShieldDecision

    data class Suppress(val reason: ProactiveSuppressionReason) : ProactiveShieldDecision
}

/**
 * Pure domain anti-freeze & thermal shield policy:
 * - Preventive alert at >= 85% occupied (<= 15% free).
 * - Urgent alert at >= 90% occupied (<= 10% free).
 * - Real-time thermal alert at >= 42.0°C.
 * - Strictly at most 1 actionable notification per evaluation, gated by real benefit and cooldowns.
 */
object ProactiveShieldEvaluator {
    const val PREVENTIVE_OCCUPIED_PERCENT: Int = 85
    const val URGENT_OCCUPIED_PERCENT: Int = 90
    const val MIN_ACTIONABLE_RECOVERABLE_BYTES: Long = 200L * 1024L * 1024L // 200 MiB

    const val PREVENTIVE_STORAGE_COOLDOWN_MS: Long = 24L * 60L * 60L * 1000L // 24 hours
    const val URGENT_STORAGE_COOLDOWN_MS: Long = 12L * 60L * 60L * 1000L // 12 hours
    const val THERMAL_ALERT_COOLDOWN_MS: Long = 4L * 60L * 60L * 1000L // 4 hours

    fun classifyStoragePressure(totalBytes: Long, availableBytes: Long): StoragePressureStage {
        if (totalBytes <= 0L) return StoragePressureStage.HEALTHY
        val clampedAvailable = availableBytes.coerceIn(0L, totalBytes)
        val usedBytes = totalBytes - clampedAvailable
        return when {
            usedBytes * 100L >= totalBytes * URGENT_OCCUPIED_PERCENT -> StoragePressureStage.URGENT_90_OCCUPIED
            usedBytes * 100L >= totalBytes * PREVENTIVE_OCCUPIED_PERCENT -> StoragePressureStage.PREVENTIVE_85_OCCUPIED
            else -> StoragePressureStage.HEALTHY
        }
    }

    fun evaluate(input: ProactiveShieldEvaluationInput): ProactiveShieldDecision {
        if (!input.notificationsEnabled) {
            return ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NOTIFICATIONS_DISABLED)
        }

        val total = input.storageTotalBytes.coerceAtLeast(0L)
        val available = if (total > 0L) input.storageAvailableBytes.coerceIn(0L, total) else 0L
        val used = (total - available).coerceAtLeast(0L)
        val usedPercent = if (total > 0L) ((used * 100L) / total).toInt().coerceIn(0, 100) else 0
        val freePercent = (100 - usedPercent).coerceIn(0, 100)

        val storageStage = classifyStoragePressure(total, available)
        val hasStorageBenefit = input.estimatedRecoverableBytes >= MIN_ACTIONABLE_RECOVERABLE_BYTES
        val thermalActive = input.batteryAssessment.isThermalAlertActive

        if (storageStage == StoragePressureStage.HEALTHY && !thermalActive) {
            return ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NO_THRESHOLD_REACHED)
        }

        // Choose at most ONE candidate notification, prioritizing urgent hardware/storage risk.
        val candidateKind: ProactiveNotificationKind = when {
            input.batteryAssessment.thermalLevel == ThermalProtectionLevel.CRITICAL_45C ->
                ProactiveNotificationKind.THERMAL_PROTECTION_42C
            storageStage == StoragePressureStage.URGENT_90_OCCUPIED && hasStorageBenefit ->
                ProactiveNotificationKind.STORAGE_URGENT_90
            thermalActive ->
                ProactiveNotificationKind.THERMAL_PROTECTION_42C
            storageStage == StoragePressureStage.PREVENTIVE_85_OCCUPIED && hasStorageBenefit ->
                ProactiveNotificationKind.STORAGE_PREVENTIVE_85
            storageStage != StoragePressureStage.HEALTHY && !hasStorageBenefit ->
                return ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NO_ACTIONABLE_BENEFIT)
            else -> null
        } ?: return ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NO_THRESHOLD_REACHED)

        if (isBlockedByCooldown(
                candidate = candidateKind,
                thermalLevel = input.batteryAssessment.thermalLevel,
                nowEpochMs = input.nowEpochMs,
                lastKind = input.lastNotificationKind,
                lastEpochMs = input.lastNotificationEpochMs,
            )
        ) {
            return ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.COOLDOWN_ACTIVE)
        }

        return ProactiveShieldDecision.Notify(
            kind = candidateKind,
            usedStoragePercent = usedPercent,
            freeStoragePercent = freePercent,
            estimatedRecoverableBytes = input.estimatedRecoverableBytes.coerceAtLeast(0L),
            temperatureCelsius = input.batteryAssessment.temperatureCelsius,
            topActiveApps = input.batteryAssessment.topActiveApps,
        )
    }

    private fun isBlockedByCooldown(
        candidate: ProactiveNotificationKind,
        thermalLevel: ThermalProtectionLevel,
        nowEpochMs: Long,
        lastKind: ProactiveNotificationKind?,
        lastEpochMs: Long,
    ): Boolean {
        if (lastEpochMs <= 0L || lastKind == null) return false
        val elapsedMs = (nowEpochMs - lastEpochMs).coerceAtLeast(0L)

        // Immediate escalation from Preventive (85%) to Urgent (90%) is always allowed.
        if (candidate == ProactiveNotificationKind.STORAGE_URGENT_90 &&
            lastKind == ProactiveNotificationKind.STORAGE_PREVENTIVE_85
        ) {
            return false
        }

        // Critical overheat (>= 45°C) after a previous storage-only notification is never silenced.
        if (candidate == ProactiveNotificationKind.THERMAL_PROTECTION_42C &&
            thermalLevel == ThermalProtectionLevel.CRITICAL_45C &&
            lastKind != ProactiveNotificationKind.THERMAL_PROTECTION_42C
        ) {
            return false
        }

        val requiredCooldownMs = when (candidate) {
            ProactiveNotificationKind.STORAGE_PREVENTIVE_85 -> PREVENTIVE_STORAGE_COOLDOWN_MS
            ProactiveNotificationKind.STORAGE_URGENT_90 -> URGENT_STORAGE_COOLDOWN_MS
            ProactiveNotificationKind.THERMAL_PROTECTION_42C -> THERMAL_ALERT_COOLDOWN_MS
        }
        return elapsedMs < requiredCooldownMs
    }
}
