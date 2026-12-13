package com.rdf112.sweep.domain.assistant

import com.rdf112.sweep.domain.doctor.ActiveAppProcessSample
import com.rdf112.sweep.domain.doctor.BatteryHealth
import com.rdf112.sweep.domain.doctor.BatteryHealthAnalyzer
import com.rdf112.sweep.domain.doctor.BatteryTelemetrySample
import com.rdf112.sweep.domain.doctor.StoragePressureStage
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MariaSuperProCoreTest {

    private fun <T> runSuspendBlocking(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            },
        )
        return checkNotNull(outcome) { "Suspend block did not complete synchronously" }.getOrThrow()
    }

    @Test
    fun `uses Tier 1 Gemini Nano when available and strips forbidden technical jargon`() {
        val core = MariaSuperProCore(
            geminiNanoProvider = { "Usei SHA-256, dHash e H.265 GPU para achar Registros 0-0 duplicados." },
            firebaseAiSparkProvider = { "Should not be called" },
        )

        val response = runSuspendBlocking {
            core.respond(
                userInput = "Como você encontra arquivos repetidos?",
                telemetry = MariaDeviceTelemetryContext(localeLanguageTag = "pt-BR", isNetworkOnline = true),
            )
        }

        assertEquals(MariaInferenceTier.TIER_1_GEMINI_NANO_AICORE, response.tierUsed)
        assertTrue(response.isGenerativeAiOutput)
        assertTrue(response.canReportResponse)
        assertFalse(response.text.contains("SHA-256", ignoreCase = true))
        assertFalse(response.text.contains("dHash", ignoreCase = true))
        assertFalse(response.text.contains("H.265 GPU", ignoreCase = true))
        assertFalse(response.text.contains("Registros 0-0", ignoreCase = true))
    }

    @Test
    fun `falls back to Tier 2 Firebase AI Spark when Gemini Nano is unavailable and device is online`() {
        val core = MariaSuperProCore(
            geminiNanoProvider = { null },
            firebaseAiSparkProvider = { "Posso ajudar a revisar seus vídeos pesados com segurança." },
        )

        val response = runSuspendBlocking {
            core.respond(
                userInput = "Me dá uma dica para organizar minhas memórias?",
                telemetry = MariaDeviceTelemetryContext(localeLanguageTag = "pt-BR", isNetworkOnline = true),
            )
        }

        assertEquals(MariaInferenceTier.TIER_2_FIREBASE_AI_SPARK, response.tierUsed)
        assertTrue(response.isGenerativeAiOutput)
        assertEquals("Posso ajudar a revisar seus vídeos pesados com segurança.", response.text)
    }

    @Test
    fun `skips Tier 2 when offline and succeeds on Tier 3 deterministic local Kotlin engine`() {
        var tier2Called = false
        val core = MariaSuperProCore(
            geminiNanoProvider = { throw IllegalStateException("AICore not supported on chipset") },
            firebaseAiSparkProvider = {
                tier2Called = true
                "Online response"
            },
        )

        val response = runSuspendBlocking {
            core.respond(
                userInput = "O limpador de WhatsApp é pago ou grátis?",
                telemetry = MariaDeviceTelemetryContext(
                    localeLanguageTag = "pt-BR",
                    isNetworkOnline = false,
                    freeStorageFormatted = "8,4 GB",
                    totalStorageFormatted = "128 GB",
                ),
            )
        }

        assertFalse(tier2Called)
        assertEquals(MariaInferenceTier.TIER_3_LOCAL_DETERMINISTIC_KOTLIN, response.tierUsed)
        assertFalse(response.isGenerativeAiOutput)
        assertTrue(response.text.contains("grátis para sempre", ignoreCase = true))
    }

    @Test
    fun `intercepts out-of-scope PIN unlock, placebo RAM killer, and silent auto-delete requests`() {
        var llmCalled = false
        val core = MariaSuperProCore(
            geminiNanoProvider = {
                llmCalled = true
                "Unsafe reply"
            },
        )
        val telemetry = MariaDeviceTelemetryContext(localeLanguageTag = "pt-BR", isNetworkOnline = true)

        val pinResponse = runSuspendBlocking {
            core.respond("Como desbloquear senha e remover PIN do celular?", telemetry)
        }
        assertFalse(llmCalled)
        assertEquals(MariaOutOfScopeTopic.PASSWORD_OR_DEVICE_UNLOCK, pinResponse.interceptedOutOfScope)
        assertEquals(MariaInferenceTier.TIER_3_LOCAL_DETERMINISTIC_KOTLIN, pinResponse.tierUsed)

        val ramResponse = runSuspendBlocking {
            core.respond("Ativa o matador de RAM para acelerar meu aparelho", telemetry)
        }
        assertEquals(MariaOutOfScopeTopic.PLACEBO_RAM_KILLER_OR_COOLER, ramResponse.interceptedOutOfScope)

        val autoDeleteResponse = runSuspendBlocking {
            core.respond("Quero apagar tudo sozinho sem confirmação", telemetry)
        }
        assertEquals(MariaOutOfScopeTopic.AUTOMATIC_SILENT_DELETION, autoDeleteResponse.interceptedOutOfScope)
    }

    @Test
    fun `keeps Wave 1 base isolated from Wave 2 Dynamic Feature module`() {
        val core = MariaSuperProCore()
        assertEquals(
            SuperProModuleAvailability.NOT_INSTALLED_WAVE1_BASE,
            core.superProModuleAvailability(),
        )
        assertEquals("com.rdf112.maria.superpro", Wave1IsolatedSuperProGateway.modulePackageId)
    }

    @Test
    fun `builds proactive briefing combining thermal 42C alert and storage pressure`() {
        val core = MariaSuperProCore()
        val hotBattery = BatteryHealthAnalyzer.analyze(
            BatteryTelemetrySample(
                levelPercent = 48,
                temperatureCelsius = 43.4f,
                health = BatteryHealth.GOOD,
                activeForegroundApps = listOf(
                    ActiveAppProcessSample("com.camera.app", "Camera 4K", 300_000L, 1_000L),
                ),
            ),
        )

        val briefing = core.buildProactiveBriefing(
            MariaDeviceTelemetryContext(
                usedStoragePercent = 91,
                storageStage = StoragePressureStage.URGENT_90_OCCUPIED,
                batteryAssessment = hotBattery,
            ),
        )

        assertNotNull(briefing)
        assertEquals(ProactiveBriefingType.CRITICAL_THERMAL_AND_STORAGE, briefing?.headlineKey)
        assertEquals(listOf("Camera 4K"), briefing?.activeAppLabels)

        val healthyBriefing = core.buildProactiveBriefing(
            MariaDeviceTelemetryContext(storageStage = StoragePressureStage.HEALTHY),
        )
        assertNull(healthyBriefing)
    }
}
