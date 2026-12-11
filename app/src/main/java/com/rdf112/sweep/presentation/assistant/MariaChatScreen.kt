package com.rdf112.sweep.presentation.assistant

import android.app.Activity
import android.speech.RecognizerIntent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rdf112.sweep.R
import com.rdf112.sweep.data.assistant.LocalLlmModel
import com.rdf112.sweep.data.assistant.OnDeviceCommandRecognizer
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
    val voiceLabel = stringResource(R.string.maria_command_voice)
    val voicePromptHint = stringResource(R.string.maria_command_text_hint)
    var voiceUnavailable by remember { mutableStateOf(false) }
    val voicePromptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val phrase = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (phrase.isNotBlank()) {
            voiceUnavailable = false
            onVoice(phrase)
            viewModel.setInput(phrase)
            submitChat(viewModel, phrase, isProActive, onAction, onDoctor, onSubmit)
        }
    }
    var proOfferDismissed by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(viewModel.recommendedModel) }
    var showModelPanel by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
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

    // Always keep the latest streamed response visible above the keyboard.
    val lastMessageLength = state.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(state.messages.size, lastMessageLength, state.isThinking) {
        val targetIndex = state.messages.size
        if (targetIndex > 0) {
            runCatching { listState.animateScrollToItem(targetIndex) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(content.background)
            .padding(horizontal = 16.dp)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.memory_back), fontWeight = FontWeight.SemiBold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = content.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val installed = modelState.installedModel
                val subtitleLabel = if (installed != null) {
                    val modelTag = if (installed == LocalLlmModel.QWEN_17B) "Qwen3 1.7B" else "Qwen3 0.6B"
                    "$modelTag · ${stringResource(R.string.on_device_label)}"
                } else {
                    stringResource(R.string.maria_local_ai_download)
                }
                Text(
                    text = subtitleLabel,
                    color = content.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.clickable { showModelPanel = !showModelPanel },
                )
            }
            IconButton(
                onClick = {
                    state.messages.lastOrNull { !it.fromUser }?.let { message ->
                        val speech = when (message.text) {
                            "protected" -> context.getString(R.string.maria_spoken_protect_complete)
                            "privacy_opened" -> context.getString(R.string.maria_spoken_privacy_opened)
                            "settings_opened" -> context.getString(R.string.maria_spoken_settings_opened)
                            "compressor_opened" -> context.getString(R.string.maria_spoken_compressor_opened)
                            "memory_opened" -> context.getString(R.string.maria_spoken_memory_opened)
                            "review_opened" -> context.getString(R.string.maria_spoken_review_opened)
                            else -> if (message.doctorReport != null) {
                                context.getString(R.string.maria_spoken_diagnosis_attention)
                            } else {
                                messageSpeech(message, context.getString(R.string.maria_command_unknown))
                            }
                        }
                        speechScope.launch {
                            MariaLocalizedSpeech.speak(context, speech, onStart = {}, onFinish = {})
                        }
                    }
                },
                modifier = Modifier
                    .size(40.dp)
                    .background(content.primary.copy(alpha = 0.12f), CircleShape),
            ) {
                SpeakerVectorIcon(tint = content.primary, modifier = Modifier.size(20.dp))
            }
        }

        // Keep chat clean by default; show the optional offline AI setup card only while downloading or when tapped.
        if (modelState.isDownloading || showModelPanel) {
            Surface(
                color = MidiastoreColors.CardSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(18.dp)),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            if (modelState.installedModel != null) R.string.maria_chat_open
                            else R.string.maria_local_ai_description,
                        ),
                        color = content.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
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
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text("Qwen3 0.6B", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                                        Text("328 MiB", maxLines = 1, softWrap = false, fontSize = 12.sp)
                                    }
                                },
                            )
                            FilterChip(
                                selected = selectedModel == LocalLlmModel.QWEN_17B,
                                onClick = { selectedModel = LocalLlmModel.QWEN_17B },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text("Qwen3 1.7B", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                                        Text("932 MiB", maxLines = 1, softWrap = false, fontSize = 12.sp)
                                    }
                                },
                            )
                        }
                        Button(
                            onClick = { viewModel.downloadModel(selectedModel) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Text(stringResource(R.string.maria_local_ai_download), fontWeight = FontWeight.SemiBold)
                        }
                    } else if (modelState.isDownloading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(
                                progress = { modelState.progressPercent / 100f },
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp,
                            )
                            Text(
                                stringResource(R.string.maria_local_ai_progress, modelState.progressPercent),
                                modifier = Modifier.weight(1f),
                                color = content.onSurface,
                            )
                            TextButton(onClick = viewModel::cancelModelDownload) {
                                Text(stringResource(android.R.string.cancel))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.deleteModel()
                                    showModelPanel = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    stringResource(R.string.maria_local_ai_delete),
                                    color = content.error,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(
                                onClick = { showModelPanel = false },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    stringResource(R.string.memory_back),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (modelState.error != null) {
                        Text(stringResource(R.string.maria_offline_model_error), color = content.error, fontSize = 13.sp)
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "welcome") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.maria_command_hint),
                            color = content.onSurfaceVariant,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        AssistChip(
                            onClick = { submitChat(viewModel, searchSuggestion, isProActive, onAction, onDoctor, onSubmit) },
                            label = { Text(searchSuggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { submitChat(viewModel, diagnoseSuggestion, isProActive, onAction, onDoctor, onSubmit) },
                                label = { Text(diagnoseSuggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                            AssistChip(
                                onClick = { onAction(LocalCommand.OpenPrivacySettings) },
                                label = { Text(stringResource(R.string.maria_intent_privacy), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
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
                item(key = "thinking") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("...", color = content.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }

        if (voiceUnavailable) {
            Text(
                text = stringResource(R.string.maria_command_voice_unavailable),
                color = content.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        // Gemini-style rounded pill composer anchored above keyboard.
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp)
                .border(1.dp, content.outlineVariant, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = MidiastoreColors.CardSurface,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BasicTextField(
                    value = state.input,
                    onValueChange = viewModel::setInput,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = content.onSurface,
                        fontSize = 15.sp,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        submitChat(viewModel, state.input, isProActive, onAction, onDoctor, onSubmit)
                    }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (state.input.isBlank()) {
                                Text(
                                    text = stringResource(R.string.maria_command_text_hint),
                                    color = content.onSurfaceVariant,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    },
                )
                IconButton(
                    onClick = {
                        voiceUnavailable = false
                        val launchedDialog = runCatching {
                            voicePromptLauncher.launch(
                                OnDeviceCommandRecognizer.buildVoicePromptIntent(voicePromptHint)
                            )
                            true
                        }.getOrDefault(false)
                        if (launchedDialog) return@IconButton
                        if (!recognizer.isAvailable()) {
                            voiceUnavailable = true
                        } else if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            onRequestVoicePermission()
                        } else {
                            recognizer.start(
                                onResult = { phrase ->
                                    onVoice(phrase)
                                    viewModel.setInput(phrase)
                                    submitChat(viewModel, phrase, isProActive, onAction, onDoctor, onSubmit)
                                },
                                onFailure = { errorCode ->
                                    if (!OnDeviceCommandRecognizer.isSilentOrCancelledError(errorCode)) {
                                        voiceUnavailable = true
                                    }
                                },
                            )
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .semantics { contentDescription = voiceLabel },
                ) {
                    MicVectorIcon(tint = content.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                val canSend = state.input.isNotBlank() && !state.isThinking
                Button(
                    onClick = { submitChat(viewModel, state.input, isProActive, onAction, onDoctor, onSubmit) },
                    enabled = canSend,
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = sendLabel },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = content.primary,
                        contentColor = content.onPrimary,
                        disabledContainerColor = content.onSurface.copy(alpha = 0.12f),
                        disabledContentColor = content.onSurface.copy(alpha = 0.38f),
                    ),
                ) {
                    ArrowUpVectorIcon(
                        tint = if (canSend) content.onPrimary else content.onSurface.copy(alpha = 0.38f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MicVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.12f),
            size = Size(w * 0.28f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke,
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.34f),
            size = Size(w * 0.56f, h * 0.36f),
            style = stroke,
        )
        drawLine(color = tint, start = Offset(w * 0.5f, h * 0.70f), end = Offset(w * 0.5f, h * 0.88f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.34f, h * 0.88f), end = Offset(w * 0.66f, h * 0.88f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun ArrowUpVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.12f
        val w = size.width
        val h = size.height
        drawLine(color = tint, start = Offset(w * 0.5f, h * 0.80f), end = Offset(w * 0.5f, h * 0.22f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.26f, h * 0.44f)
            lineTo(w * 0.5f, h * 0.20f)
            lineTo(w * 0.74f, h * 0.44f)
        }
        drawPath(path = head, color = tint, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SpeakerVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(w * 0.16f, h * 0.38f)
            lineTo(w * 0.34f, h * 0.38f)
            lineTo(w * 0.56f, h * 0.20f)
            lineTo(w * 0.56f, h * 0.80f)
            lineTo(w * 0.34f, h * 0.62f)
            lineTo(w * 0.16f, h * 0.62f)
            close()
        }
        drawPath(path = body, color = tint)
        drawArc(
            color = tint,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(w * 0.54f, h * 0.30f),
            size = Size(w * 0.22f, h * 0.40f),
            style = stroke,
        )
        drawArc(
            color = tint,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(w * 0.62f, h * 0.18f),
            size = Size(w * 0.28f, h * 0.64f),
            style = stroke,
        )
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
    val background = if (message.fromUser) colors.primaryContainer else MidiastoreColors.CardSurface
    val foreground = if (message.fromUser) colors.onPrimaryContainer else colors.onSurface
    val bubbleShape = if (message.fromUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = background,
            shape = bubbleShape,
            modifier = Modifier
                .fillMaxWidth(if (message.fromUser) 0.84f else 0.96f)
                .then(
                    if (!message.fromUser) Modifier.border(1.dp, MidiastoreColors.CardStroke, bubbleShape)
                    else Modifier,
                ),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message.fromUser) {
                    Text(message.text, color = foreground, fontSize = 15.sp, lineHeight = 21.sp)
                } else if (message.documents.isNotEmpty()) {
                    Text(stringResource(R.string.memory_count_format, message.documents.size), color = foreground, fontWeight = FontWeight.SemiBold)
                    message.documents.take(8).forEach { document ->
                        Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                        Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                    val resolvedText = when (message.text) {
                        "" -> null
                        "unknown" -> stringResource(R.string.maria_command_unknown)
                        "protected" -> stringResource(R.string.maria_spoken_protect_complete)
                        "limit" -> stringResource(R.string.memory_free_limit)
                        "offline_model_error" -> stringResource(R.string.maria_offline_model_error)
                        "privacy_opened" -> stringResource(R.string.maria_spoken_privacy_opened)
                        "settings_opened" -> stringResource(R.string.maria_spoken_settings_opened)
                        "compressor_opened" -> stringResource(R.string.maria_spoken_compressor_opened)
                        "memory_opened" -> stringResource(R.string.maria_spoken_memory_opened)
                        "review_opened" -> stringResource(R.string.maria_spoken_review_opened)
                        else -> message.text
                    }
                    if (!resolvedText.isNullOrBlank()) {
                        Text(resolvedText, color = foreground, fontSize = 15.sp, lineHeight = 22.sp)
                    }
                    if (message.text == "protected") {
                        TextButton(onClick = onShareAchievement) { Text(stringResource(R.string.share_achievement_button)) }
                    }
                }
                if (!message.fromUser && (message.text.isNotBlank() || message.documents.isNotEmpty() || message.doctorReport != null)) {
                    val reportText = if (message.text == "offline_model_error") {
                        stringResource(R.string.maria_offline_model_error)
                    } else message.text
                    TextButton(
                        onClick = { onReportResponse(reportText) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.maria_report_response),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                        )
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
