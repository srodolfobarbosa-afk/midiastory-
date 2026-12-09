package com.rdf112.sweep.presentation.assistant

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rdf112.sweep.R
import com.rdf112.sweep.data.assistant.OnDeviceCommandRecognizer
import com.rdf112.sweep.data.assistant.LocalLlmModel
import com.rdf112.sweep.data.memory.IndexedDocument
import com.rdf112.sweep.domain.assistant.LocalCommand
import com.rdf112.sweep.domain.doctor.DoctorDiagnosticCode
import com.rdf112.sweep.domain.doctor.DoctorRepairTarget
import com.rdf112.sweep.presentation.ui.MariaLocalizedSpeech
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import kotlinx.coroutines.launch

/** A session-only chat shell. It has no network client; search and diagnostics use local repositories. */
@Composable
fun MariaChatScreen(
    viewModel: MariaChatViewModel,
    isProActive: Boolean,
    onBack: () -> Unit,
    onAction: (LocalCommand) -> Unit,
    onSubmit: (String) -> Unit = {},
    onVoice: (String) -> Unit = {},
    onRequestVoicePermission: () -> Unit = {},
    onOpenMemory: () -> Unit = {},
    onDoctor: () -> Unit = {},
    onRepair: (DoctorRepairTarget) -> Unit = {},
    onOpenPro: () -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onProtect: (IndexedDocument) -> Unit = {},
    onShareAchievement: () -> Unit = {},
    onReportResponse: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val modelState by viewModel.modelState.collectAsState()
    val context = LocalContext.current
    val recognizer = remember(context) { OnDeviceCommandRecognizer(context) }
    val searchSuggestion = stringResource(R.string.memory_search_hint)
    val diagnoseSuggestion = stringResource(R.string.phone_doctor_diagnose)
    val sendLabel = stringResource(R.string.maria_command_send)
    var voiceUnavailable by remember { mutableStateOf(false) }
    var proOfferDismissed by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(viewModel.recommendedModel) }
    val speechScope = rememberCoroutineScope()
    val content = MaterialTheme.colorScheme

    DisposableEffect(recognizer) {
        onDispose { recognizer.destroy() }
    }
    DisposableEffect(context.applicationContext) {
        MariaLocalizedSpeech.warm(context.applicationContext)
        onDispose { MariaLocalizedSpeech.stop() }
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.releaseRuntime() }
    }
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier.fillMaxSize()
            .background(content.background)
            .padding(horizontal = 16.dp)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.memory_back)) }
            Text(
                text = stringResource(R.string.app_name),
                modifier = Modifier.weight(1f),
                color = content.onBackground,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = {
                state.messages.lastOrNull { !it.fromUser }?.let { message ->
                    val speech = when (message.text) {
                        "protected" -> context.getString(R.string.maria_spoken_protect_complete)
                        else -> if (message.doctorReport != null) context.getString(R.string.maria_spoken_diagnosis_attention)
                        else messageSpeech(message, context.getString(R.string.maria_command_unknown))
                    }
                    speechScope.launch {
                        MariaLocalizedSpeech.speak(context, speech, onStart = {}, onFinish = {})
                    }
                }
            }) {
                Text("▶", color = content.primary)
            }
        }

        Surface(
            color = MidiastoreColors.CardSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(14.dp))
                .padding(bottom = 8.dp),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(if (modelState.installedModel != null) R.string.maria_chat_open else R.string.maria_local_ai_description),
                    color = content.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                if (modelState.installedModel == null && !modelState.isDownloading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedModel == LocalLlmModel.QWEN_06B,
                            onClick = { selectedModel = LocalLlmModel.QWEN_06B },
                            modifier = Modifier.weight(1f),
                            label = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Qwen3 0.6B", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                                    Text("328 MiB", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                                }
                            },
                        )
                        FilterChip(
                            selected = selectedModel == LocalLlmModel.QWEN_17B,
                            onClick = { selectedModel = LocalLlmModel.QWEN_17B },
                            modifier = Modifier.weight(1f),
                            label = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Qwen3 1.7B", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                                    Text("932 MiB", maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                                }
                            },
                        )
                    }
                    Button(onClick = { viewModel.downloadModel(selectedModel) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.maria_local_ai_download))
                    }
                } else if (modelState.isDownloading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(progress = { modelState.progressPercent / 100f }, modifier = Modifier.size(28.dp))
                        Text(stringResource(R.string.maria_local_ai_progress, modelState.progressPercent), modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::cancelModelDownload) { Text(stringResource(android.R.string.cancel)) }
                    }
                } else {
                    TextButton(onClick = viewModel::deleteModel) { Text(stringResource(R.string.maria_local_ai_delete)) }
                }
                if (modelState.error != null) Text(stringResource(R.string.maria_command_unknown), color = content.error)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = false,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                if (state.messages.size <= 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
                        Text(stringResource(R.string.maria_command_hint), color = content.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { submitChat(viewModel, searchSuggestion, isProActive, onAction, onDoctor, onSubmit) }, label = { Text(searchSuggestion) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { submitChat(viewModel, diagnoseSuggestion, isProActive, onAction, onDoctor, onSubmit) }, label = { Text(diagnoseSuggestion) })
                            AssistChip(onClick = { onAction(LocalCommand.OpenPrivacySettings) }, label = { Text(stringResource(R.string.maria_intent_privacy)) })
                        }
                    }
                }
            }
            items(state.messages, key = { it.id }) { message ->
                ChatBubble(
                    message = message,
                    onOpenMemory = onOpenMemory,
                    onDoctor = onDoctor,
                    onRepair = onRepair,
                    isProActive = isProActive,
                    proOfferDismissed = proOfferDismissed,
                    onOpenPro = onOpenPro,
                    onDismissPro = { proOfferDismissed = true },
                    onCopyText = onCopyText,
                    onProtect = onProtect,
                    onShareAchievement = onShareAchievement,
                            onReportResponse = onReportResponse,
                )
            }
            if (state.isThinking) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.maria_command_listening), color = content.onSurfaceVariant)
                    }
                }
            }
        }

        if (voiceUnavailable) {
            Text(stringResource(R.string.maria_command_voice_unavailable), color = content.error, fontSize = 12.sp)
        }
        Surface(
            modifier = Modifier.fillMaxWidth()
                .padding(top = 10.dp, bottom = 12.dp)
                .border(1.dp, content.outlineVariant, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = content.surfaceVariant,
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BasicTextField(
                    value = state.input,
                    onValueChange = viewModel::setInput,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    maxLines = 2,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = content.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        submitChat(viewModel, state.input, isProActive, onAction, onDoctor, onSubmit)
                    }),
                    decorationBox = { inner ->
                        if (state.input.isBlank()) {
                            Text(
                                stringResource(R.string.maria_command_text_hint),
                                color = content.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        inner()
                    },
                )
                IconButton(onClick = {
                    voiceUnavailable = false
                    if (!recognizer.isAvailable()) {
                        voiceUnavailable = true
                    } else if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        onRequestVoicePermission()
                    } else recognizer.start(
                        onResult = { phrase ->
                            onVoice(phrase)
                            viewModel.setInput(phrase)
                            submitChat(viewModel, phrase, isProActive, onAction, onDoctor, onSubmit)
                        },
                        onFailure = { voiceUnavailable = true },
                    )
                }, modifier = Modifier.size(44.dp)) {
                    Text(
                        stringResource(R.string.maria_command_voice),
                        color = content.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Button(
                    onClick = { submitChat(viewModel, state.input, isProActive, onAction, onDoctor, onSubmit) },
                    enabled = state.input.isNotBlank() && !state.isThinking,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp).semantics { contentDescription = sendLabel },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = content.primary,
                        contentColor = content.onPrimary,
                        disabledContainerColor = content.onSurfaceVariant,
                        disabledContentColor = content.surface,
                    ),
                ) { Text("↑", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = content.onPrimary) }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: MariaChatMessage,
    onOpenMemory: () -> Unit,
    onDoctor: () -> Unit,
    onRepair: (DoctorRepairTarget) -> Unit,
    isProActive: Boolean,
    proOfferDismissed: Boolean,
    onOpenPro: () -> Unit,
    onDismissPro: () -> Unit,
    onCopyText: (String) -> Unit,
    onProtect: (IndexedDocument) -> Unit,
    onShareAchievement: () -> Unit,
    onReportResponse: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = if (message.fromUser) colors.primaryContainer else colors.surfaceVariant
    val foreground = if (message.fromUser) colors.onPrimaryContainer else colors.onSurfaceVariant
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
        Surface(color = background, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(if (message.fromUser) 0.84f else 1f)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message.fromUser) Text(message.text, color = foreground)
                else if (message.documents.isNotEmpty()) {
                    Text(stringResource(R.string.memory_count_format, message.documents.size), color = foreground, fontWeight = FontWeight.SemiBold)
                    message.documents.take(8).forEach { document ->
                        Surface(color = colors.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(document.displayName, color = colors.onSurface, fontWeight = FontWeight.Medium)
                                if (document.extractedText.isNotBlank()) {
                                    Text(document.extractedText.take(240), color = colors.onSurfaceVariant, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (document.extractedText.isNotBlank()) {
                                        TextButton(onClick = { onCopyText(document.extractedText) }) { Text(stringResource(R.string.memory_copy_text)) }
                                    }
                                    TextButton(onClick = { onProtect(document) }) {
                                        Text(stringResource(if (document.isProtectedForCleanup) R.string.memory_protected else R.string.memory_protect))
                                    }
                                }
                            }
                        }
                    }
                    TextButton(onClick = onOpenMemory) { Text(stringResource(R.string.memory_open_button)) }
                    if (!isProActive && !proOfferDismissed) {
                        Surface(color = colors.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.maria_pro_context_title), color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.maria_pro_context_body), color = colors.onSurfaceVariant, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = onOpenPro) { Text(stringResource(R.string.maria_pro_context_cta)) }
                                    TextButton(onClick = onDismissPro) { Text(stringResource(R.string.maria_pro_continue_free)) }
                                }
                            }
                        }
                    }
                } else if (message.doctorReport != null) {
                    val report = message.doctorReport
                    Text(stringResource(R.string.phone_doctor_score, report.score), color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    val context = LocalContext.current
                    Text("${stringResource(R.string.phone_doctor_storage_detail)}: ${Formatter.formatFileSize(context, report.metrics.storageFreeBytes)} / ${Formatter.formatFileSize(context, report.metrics.storageTotalBytes)}", color = foreground)
                    Text("${stringResource(R.string.phone_doctor_ram_detail)}: ${Formatter.formatFileSize(context, report.metrics.ramAvailableBytes)} / ${Formatter.formatFileSize(context, report.metrics.ramTotalBytes)}", color = foreground)
                    Text("${stringResource(R.string.phone_doctor_battery_detail)}: ${report.metrics.batteryPercent?.let { "$it%" } ?: "—"}", color = foreground)
                    Text("${stringResource(R.string.phone_doctor_diagnostic_large_files)}: ${report.metrics.largeFileCount} · ${stringResource(R.string.phone_doctor_diagnostic_duplicates)}: ${report.metrics.confirmedDuplicateGroupCount} · ${stringResource(R.string.phone_doctor_diagnostic_unprotected)}: ${report.metrics.unprotectedIndexedDocumentCount}", color = foreground)
                    if (report.diagnostics.isEmpty()) Text(stringResource(R.string.phone_doctor_no_diagnostics), color = foreground)
                    report.diagnostics.forEach { diagnostic ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(diagnosticTitle(diagnostic.code)), modifier = Modifier.weight(1f), color = foreground)
                            TextButton(onClick = { onRepair(diagnostic.repairTarget) }) { Text(stringResource(R.string.phone_doctor_repair_now)) }
                        }
                    }
                    TextButton(onClick = onDoctor) { Text(stringResource(R.string.phone_doctor_title)) }
                } else {
                    when (message.text) {
                        "" -> Text(stringResource(R.string.maria_command_hint), color = foreground)
                        "unknown" -> Text(stringResource(R.string.maria_command_unknown), color = foreground)
                        "protected" -> Text(stringResource(R.string.maria_spoken_protect_complete), color = foreground)
                        "limit" -> Text(stringResource(R.string.memory_free_limit), color = foreground)
                        "offline_model_error" -> Text(stringResource(R.string.maria_offline_model_error), color = foreground)
                        else -> Text(message.text, color = foreground)
                    }
                    if (message.text == "protected") {
                        TextButton(onClick = onShareAchievement) { Text(stringResource(R.string.share_achievement_button)) }
                    }
                }
                if (!message.fromUser && (message.text.isNotBlank() || message.documents.isNotEmpty() || message.doctorReport != null)) {
                    val reportText = if (message.text == "offline_model_error") {
                        stringResource(R.string.maria_offline_model_error)
                    } else message.text
                    TextButton(onClick = { onReportResponse(reportText) }) {
                        Text(stringResource(R.string.maria_report_response))
                    }
                }
            }
        }
    }
}

private fun diagnosticTitle(code: DoctorDiagnosticCode): Int = when (code) {
    DoctorDiagnosticCode.STORAGE_LOW -> R.string.phone_doctor_diagnostic_storage
    DoctorDiagnosticCode.LARGE_FILES -> R.string.phone_doctor_diagnostic_large_files
    DoctorDiagnosticCode.CONFIRMED_DUPLICATES -> R.string.phone_doctor_diagnostic_duplicates
    DoctorDiagnosticCode.RAM_PRESSURE -> R.string.phone_doctor_diagnostic_ram
    DoctorDiagnosticCode.BATTERY_LOW -> R.string.phone_doctor_diagnostic_battery_low
    DoctorDiagnosticCode.BATTERY_HOT -> R.string.phone_doctor_diagnostic_battery_hot
    DoctorDiagnosticCode.BATTERY_HEALTH -> R.string.phone_doctor_diagnostic_battery_health
    DoctorDiagnosticCode.UNPROTECTED_DOCUMENTS -> R.string.phone_doctor_diagnostic_unprotected
}

private fun submitChat(
    viewModel: MariaChatViewModel,
    text: String,
    isPro: Boolean,
    onAction: (LocalCommand) -> Unit,
    onDoctor: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    if (text.isBlank()) return
    onSubmit(text)
    viewModel.submit(text, isPro) { command ->
        when (command) {
            LocalCommand.OpenPhoneDoctor, is LocalCommand.FindMemory -> Unit
            else -> onAction(command)
        }
    }
}

private fun messageSpeech(message: MariaChatMessage, fallback: String): String = when {
    message.doctorReport != null -> fallback
    message.documents.isNotEmpty() -> message.documents.joinToString(", ") { it.displayName }
    else -> message.text.ifBlank { fallback }
}
