package com.rdf112.sweep.data.assistant

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

/** Optional Android system-model provider. Returning null means the caller should try local Qwen. */
class AndroidGeminiNanoProvider : AutoCloseable {
    private var model: GenerativeModel? = runCatching { Generation.getClient() }.getOrNull()

    suspend fun generate(prompt: String): String? {
        val client = model ?: return null
        return try {
            when (client.checkStatus()) {
                FeatureStatus.AVAILABLE -> Unit
                FeatureStatus.DOWNLOADABLE -> client.download().collect { }
                else -> return null
            }
            if (client.checkStatus() != FeatureStatus.AVAILABLE) return null

            client.generateContent(prompt.take(MAX_PROMPT_CHARACTERS))
                .candidates
                .firstOrNull()
                ?.text
                ?.takeIf(String::isNotBlank)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    override fun close() {
        runCatching { model?.close() }
        model = null
    }

    private companion object {
        const val MAX_PROMPT_CHARACTERS = 4_000
    }
}
