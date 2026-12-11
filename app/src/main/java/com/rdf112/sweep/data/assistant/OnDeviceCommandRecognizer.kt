package com.rdf112.sweep.data.assistant

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.appcompat.app.AppCompatDelegate
import com.rdf112.sweep.domain.assistant.LocalCommand
import java.util.Locale

/** Optional fully local intent refinement plug-in boundary; the deterministic parser never depends on it. */
interface OptionalOnDeviceCommandEnhancer {
    fun isAvailable(context: Context): Boolean
    suspend fun refine(text: String, localeTag: String): LocalCommand?
}

/** Speech input using Android's on-device recognizer only. Text entry and LocalCommandParser are the fallback. */
class OnDeviceCommandRecognizer(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private fun isOnDeviceAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)

    fun isAvailable(): Boolean = isOnDeviceAvailable() ||
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    fun start(onResult: (String) -> Unit, onFailure: (Int) -> Unit) {
        if (!isAvailable()) {
            onFailure(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        destroy()
        val useOnDevice = isOnDeviceAvailable()
        val engine = if (useOnDevice) {
            runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext) }.getOrNull()
        } else {
            runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
        }
        if (engine == null) {
            onFailure(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        recognizer = engine
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onError(error: Int) {
                recognizer = null
                engine.destroy()
                onFailure(error)
            }

            override fun onResults(results: Bundle?) {
                val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                recognizer = null
                engine.destroy()
                if (phrase.isNotBlank()) onResult(phrase) else onFailure(SpeechRecognizer.ERROR_NO_MATCH)
            }
        })
        val locale = AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            if (useOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { engine.startListening(intent) }
            .onFailure {
                recognizer = null
                engine.destroy()
                onFailure(SpeechRecognizer.ERROR_CLIENT)
            }
    }

    fun cancel() {
        runCatching { recognizer?.cancel() }
    }

    fun destroy() {
        val active = recognizer
        recognizer = null
        runCatching { active?.cancel() }
        runCatching { active?.destroy() }
    }

    companion object {
        fun buildVoicePromptIntent(prompt: String): Intent {
            val locale = AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault()
            return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
        }

        fun isSilentOrCancelledError(error: Int): Boolean {
            return error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
        }
    }
}
