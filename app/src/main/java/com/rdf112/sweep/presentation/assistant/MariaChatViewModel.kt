package com.rdf112.sweep.presentation.assistant

import android.app.Application
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rdf112.sweep.R
import com.rdf112.sweep.data.assistant.AndroidGeminiNanoProvider
import com.rdf112.sweep.data.assistant.LocalLlmModel
import com.rdf112.sweep.data.assistant.LocalLlmModelManager
import com.rdf112.sweep.data.assistant.MariaLocalLlmManager
import com.rdf112.sweep.data.doctor.PhoneDoctorRepository
import com.rdf112.sweep.data.memory.DocumentSearchRepository
import com.rdf112.sweep.data.memory.IndexedDocument
import com.rdf112.sweep.domain.assistant.LocalCommand
import com.rdf112.sweep.domain.assistant.LocalCommandParser
import com.rdf112.sweep.domain.assistant.MemoryCommandCategory
import com.rdf112.sweep.domain.doctor.PhoneHealthReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class MariaChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val documents: List<IndexedDocument> = emptyList(),
    val doctorReport: PhoneHealthReport? = null,
)

data class MariaChatUiState(
    val messages: List<MariaChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val input: String = "",
)

/** Session-only assistant state. All lookups and diagnostics run against local Android/app data. */
class MariaChatViewModel(application: Application) : AndroidViewModel(application) {
    private companion object {
        const val LOG_TAG = "MariaLlm"
        const val GEMINI_NANO_TIMEOUT_MILLIS = 2_500L
        val FREE_SPACE_QUESTION_PHRASES = listOf(
            "quanto espaco livre",
            "quanto espaco disponivel",
            "quanto espaco eu tenho",
            "quanto espaco tenho",
            "quanto de espaco livre",
            "quanto armazenamento livre",
            "quanto armazenamento disponivel",
            "quantos gb livres",
            "how much free space",
            "how much space do i have",
            "how much storage is free",
            "how much storage do i have",
            "cuanto espacio libre",
            "cuanto espacio disponible",
            "cuanto espacio tengo",
            "combien d espace libre",
            "wie viel speicher ist frei",
            "quanto spazio libero",
            "berapa ruang kosong",
            "????? ??? ????",
            "????? ??????? ????",
            "?? ??????? ???????",
            "?? ????? ?????",
            "??????? ????????",
            "??????",
            "????",
            "????",
            "????",
            "????",
            "?? ??",
            "?? ??",
            "?? ?????? ????",
            "?? ??????? ????",
            "??????? ?????????? ?????",
            "??????? ?????? ????????",
        )
    }

    private val appContext = application.applicationContext
    private val modelManager = LocalLlmModelManager(appContext)
    private val localLlm = MariaLocalLlmManager(application.cacheDir.path)
    private var geminiNano: AndroidGeminiNanoProvider? = null
    val modelState = modelManager.state
    val recommendedModel: LocalLlmModel = modelManager.recommendedModel()
    private val documents = DocumentSearchRepository(appContext)
    private val doctor = PhoneDoctorRepository(appContext)
    private val mutableState = MutableStateFlow(MariaChatUiState())
    private var modelDownloadJob: Job? = null
    private var responseJob: Job? = null
    private val ids = AtomicLong()
    val state: StateFlow<MariaChatUiState> = mutableState.asStateFlow()

    fun setInput(value: String) = mutableState.update { it.copy(input = value) }

    fun downloadModel(model: LocalLlmModel = recommendedModel) {
        modelDownloadJob?.cancel()
        modelDownloadJob = viewModelScope.launch { runCatching { modelManager.download(model) } }
    }

    fun cancelModelDownload() { modelDownloadJob?.cancel() }

    fun releaseRuntime() {
        responseJob?.cancel()
        responseJob = null
        mutableState.update { it.copy(isThinking = false) }
        val nativeModel = geminiNano
        geminiNano = null
        viewModelScope.launch(Dispatchers.IO) {
            localLlm.releaseModel()
            runCatching { nativeModel?.close() }
        }
    }

    fun deleteModel() {
        localLlm.releaseModel()
        modelManager.deleteInstalledModel()
    }

    fun submit(
        raw: String = mutableState.value.input,
        isPro: Boolean,
        onAction: (LocalCommand) -> Unit,
    ) {
        val input = raw.trim()
        if (input.isEmpty() || mutableState.value.isThinking) return
        mutableState.update { it.copy(input = "", isThinking = true) }
        append(fromUser = true, text = input)
        responseJob = viewModelScope.launch {
            try {
                val parsed = LocalCommandParser.parse(input)
                if (parsed is LocalCommand.Unknown && isFreeSpaceQuestion(input)) {
                    val answer = readAvailableStorageAnswer()
                    if (answer != null) {
                        Log.i(LOG_TAG, "Answered free-storage question from shared-storage StatFs")
                        append(fromUser = false, text = answer)
                        return@launch
                    }
                }
                when (parsed) {
                    is LocalCommand.FindMemory -> {
                        val query = parsed.query
                        val found = runCatching { documents.search(query, parsed.category?.toStoreCategory(), isPro) }
                            .getOrDefault(emptyList())
                        append(fromUser = false, text = if (found.isEmpty()) "unknown" else "found", documents = found)
                        onAction(parsed)
                    }
                    LocalCommand.OpenPhoneDoctor -> {
                        onAction(parsed)
                        val report = runCatching { doctor.diagnose() }.getOrNull()
                        append(fromUser = false, text = "", doctorReport = report)
                    }
                    is LocalCommand.ProtectMemoryResults -> {
                        val category = parsed.category?.toStoreCategory()
                        val found = runCatching { documents.search(parsed.query, category, isPro) }.getOrDefault(emptyList())
                        val alreadyProtected = found.count { it.isProtectedForCleanup }
                        var newlyProtected = 0
                        val existing = runCatching { documents.protectedCount() }.getOrDefault(0)
                        val allowance = if (isPro) Int.MAX_VALUE else (10 - existing).coerceAtLeast(0)
                        for (document in found) {
                            if (newlyProtected >= allowance) break
                            if (document.isProtected || document.isAutoProtected || document.category.isSensitive) continue
                            when (documents.setProtected(document.mediaUri, true, isPro)) {
                                com.rdf112.sweep.data.memory.ProtectionUpdate.Updated -> newlyProtected++
                                com.rdf112.sweep.data.memory.ProtectionUpdate.FreeLimitReached -> break
                                com.rdf112.sweep.data.memory.ProtectionUpdate.Missing -> Unit
                            }
                        }
                        append(
                            fromUser = false,
                            text = when {
                                newlyProtected + alreadyProtected > 0 -> "protected"
                                !isPro && existing >= 10 -> "limit"
                                else -> "unknown"
                            },
                        )
                        onAction(parsed)
                    }
                    else -> {
                        onAction(parsed)
                        if (parsed is LocalCommand.Unknown) {
                            val found = runCatching { documents.search(input, isPro = isPro) }.getOrDefault(emptyList())
                            val installedModel = modelManager.installedModel()
                            val responseId = append(fromUser = false, text = "")
                            val deviceSummary = buildDeviceStorageContext()
                            val evidence = found.take(5).joinToString("\n") {
                                "${it.displayName}: ${it.extractedText.take(350)}"
                            }
                            val activeLocale = AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault()
                            val activeLanguage = activeLocale.getDisplayLanguage(Locale.ENGLISH).ifBlank { "Portuguese" }
                            val contextualPrompt = buildString {
                                append("[").append(activeLanguage).append("] ")
                                append(input.take(900))
                                if (deviceSummary.isNotBlank()) {
                                    append("\n(").append(deviceSummary).append(")")
                                }
                                if (evidence.isNotBlank()) {
                                    append("\n\nOCR:\n").append(evidence)
                                }
                            }
                            val nanoPrompt = buildString {
                                append(
                                    "You are Maria, a concise offline assistant inside Midiastore. Answer naturally in the user's language. " +
                                        "Never invent facts you are unsure about. Never claim to have changed or deleted files. " +
                                        "Never ask for passwords or payment credentials.\n\n",
                                )
                                append("User: ").append(contextualPrompt)
                            }
                            val nanoReply = withTimeoutOrNull(GEMINI_NANO_TIMEOUT_MILLIS) {
                                (geminiNano ?: AndroidGeminiNanoProvider().also { geminiNano = it })
                                    .generate(nanoPrompt)
                            }
                            if (!nanoReply.isNullOrBlank()) {
                                Log.i(LOG_TAG, "Gemini Nano answered the chat request")
                                updateAssistantMessage(responseId, text = nanoReply)
                            } else if (installedModel != null) {
                                try {
                                    localLlm.initialize(modelManager.modelFile(installedModel))
                                    var receivedVisibleText = false
                                    localLlm.sendMessageStream(contextualPrompt).collect { chunk ->
                                        receivedVisibleText = true
                                        mutableState.update { state ->
                                            state.copy(messages = state.messages.map { message ->
                                                if (message.id == responseId) message.copy(text = message.text + chunk) else message
                                            })
                                        }
                                    }
                                    if (!receivedVisibleText) {
                                        updateAssistantMessage(responseId, text = "offline_model_error")
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Throwable) {
                                    Log.e(LOG_TAG, "Qwen3 response failed", error)
                                    val responseIsBlank = mutableState.value.messages
                                        .firstOrNull { it.id == responseId }
                                        ?.text
                                        .isNullOrBlank()
                                    if (responseIsBlank) {
                                        updateAssistantMessage(responseId, text = "offline_model_error")
                                    }
                                }
                            } else {
                                updateAssistantMessage(
                                    responseId,
                                    text = if (found.isEmpty()) "unknown" else "found",
                                    documents = found,
                                )
                            }
                        } else {
                            append(fromUser = false, text = actionFeedbackCode(parsed))
                        }
                    }
                }
            } finally {
                mutableState.update { it.copy(isThinking = false) }
            }
        }
    }

    private fun actionFeedbackCode(command: LocalCommand): String = when (command) {
        LocalCommand.OpenPrivacySettings -> "privacy_opened"
        LocalCommand.OpenAppSettings -> "settings_opened"
        LocalCommand.CompressHeavyVideos -> "compressor_opened"
        LocalCommand.OpenBatterySettings -> "settings_opened"
        LocalCommand.StartSmartCleanup -> "review_opened"
        else -> "review_opened"
    }

    private fun buildDeviceStorageContext(): String = runCatching {
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        val freeText = Formatter.formatFileSize(appContext, stat.availableBytes)
        val totalText = Formatter.formatFileSize(appContext, stat.totalBytes)
        "${appContext.getString(R.string.storage_free_subline, freeText)} / $totalText"
    }.getOrDefault("")

    private fun isFreeSpaceQuestion(input: String): Boolean {
        val normalized = LocalCommandParser.normalize(input)
        return FREE_SPACE_QUESTION_PHRASES.any { phrase -> val n = LocalCommandParser.normalize(phrase); n.isNotBlank() && normalized.contains(n) }
    }

    private fun readAvailableStorageAnswer(): String? = runCatching {
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        appContext.getString(
            R.string.storage_free_subline,
            Formatter.formatFileSize(appContext, stat.availableBytes),
        )
    }.onFailure { error ->
        Log.w(LOG_TAG, "Unable to read shared-storage space for Maria", error)
    }.getOrNull()

    fun removeThinkingIfInterrupted() = mutableState.update { it.copy(isThinking = false) }

    fun protectDocument(document: IndexedDocument, isPro: Boolean) {
        if (document.isAutoProtected || document.isProtected) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = documents.setProtected(document.mediaUri, true, isPro)
            if (result == com.rdf112.sweep.data.memory.ProtectionUpdate.Updated) {
                mutableState.update { state ->
                    state.copy(messages = state.messages.map { message ->
                        message.copy(documents = message.documents.map { item ->
                            if (item.mediaUri == document.mediaUri) item.copy(isProtected = true) else item
                        })
                    })
                }
                append(fromUser = false, text = "protected")
            } else if (result == com.rdf112.sweep.data.memory.ProtectionUpdate.FreeLimitReached) {
                append(fromUser = false, text = "limit")
            }
        }
    }

    private fun append(
        fromUser: Boolean,
        text: String,
        documents: List<IndexedDocument> = emptyList(),
        doctorReport: PhoneHealthReport? = null,
    ): Long {
        val id = ids.incrementAndGet()
        mutableState.update { it.copy(messages = it.messages + MariaChatMessage(id, fromUser, text, documents, doctorReport)) }
        return id
    }

    private fun updateAssistantMessage(
        id: Long,
        text: String,
        documents: List<IndexedDocument> = emptyList(),
    ) {
        mutableState.update { state ->
            state.copy(messages = state.messages.map { message ->
                if (message.id == id) message.copy(text = text, documents = documents) else message
            })
        }
    }

    private fun MemoryCommandCategory.toStoreCategory() = when (this) {
        MemoryCommandCategory.PIX_RECEIPT -> com.rdf112.sweep.data.memory.MemoryCategory.PIX_RECEIPT
        MemoryCommandCategory.BILL_BOLETO -> com.rdf112.sweep.data.memory.MemoryCategory.BILL_BOLETO
        MemoryCommandCategory.PASSWORD_WIFI -> com.rdf112.sweep.data.memory.MemoryCategory.PASSWORD_WIFI
        MemoryCommandCategory.DOC_HEALTH -> com.rdf112.sweep.data.memory.MemoryCategory.DOC_HEALTH
    }

    override fun onCleared() {
        modelDownloadJob?.cancel()
        geminiNano?.close()
        localLlm.close()
        super.onCleared()
    }
}
