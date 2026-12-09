package com.rdf112.sweep.data.assistant

import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Offline inference lifecycle. All native engine calls are serialized on one owned thread. */
class MariaLocalLlmManager(private val cacheDirectory: String) : AutoCloseable {
    private companion object {
        const val LOG_TAG = "MariaLlm"
        const val CONTEXT_TOKEN_LIMIT = 2048
        const val MAX_OUTPUT_TOKENS = 384
        const val MAX_PROMPT_CHARACTERS = 1200
        const val CONTEXT_SAFETY_MARGIN = 256
    }

    private val systemInstruction = Contents.of(
        "You are Maria, an offline assistant inside Midiastore. Answer in the user's language. " +
            "You have no internet access. Never claim to have changed or deleted files. " +
            "For app actions, explain the action and let the app's explicit controls perform it. " +
            "Never request passwords, payment credentials, or private documents."
    )
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "maria-local-llm").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun initialize(modelFile: File) {
        withContext(dispatcher) {
            if (engine != null && conversation != null) return@withContext
            check(modelFile.isFile) { "Local model is not installed" }
            Log.i(LOG_TAG, "Initializing LiteRT-LM model with CPU backend")
            val cpu = createEngine(modelFile, Backend.CPU())
            try {
                cpu.initialize()
                engine = cpu
                conversation = newConversation()
                Log.i(LOG_TAG, "LiteRT-LM model initialized with CPU backend")
            } catch (error: Throwable) {
                runCatching { cpu.close() }
                engine = null
                conversation = null
                Log.e(LOG_TAG, "LiteRT-LM CPU initialization failed", error)
                throw error
            }
        }
    }

    fun sendMessageStream(prompt: String): Flow<String> = flow {
        val boundedPrompt = prompt.take(MAX_PROMPT_CHARACTERS)
        Log.i(LOG_TAG, "sendMessageAsync started; promptChars=${boundedPrompt.length}")
        var active = requireNotNull(conversation) { "Local model is not initialized" }
        // LiteRT-LM 0.20.1's streamed Message has no finishReason field. Reset
        // proactively before the estimated prompt + response could fill its context.
        val projectedTokens = active.getTokenCount() + boundedPrompt.length +
            MAX_OUTPUT_TOKENS + CONTEXT_SAFETY_MARGIN
        if (projectedTokens >= CONTEXT_TOKEN_LIMIT) {
            active.close()
            conversation = newConversation()
            active = requireNotNull(conversation)
        }

        var receivedVisibleText = false
        active.sendMessageAsync(
            boundedPrompt,
            extraContext = mapOf("enable_thinking" to false),
            maxOutputToken = MAX_OUTPUT_TOKENS,
        ).collect { message ->
            // In LiteRT-LM 0.20.1, visible text is in contents. Hidden channels
            // (including "thought") are separate and must never enter the chat UI.
            val chunk = message.contents.contents
                .filterIsInstance<Content.Text>()
                .joinToString(separator = "") { it.text }
            if (chunk.isNotBlank()) {
                if (!receivedVisibleText) {
                    receivedVisibleText = true
                    Log.i(LOG_TAG, "First visible Qwen3 token received")
                }
                emit(chunk)
            }
        }
        if (!receivedVisibleText) {
            Log.w(LOG_TAG, "Qwen3 completed without visible text")
        }
    }.onCompletion { error ->
        when (error) {
            null -> Log.i(LOG_TAG, "onDone: Qwen3 stream completed")
            is CancellationException -> Log.i(LOG_TAG, "Qwen3 stream cancelled")
            else -> Log.e(LOG_TAG, "onError: Qwen3 stream failed", error)
        }
    }.flowOn(dispatcher)

    private fun newConversation() = requireNotNull(engine).createConversation(
        ConversationConfig(systemInstruction = systemInstruction)
    )

    private fun createEngine(modelFile: File, backend: Backend) = Engine(
        EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = backend,
            maxNumTokens = 2048,
            cacheDir = cacheDirectory,
        )
    )

    fun releaseModel() {
        runCatching {
            executor.submit {
                runCatching { conversation?.close() }
                conversation = null
                runCatching { engine?.close() }
                engine = null
            }.get(10, TimeUnit.SECONDS)
        }
    }

    override fun close() {
        releaseModel()
        runCatching { conversation?.close() }
        conversation = null
        runCatching { engine?.close() }
        engine = null
        dispatcher.close()
        executor.shutdownNow()
    }
}
