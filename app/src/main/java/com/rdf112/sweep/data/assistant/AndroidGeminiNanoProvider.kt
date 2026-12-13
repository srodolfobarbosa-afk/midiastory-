package com.rdf112.sweep.data.assistant

import android.util.Log
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

/** Optional Android system-model provider. Returning null means the caller should try local Qwen. */
class AndroidGeminiNanoProvider : AutoCloseable {
    @Volatile
    private var permanentlyUnavailable = false

    private var model: GenerativeModel? = runCatching { Generation.getClient() }
        .onFailure { Log.e(LOG_TAG, "Gemini Nano client initialization failed", it) }
        .getOrNull()

    suspend fun generate(prompt: String): String? {
        if (permanentlyUnavailable) return null
        val client = model ?: run {
            permanentlyUnavailable = true
            Log.i(LOG_TAG, "Gemini Nano unavailable; local Qwen3 may be used")
            return null
        }
        return try {
            when (client.checkStatus()) {
                FeatureStatus.AVAILABLE -> Log.i(LOG_TAG, "Gemini Nano is available")
                FeatureStatus.DOWNLOADABLE -> {
                    Log.i(LOG_TAG, "Gemini Nano download requested")
                    client.download().collect { }
                }
                else -> {
                    permanentlyUnavailable = true
                    Log.i(LOG_TAG, "Gemini Nano is unavailable on this device; routing directly to local Qwen3")
                    return null
                }
            }
            if (client.checkStatus() != FeatureStatus.AVAILABLE) {
                permanentlyUnavailable = true
                return null
            }

            client.generateContent(prompt.take(MAX_PROMPT_CHARACTERS))
                .candidates
                .firstOrNull()
                ?.text
                ?.takeIf(String::isNotBlank)
                .also { result ->
                    val status = if (result == null) "Gemini Nano returned no text" else "Gemini Nano returned a response"
                    Log.i(LOG_TAG, status)
                }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            permanentlyUnavailable = true
            Log.e(LOG_TAG, "Gemini Nano generation failed; routing directly to local Qwen3", error)
            null
        }
    }

    @Synchronized
    override fun close() {
        runCatching { model?.close() }
        model = null
    }

    private companion object {
        const val LOG_TAG = "MariaLlm"
        const val MAX_PROMPT_CHARACTERS = 4_000
    }
}
