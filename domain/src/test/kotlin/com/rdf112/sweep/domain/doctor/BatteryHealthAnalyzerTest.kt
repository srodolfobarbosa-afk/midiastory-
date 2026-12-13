package com.rdf112.sweep.domain.doctor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryHealthAnalyzerTest {

    private val baseNowMs = 1_765_550_000_000L

    @Test
    fun `classifies temperatures below 42C without triggering thermal alert`() {
        val normal = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = 82,
                temperatureCelsius = 34.5f,
                health = BatteryHealth.GOOD,
            ),
        )
        assertEquals(ThermalProtectionLevel.NORMAL, normal.thermalLevel)
        assertFalse(normal.isThermalAlertActive)
        assertEquals(100, normal.healthScore)

        val warm = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = 76,
                temperatureCelsius = 41.9f,
                health = BatteryHealth.GOOD,
            ),
        )
        assertEquals(ThermalProtectionLevel.WARM, warm.thermalLevel)
        assertFalse(warm.isThermalAlertActive)
    }

    @Test
    fun `triggers thermal protection at 42C and surfaces top 3 official active apps excluding self`() {
        val sample = BatteryTelemetrySample(
            levelPercent = 64,
            temperatureCelsius = 42.0f,
            health = BatteryHealth.GOOD,
            isCharging = true,
            voltageMillivolts = 4, // OEM reporting in Volts -> normalized to 4000 mV
            cycleCount = 310,
            selfPackageName = "com.rdf112.midiastore",
            activeForegroundApps = listOf(
                ActiveAppProcessSample("com.rdf112.midiastore", "Midiastore", 900_000L, baseNowMs),
                ActiveAppProcessSample("com.game.heavy", "Heavy Game", 600_000L, baseNowMs - 1_000L),
                ActiveAppProcessSample("com.video.feed", "Video Feed", 450_000L, baseNowMs - 2_000L),
                ActiveAppProcessSample("com.editor.clip", "Clip Editor", 300_000L, baseNowMs - 3_000L),
                ActiveAppProcessSample("com.chat.light", "Light Chat", 120_000L, baseNowMs - 4_000L),
            ),
        )

        val result = BatteryHealthAnalyzer.analyze(sample)

        assertEquals(ThermalProtectionLevel.ALERT_42C, result.thermalLevel)
        assertTrue(result.isThermalAlertActive)
        assertEquals(4_000, result.normalizedVoltageMillivolts)
        assertEquals(310, result.reportedCycleCount)
        assertEquals(
            listOf("com.game.heavy", "com.video.feed", "com.editor.clip"),
            result.topActiveApps.map { it.packageName },
        )
        assertTrue(BatteryActionCode.PAUSE_CHARGING_WHILE_HOT in result.recommendedActions)
        assertTrue(BatteryActionCode.REVIEW_ACTIVE_APPS_IN_SETTINGS in result.recommendedActions)
        assertTrue(BatteryActionCode.OPEN_SYSTEM_BATTERY_USAGE in result.recommendedActions)
    }

    @Test
    fun `escalates to CRITICAL_45C on 45C or OVERHEAT health or critical system thermal status`() {
        val byTemp = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(levelPercent = 50, temperatureCelsius = 45.2f, health = BatteryHealth.GOOD),
        )
        assertEquals(ThermalProtectionLevel.CRITICAL_45C, byTemp.thermalLevel)
        assertTrue(byTemp.isThermalAlertActive)

        val bySystemThermal = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = 50,
                temperatureCelsius = null,
                health = BatteryHealth.UNKNOWN,
                systemThermalSeverity = BatteryHealthAnalyzer.SYSTEM_THERMAL_SEVERE,
            ),
        )
        assertEquals(ThermalProtectionLevel.ALERT_42C, bySystemThermal.thermalLevel)
        assertTrue(bySystemThermal.isThermalAlertActive)
    }

    @Test
    fun `sanitizes impossible sensor values instead of inventing metrics`() {
        val sample = BatteryTelemetrySample(
            levelPercent = 140,
            temperatureCelsius = Float.NaN,
            voltageMillivolts = -50,
            cycleCount = -1,
        )
        val result = BatteryHealthAnalyzer.analyze(sample)
        assertNull(result.normalizedLevelPercent)
        assertNull(result.temperatureCelsius)
        assertNull(result.normalizedVoltageMillivolts)
        assertNull(result.reportedCycleCount)
    }

    @Test
    fun `proactive shield enforces exact 85 percent preventive and 90 percent urgent storage thresholds`() {
        val coolBattery = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(levelPercent = 80, temperatureCelsius = 33.0f, health = BatteryHealth.GOOD),
        )
        val total = 100_000_000_000L // 100 GB
        val actionableRecoverable = 500L * 1024L * 1024L // 500 MiB

        // 84% occupied (16% free) -> suppressed
        val at84 = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = baseNowMs,
                notificationsEnabled = true,
                storageTotalBytes = total,
                storageAvailableBytes = 16_000_000_000L,
                estimatedRecoverableBytes = actionableRecoverable,
                batteryAssessment = coolBattery,
            ),
        )
        assertEquals(
            ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NO_THRESHOLD_REACHED),
            at84,
        )

        // Exact 85% occupied (15% free) -> STORAGE_PREVENTIVE_85
        val at85 = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = baseNowMs,
                notificationsEnabled = true,
                storageTotalBytes = total,
                storageAvailableBytes = 15_000_000_000L,
                estimatedRecoverableBytes = actionableRecoverable,
                batteryAssessment = coolBattery,
            ),
        )
        assertTrue(at85 is ProactiveShieldDecision.Notify)
        assertEquals(
            ProactiveNotificationKind.STORAGE_PREVENTIVE_85,
            (at85 as ProactiveShieldDecision.Notify).kind,
        )

        // Exact 90% occupied (10% free) -> STORAGE_URGENT_90
        val at90 = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = baseNowMs,
                notificationsEnabled = true,
                storageTotalBytes = total,
                storageAvailableBytes = 10_000_000_000L,
                estimatedRecoverableBytes = actionableRecoverable,
                batteryAssessment = coolBattery,
            ),
        )
        assertTrue(at90 is ProactiveShieldDecision.Notify)
        assertEquals(
            ProactiveNotificationKind.STORAGE_URGENT_90,
            (at90 as ProactiveShieldDecision.Notify).kind,
        )
    }

    @Test
    fun `proactive shield suppresses storage notification when there is no real recoverable benefit`() {
        val coolBattery = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(levelPercent = 75, temperatureCelsius = 34.0f, health = BatteryHealth.GOOD),
        )
        val decision = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = baseNowMs,
                notificationsEnabled = true,
                storageTotalBytes = 128_000_000_000L,
                storageAvailableBytes = 10_000_000_000L, // > 92% occupied
                estimatedRecoverableBytes = 50L * 1024L * 1024L, // Below 200 MiB minimum actionable benefit
                batteryAssessment = coolBattery,
            ),
        )
        assertEquals(
            ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.NO_ACTIONABLE_BENEFIT),
            decision,
        )
    }

    @Test
    fun `proactive shield enforces cooldown but allows immediate escalation from 85 percent to 90 percent`() {
        val coolBattery = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(levelPercent = 75, temperatureCelsius = 35.0f, health = BatteryHealth.GOOD),
        )
        val twoHoursAfterLast = baseNowMs + (2L * 3600L * 1000L)
        val actionable = 600L * 1024L * 1024L

        // Same preventive stage within 24h cooldown -> suppressed
        val repeatedPreventive = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = twoHoursAfterLast,
                notificationsEnabled = true,
                storageTotalBytes = 100_000_000_000L,
                storageAvailableBytes = 14_000_000_000L,
                estimatedRecoverableBytes = actionable,
                batteryAssessment = coolBattery,
                lastNotificationKind = ProactiveNotificationKind.STORAGE_PREVENTIVE_85,
                lastNotificationEpochMs = baseNowMs,
            ),
        )
        assertEquals(
            ProactiveShieldDecision.Suppress(ProactiveSuppressionReason.COOLDOWN_ACTIVE),
            repeatedPreventive,
        )

        // Escalation to 90%+ urgent within 2 hours of preventive -> allowed immediately
        val escalatedUrgent = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = twoHoursAfterLast,
                notificationsEnabled = true,
                storageTotalBytes = 100_000_000_000L,
                storageAvailableBytes = 8_000_000_000L,
                estimatedRecoverableBytes = actionable,
                batteryAssessment = coolBattery,
                lastNotificationKind = ProactiveNotificationKind.STORAGE_PREVENTIVE_85,
                lastNotificationEpochMs = baseNowMs,
            ),
        )
        assertTrue(escalatedUrgent is ProactiveShieldDecision.Notify)
        assertEquals(
            ProactiveNotificationKind.STORAGE_URGENT_90,
            (escalatedUrgent as ProactiveShieldDecision.Notify).kind,
        )
    }

    @Test
    fun `proactive shield emits at most one prioritized notification when both storage and thermal alerts occur`() {
        val criticalHotBattery = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = 55,
                temperatureCelsius = 46.0f,
                health = BatteryHealth.OVERHEAT,
                activeForegroundApps = listOf(
                    ActiveAppProcessSample("com.social.reels", "Reels App", 400_000L, baseNowMs),
                ),
            ),
        )

        val decision = ProactiveShieldEvaluator.evaluate(
            ProactiveShieldEvaluationInput(
                nowEpochMs = baseNowMs,
                notificationsEnabled = true,
                storageTotalBytes = 100_000_000_000L,
                storageAvailableBytes = 9_000_000_000L, // Urgent 91% occupied AND 46°C critical overheat
                estimatedRecoverableBytes = 800L * 1024L * 1024L,
                batteryAssessment = criticalHotBattery,
            ),
        )

        assertTrue(decision is ProactiveShieldDecision.Notify)
        val notify = decision as ProactiveShieldDecision.Notify
        assertEquals(ProactiveNotificationKind.THERMAL_PROTECTION_42C, notify.kind)
        assertEquals(listOf("Reels App"), notify.topActiveApps.map { it.appLabel })
    }
}
