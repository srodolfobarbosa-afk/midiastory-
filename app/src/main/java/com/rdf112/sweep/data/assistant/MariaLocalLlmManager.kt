package com.rdf112.sweep.data.assistant

import com.google.ai.edge.litertlm.Backend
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
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Offline inference lifecycle. All native engine calls are serialized on one owned thread. */
class MariaLocalLlmManager(private val cacheDirectory: String) : AutoCloseable {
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
            val systemInstruction = Contents.of(
                "You are Maria, an offline assistant inside Midiastore. Answer in the user's language. " +
                    "You have no internet access. Never claim to have changed or deleted files. " +
                    "For app actions, explain the action and let the app's explicit controls perform it. " +
                    "Never request passwords, payment credentials, or private documents."
            )
            val config = ConversationConfig(systemInstruction = systemInstruction)
            val gpu = createEngine(modelFile, Backend.GPU())
            try {
                gpu.initialize()
                engine = gpu
            } catch (_: Throwable) {
                runCatching { gpu.close() }
                val cpu = createEngine(modelFile, Backend.CPU())
                cpu.initialize()
                engine = cpu
            }
            conversation = requireNotNull(engine).createConversation(config)
        }
    }

    fun sendMessageStream(prompt: String): Flow<String> = flow {
        withContext(dispatcher) {
            val active = requireNotNull(conversation) { "Local model is not initialized" }
            var hitContextLimit = false
            // LiteRT-LM 0.20.1 exposes the Flow stream as sendMessageAsync.
            active.sendMessageAsync(prompt).collect { message ->
                if (message.finishReason == "max_tokens") {
                    hitContextLimit = true
                } else if (message.finishReason == null) {
                    val chunk = message.toString()
                    if (chunk.isNotBlank()) emit(chunk)
                }
            }
            if (hitContextLimit) {
                conversation?.close()
                conversation = requireNotNull(engine).createConversation(
                    ConversationConfig(systemInstruction = Contents.of("You are Maria, a helpful offline assistant. Never claim actions were performed."))
                )
            }
        }
    }.flowOn(dispatcher)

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
