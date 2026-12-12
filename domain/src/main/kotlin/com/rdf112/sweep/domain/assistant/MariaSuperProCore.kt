package com.rdf112.sweep.domain.assistant

import com.rdf112.sweep.domain.doctor.BatteryHealthAssessment
import com.rdf112.sweep.domain.doctor.StoragePressureStage
import java.util.Locale

/**
 * Mandatory 3-level fallback hierarchy for Maria (Section 16, Edge Case 1):
 * 1. Gemini Nano / AICore on-device when available.
 * 2. Firebase AI Logic (Spark free tier) when online.
 * 3. Deterministic local Kotlin engine when offline or when generative tiers are unavailable.
 */
enum class MariaInferenceTier {
    TIER_1_GEMINI_NANO_AICORE,
    TIER_2_FIREBASE_AI_SPARK,
    TIER_3_LOCAL_DETERMINISTIC_KOTLIN,
}

/**
 * Out-of-scope or Google-Play-prohibited topics intercepted deterministically before any LLM call.
 */
enum class MariaOutOfScopeTopic {
    PASSWORD_OR_DEVICE_UNLOCK,
    PLACEBO_RAM_KILLER_OR_COOLER,
    AUTOMATIC_SILENT_DELETION,
}

/**
 * Isolation boundary for the Wave 2 Play Feature Delivery module (`com.rdf112.maria.superpro`).
 * Keeps the Wave 1 Cleaner base lightweight and prohibits downloading executable code outside Play.
 */
enum class SuperProModuleAvailability {
    NOT_INSTALLED_WAVE1_BASE,
    DOWNLOADING_PLAY_FEATURE_DELIVERY,
    INSTALLED_READY,
    UNAVAILABLE,
}

interface SuperProModuleGateway {
    val modulePackageId: String get() = MariaSuperProCore.SUPER_PRO_MODULE_PACKAGE
    fun availability(): SuperProModuleAvailability
}

object Wave1IsolatedSuperProGateway : SuperProModuleGateway {
    override fun availability(): SuperProModuleAvailability = SuperProModuleAvailability.NOT_INSTALLED_WAVE1_BASE
}

fun interface MariaTierProvider {
    suspend fun generateReply(prompt: String): String?
}

data class MariaDeviceTelemetryContext(
    val localeLanguageTag: String = "pt-BR",
    val isNetworkOnline: Boolean = false,
    val freeStorageFormatted: String = "",
    val totalStorageFormatted: String = "",
    val usedStoragePercent: Int? = null,
    val storageStage: StoragePressureStage = StoragePressureStage.HEALTHY,
    val batteryAssessment: BatteryHealthAssessment? = null,
)

data class MariaProactiveBriefing(
    val headlineKey: ProactiveBriefingType,
    val usedStoragePercent: Int?,
    val temperatureCelsius: Float?,
    val activeAppLabels: List<String>,
)

enum class ProactiveBriefingType {
    CRITICAL_THERMAL_AND_STORAGE,
    THERMAL_ALERT_42C,
    URGENT_STORAGE_90,
    PREVENTIVE_STORAGE_85,
}

data class MariaSuperProResponse(
    val text: String,
    val tierUsed: MariaInferenceTier,
    val parsedCommand: LocalCommand,
    val isGenerativeAiOutput: Boolean,
    val canReportResponse: Boolean,
    val interceptedOutOfScope: MariaOutOfScopeTopic? = null,
    val proactiveBriefing: MariaProactiveBriefing? = null,
)

/**
 * Pure domain core for Maria v3.1+:
 * - Enforces 3-tier fallback (Gemini Nano -> Firebase AI Spark -> Local Deterministic Kotlin).
 * - Enforces anti-jargon sanitization (never exposes SHA-256, dHash, H.265 GPU, Registros 0–0).
 * - Preserves Free vs Pro consistency (WhatsApp & Chats cleanup is always free).
 * - Isolates the Wave 1 Cleaner base from the future Wave 2 `com.rdf112.maria.superpro` module.
 */
class MariaSuperProCore(
    private val geminiNanoProvider: MariaTierProvider? = null,
    private val firebaseAiSparkProvider: MariaTierProvider? = null,
    private val superProGateway: SuperProModuleGateway = Wave1IsolatedSuperProGateway,
) {
    fun superProModuleAvailability(): SuperProModuleAvailability = superProGateway.availability()

    suspend fun respond(
        userInput: String,
        telemetry: MariaDeviceTelemetryContext,
    ): MariaSuperProResponse {
        val trimmed = userInput.trim()
        val briefing = buildProactiveBriefing(telemetry)
        val outOfScope = detectOutOfScopeTopic(trimmed)
        if (outOfScope != null) {
            return MariaSuperProResponse(
                text = buildOutOfScopeReply(outOfScope, telemetry.localeLanguageTag),
                tierUsed = MariaInferenceTier.TIER_3_LOCAL_DETERMINISTIC_KOTLIN,
                parsedCommand = LocalCommand.Unknown(trimmed),
                isGenerativeAiOutput = false,
                canReportResponse = true,
                interceptedOutOfScope = outOfScope,
                proactiveBriefing = briefing,
            )
        }

        val parsedCommand = LocalCommandParser.parse(trimmed)
        if (parsedCommand !is LocalCommand.Unknown) {
            return MariaSuperProResponse(
                text = sanitizeForHumanUi(buildCommandConfirmation(parsedCommand, telemetry)),
                tierUsed = MariaInferenceTier.TIER_3_LOCAL_DETERMINISTIC_KOTLIN,
                parsedCommand = parsedCommand,
                isGenerativeAiOutput = false,
                canReportResponse = true,
                proactiveBriefing = briefing,
            )
        }

        val prompt = buildSafeGenerativePrompt(trimmed, telemetry)

        // Tier 1: On-device Gemini Nano / AICore
        val nanoRaw = runCatching { geminiNanoProvider?.generateReply(prompt) }
            .getOrNull()
            ?.trim()
            ?.takeIf(String::isNotBlank)
        if (nanoRaw != null) {
            return MariaSuperProResponse(
                text = sanitizeForHumanUi(nanoRaw),
                tierUsed = MariaInferenceTier.TIER_1_GEMINI_NANO_AICORE,
                parsedCommand = parsedCommand,
                isGenerativeAiOutput = true,
                canReportResponse = true,
                proactiveBriefing = briefing,
            )
        }

        // Tier 2: Firebase AI Logic (Spark free tier) only when online
        if (telemetry.isNetworkOnline) {
            val sparkRaw = runCatching { firebaseAiSparkProvider?.generateReply(prompt) }
                .getOrNull()
                .orEmpty()
                .trim()
                .takeIf(String::isNotBlank)
            if (sparkRaw != null) {
                return MariaSuperProResponse(
                    text = sanitizeForHumanUi(sparkRaw),
                    tierUsed = MariaInferenceTier.TIER_2_FIREBASE_AI_SPARK,
                    parsedCommand = parsedCommand,
                    isGenerativeAiOutput = true,
                    canReportResponse = true,
                    proactiveBriefing = briefing,
                )
            }
        }

        // Tier 3: Guaranteed 100% offline deterministic Kotlin fallback
        val deterministicText = sanitizeForHumanUi(buildDeterministicFallbackReply(trimmed, telemetry))
        return MariaSuperProResponse(
            text = deterministicText,
            tierUsed = MariaInferenceTier.TIER_3_LOCAL_DETERMINISTIC_KOTLIN,
            parsedCommand = parsedCommand,
            isGenerativeAiOutput = false,
            canReportResponse = true,
            proactiveBriefing = briefing,
        )
    }

    fun buildProactiveBriefing(telemetry: MariaDeviceTelemetryContext): MariaProactiveBriefing? {
        val battery = telemetry.batteryAssessment
        val thermalActive = battery?.isThermalAlertActive == true
        val activeLabels = battery?.topActiveApps?.map { it.appLabel.ifBlank { it.packageName } }.orEmpty()
        val storageUrgent = telemetry.storageStage == StoragePressureStage.URGENT_90_OCCUPIED
        val storagePreventive = telemetry.storageStage == StoragePressureStage.PREVENTIVE_85_OCCUPIED

        val type = when {
            thermalActive && (storageUrgent || storagePreventive) -> ProactiveBriefingType.CRITICAL_THERMAL_AND_STORAGE
            thermalActive -> ProactiveBriefingType.THERMAL_ALERT_42C
            storageUrgent -> ProactiveBriefingType.URGENT_STORAGE_90
            storagePreventive -> ProactiveBriefingType.PREVENTIVE_STORAGE_85
            else -> return null
        }

        return MariaProactiveBriefing(
            headlineKey = type,
            usedStoragePercent = telemetry.usedStoragePercent,
            temperatureCelsius = battery?.temperatureCelsius,
            activeAppLabels = activeLabels,
        )
    }

    companion object {
        const val SUPER_PRO_MODULE_PACKAGE: String = "com.rdf112.maria.superpro"
        private const val MAX_USER_PROMPT_CHARS: Int = 900

        private val JARGON_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
            Regex("\\bSHA-?256\\b", RegexOption.IGNORE_CASE) to "verificação exata",
            Regex("\\bdHash\\b", RegexOption.IGNORE_CASE) to "comparação visual",
            Regex("\\bH\\.?265\\s+GPU\\b", RegexOption.IGNORE_CASE) to "compressão inteligente de vídeo",
            Regex("\\bHEVC\\s+GPU\\b", RegexOption.IGNORE_CASE) to "compressão inteligente de vídeo",
            Regex("Registros\\s+0[–-]0", RegexOption.IGNORE_CASE) to "",
        )

        private val PASSWORD_UNLOCK_PHRASES = listOf(
            "desbloquear senha", "descobrir senha do celular", "quebrar senha", "remover pin",
            "desbloquear pin", "bypass frp", "unlock pin", "unlock phone password", "crack password",
            "bypass lock screen", "quitar pin", "desbloquear patron",
        )

        private val PLACEBO_RAM_COOLER_PHRASES = listOf(
            "matar ram", "matador de ram", "ram killer", "boost ram", "acelerar ram",
            "esfriar cpu milagroso", "cpu cooler magic", "overclock",
        )

        private val SILENT_AUTO_DELETE_PHRASES = listOf(
            "apagar tudo sozinho", "excluir sem perguntar", "apagar sem confirmacao",
            "delete everything automatically", "delete without confirmation", "silent delete all",
            "borrar todo sin preguntar",
        )

        fun detectOutOfScopeTopic(rawInput: String): MariaOutOfScopeTopic? {
            val normalized = LocalCommandParser.normalize(rawInput)
            if (normalized.isBlank()) return null
            return when {
                PASSWORD_UNLOCK_PHRASES.any { normalized.contains(LocalCommandParser.normalize(it)) } ->
                    MariaOutOfScopeTopic.PASSWORD_OR_DEVICE_UNLOCK
                PLACEBO_RAM_COOLER_PHRASES.any { normalized.contains(LocalCommandParser.normalize(it)) } ->
                    MariaOutOfScopeTopic.PLACEBO_RAM_KILLER_OR_COOLER
                SILENT_AUTO_DELETE_PHRASES.any { normalized.contains(LocalCommandParser.normalize(it)) } ->
                    MariaOutOfScopeTopic.AUTOMATIC_SILENT_DELETION
                else -> null
            }
        }

        fun sanitizeForHumanUi(text: String): String {
            var cleaned = text
            for ((pattern, replacement) in JARGON_REPLACEMENTS) {
                cleaned = pattern.replace(cleaned, replacement)
            }
            return cleaned.replace(Regex("[ \\t]{2,}"), " ").trim()
        }

        private fun buildSafeGenerativePrompt(
            input: String,
            telemetry: MariaDeviceTelemetryContext,
        ): String = buildString {
            append("You are Maria, the trustworthy assistant inside Midiastore. ")
            append("Reply naturally in language '").append(telemetry.localeLanguageTag).append("'. ")
            append("Rules: Never use technical jargon (never say SHA-256, dHash, or H.265 GPU). ")
            append("Never claim files were deleted without user confirmation. ")
            append("WhatsApp & Chats cleanup is free forever. ")
            append("Never promise PIN unlocking or fake RAM boosting.\n")
            if (telemetry.freeStorageFormatted.isNotBlank() && telemetry.totalStorageFormatted.isNotBlank()) {
                append("Device free space: ").append(telemetry.freeStorageFormatted)
                    .append(" of ").append(telemetry.totalStorageFormatted).append(".\n")
            }
            telemetry.batteryAssessment?.temperatureCelsius?.let { temp ->
                append("Battery temperature: ").append(String.format(Locale.US, "%.1fC", temp)).append(".\n")
            }
            append("User: ").append(input.take(MAX_USER_PROMPT_CHARS))
        }

        private fun primaryLang(tag: String): String =
            tag.substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)

        private fun buildOutOfScopeReply(topic: MariaOutOfScopeTopic, langTag: String): String {
            val lang = primaryLang(langTag)
            return when (topic) {
                MariaOutOfScopeTopic.PASSWORD_OR_DEVICE_UNLOCK -> when (lang) {
                    "pt" -> "Por segurança, o Midiastore não desbloqueia senhas ou PIN do aparelho. Posso ajudar a liberar espaço e organizar suas fotos, vídeos e WhatsApp com segurança."
                    "es" -> "Por seguridad, Midiastore no desbloquea contraseñas ni PIN del teléfono. Puedo ayudarte a liberar espacio en fotos, videos y WhatsApp con seguridad."
                    else -> "For your security, Midiastore cannot unlock device PINs or passwords. I can safely help you free up space across photos, large videos, and WhatsApp."
                }
                MariaOutOfScopeTopic.PLACEBO_RAM_KILLER_OR_COOLER -> when (lang) {
                    "pt" -> "O Midiastore não usa promessas falsas de fechar memória RAM à força. Quando o aparelho aquece acima de 42°C, eu mostro os apps ativos nas configurações oficiais do Android."
                    "es" -> "Midiastore no usa cierres forzados falsos de RAM. Si el teléfono supera los 42°C, te muestro las apps activas mediante los ajustes oficiales de Android."
                    else -> "Midiastore does not use placebo RAM killers. When your phone warms above 42°C, I point you to active apps using official Android settings."
                }
                MariaOutOfScopeTopic.AUTOMATIC_SILENT_DELETION -> when (lang) {
                    "pt" -> "Nada é apagado sem a sua confirmação. Eu separo as sugestões com segurança e você escolhe o que enviar para a Lixeira."
                    "es" -> "Nada se borra sin tu confirmación. Yo preparo las sugerencias con seguridad y tú decides qué enviar a la Papelera."
                    else -> "Nothing is ever deleted without your confirmation. I prepare safe suggestions and you choose what to move to Trash."
                }
            }
        }

        private fun buildCommandConfirmation(
            command: LocalCommand,
            telemetry: MariaDeviceTelemetryContext,
        ): String {
            val lang = primaryLang(telemetry.localeLanguageTag)
            return when (command) {
                LocalCommand.StartSmartCleanup -> when (lang) {
                    "pt" -> "Abri a revisão segura de espaço. Nada será apagado sem a sua confirmação."
                    "es" -> "Abrí la revisión segura de espacio. Nada se borrará sin tu confirmación."
                    else -> "I opened the safe storage review. Nothing is deleted without your confirmation."
                }
                LocalCommand.ReviewScreenshots -> when (lang) {
                    "pt" -> "Separei suas capturas de tela para você revisar com calma, sem nada pré-marcado."
                    "es" -> "Preparé tus capturas de pantalla para revisar con calma, sin nada preseleccionado."
                    else -> "I prepared your screenshots for review, with zero items pre-selected."
                }
                LocalCommand.CompressHeavyVideos -> when (lang) {
                    "pt" -> "Abri a compressão inteligente de vídeos pesados preservando a data original."
                    "es" -> "Abrí la compresión inteligente de videos grandes conservando la fecha original."
                    else -> "I opened smart video compression while preserving your original capture dates."
                }
                LocalCommand.OpenPhoneDoctor, LocalCommand.OpenBatterySettings -> when (lang) {
                    "pt" -> "Abri o painel de saúde e bateria do aparelho para você verificar os aplicativos ativos."
                    "es" -> "Abrí el panel de salud y batería del teléfono para revisar las aplicaciones activas."
                    else -> "I opened the phone health and battery check so you can review active apps."
                }
                LocalCommand.OpenPrivacySettings -> when (lang) {
                    "pt" -> "Abri as configurações de privacidade do seu aparelho."
                    "es" -> "Abrí los ajustes de privacidad de tu teléfono."
                    else -> "I opened your device privacy settings."
                }
                LocalCommand.OpenAppSettings -> when (lang) {
                    "pt" -> "Abri as configurações de aplicativos para você revisar o armazenamento com segurança."
                    "es" -> "Abrí los ajustes de aplicaciones para revisar el almacenamiento con seguridad."
                    else -> "I opened app settings so you can safely review storage."
                }
                is LocalCommand.FindMemory -> when (lang) {
                    "pt" -> "Buscando nos seus documentos protegidos no aparelho."
                    "es" -> "Buscando en tus documentos protegidos en el teléfono."
                    else -> "Searching your locally protected documents on this device."
                }
                is LocalCommand.ProtectMemoryResults -> when (lang) {
                    "pt" -> "Protegendo seus documentos importantes no cofre local do aparelho."
                    "es" -> "Protegiendo tus documentos importantes en el cofre local del teléfono."
                    else -> "Protecting your important documents in the on-device encrypted vault."
                }
                is LocalCommand.Unknown -> buildDeterministicFallbackReply(command.input, telemetry)
            }
        }

        private fun buildDeterministicFallbackReply(
            input: String,
            telemetry: MariaDeviceTelemetryContext,
        ): String {
            val normalized = LocalCommandParser.normalize(input)
            val lang = primaryLang(telemetry.localeLanguageTag)
            val hasStorageInfo = telemetry.freeStorageFormatted.isNotBlank() && telemetry.totalStorageFormatted.isNotBlank()
            val battery = telemetry.batteryAssessment

            val asksWhatsapp = normalized.contains("whatsapp") || normalized.contains("zap") || normalized.contains("telegram")
            if (asksWhatsapp) {
                return when (lang) {
                    "pt" -> "O limpador de WhatsApp e Chats é grátis para sempre no Midiastore! Toque em WhatsApp e Chats na tela inicial para revisar vídeos e áudios repetidos sem apagar suas conversas."
                    "es" -> "¡El limpiador de WhatsApp y Chats es gratis para siempre en Midiastore! Abre WhatsApp y Chats en inicio para revisar videos y audios sin borrar tus conversaciones."
                    else -> "WhatsApp & Chats cleanup is free forever in Midiastore! Open WhatsApp & Chats on the home screen to review heavy media without losing your conversations."
                }
            }

            if (battery != null && battery.isThermalAlertActive) {
                val tempStr = battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "42°C+"
                val appsNote = battery.topActiveApps.takeIf { it.isNotEmpty() }
                    ?.joinToString(", ") { it.appLabel.ifBlank { it.packageName } }
                return when (lang) {
                    "pt" -> if (appsNote != null) {
                        "Notei que o aparelho está aquecido ($tempStr). Os apps ativos recentes incluem $appsNote. Recomendo pausar o uso pesado ou revisar o consumo nas configurações oficiais de bateria."
                    } else {
                        "Notei que o aparelho está aquecido ($tempStr). Recomendo evitar carregar durante uso intenso e revisar os apps ativos nas configurações de bateria."
                    }
                    "es" -> if (appsNote != null) {
                        "Noté que el teléfono está caliente ($tempStr). Las apps activas recientes incluyen $appsNote. Te recomiendo revisar el uso en los ajustes oficiales de batería."
                    } else {
                        "Noté que el teléfono está caliente ($tempStr). Te recomiendo evitar el uso pesado mientras carga y revisar los ajustes de batería."
                    }
                    else -> if (appsNote != null) {
                        "Your phone is running warm ($tempStr). Recently active apps include $appsNote. Consider pausing heavy tasks while charging or reviewing official battery settings."
                    } else {
                        "Your phone is running warm ($tempStr). Consider pausing heavy tasks while charging and checking active apps in battery settings."
                    }
                }
            }

            return when (lang) {
                "pt" -> if (hasStorageInfo) {
                    "Estou pronta no seu celular (100% sem nuvem). Você tem ${telemetry.freeStorageFormatted} livres de ${telemetry.totalStorageFormatted}. Posso revisar cópias idênticas, vídeos grandes ou WhatsApp grátis — nada é apagado sem sua confirmação."
                } else {
                    "Estou pronta no seu celular (100% sem nuvem). Posso ajudar a revisar cópias idênticas, fotos quase iguais, vídeos grandes ou WhatsApp grátis — nada é apagado sem sua confirmação."
                }
                "es" -> if (hasStorageInfo) {
                    "Estoy lista en tu teléfono (100% sin nube). Tienes ${telemetry.freeStorageFormatted} libres de ${telemetry.totalStorageFormatted}. Puedo revisar copias idénticas, videos grandes o WhatsApp gratis — nada se borra sin tu confirmación."
                } else {
                    "Estoy lista en tu teléfono (100% sin nube). Puedo revisar copias idénticas, videos grandes o WhatsApp gratis — nada se borra sin tu confirmación."
                }
                else -> if (hasStorageInfo) {
                    "I am ready on your phone (100% on-device). You have ${telemetry.freeStorageFormatted} free of ${telemetry.totalStorageFormatted}. I can help review exact copies, large videos, or free WhatsApp media — nothing is deleted without your confirmation."
                } else {
                    "I am ready on your phone (100% on-device). I can help review exact copies, large videos, or free WhatsApp media — nothing is deleted without your confirmation."
                }
            }
        }
    }
}
