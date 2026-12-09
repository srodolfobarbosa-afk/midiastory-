package com.rdf112.sweep.data.assistant

import com.rdf112.sweep.domain.assistant.LocalCommand
import com.rdf112.sweep.domain.assistant.LocalCommandParser

/** Routes deterministic offline intents into existing review flows. It never performs a destructive operation. */
class MariaCommandExecutor(
    private val onFindMemory: (String, com.rdf112.sweep.domain.assistant.MemoryCommandCategory?) -> Unit,
    private val onProtectMemory: (String, com.rdf112.sweep.domain.assistant.MemoryCommandCategory?) -> Unit,
    private val onStartSmartCleanup: () -> Unit = {},
    private val onReviewScreenshots: () -> Unit,
    private val onCompressVideos: () -> Unit,
    private val onPhoneDoctor: () -> Unit,
    private val onPrivacySettings: () -> Unit,
    private val onBatterySettings: () -> Unit,
    private val onAppSettings: () -> Unit,
    private val onUnknown: () -> Unit,
    private val onSpeakResponse: (LocalCommand) -> Unit,
) {
    fun execute(input: String): LocalCommand {
        val command = LocalCommandParser.parse(input)
        when (command) {
            is LocalCommand.FindMemory -> onFindMemory(command.query, command.category)
            is LocalCommand.ProtectMemoryResults -> onProtectMemory(command.query, command.category)
            LocalCommand.StartSmartCleanup -> onStartSmartCleanup()
            LocalCommand.ReviewScreenshots -> onReviewScreenshots()
            LocalCommand.CompressHeavyVideos -> onCompressVideos()
            LocalCommand.OpenPhoneDoctor -> onPhoneDoctor()
            LocalCommand.OpenPrivacySettings -> onPrivacySettings()
            LocalCommand.OpenBatterySettings -> onBatterySettings()
            LocalCommand.OpenAppSettings -> onAppSettings()
            is LocalCommand.Unknown -> onUnknown()
        }
        if (command !is LocalCommand.ProtectMemoryResults) onSpeakResponse(command)
        return command
    }
}
