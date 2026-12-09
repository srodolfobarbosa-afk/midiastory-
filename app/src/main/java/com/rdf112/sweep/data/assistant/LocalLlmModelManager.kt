package com.rdf112.sweep.data.assistant

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class LocalLlmModel(val fileName: String, val url: String, val estimatedBytes: Long) {
    QWEN_06B(
        "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        328L * 1024 * 1024,
    ),
    QWEN_17B(
        "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        932L * 1024 * 1024,
    ),
}

data class LocalModelDownloadState(
    val model: LocalLlmModel? = null,
    val progressPercent: Int = 0,
    val isDownloading: Boolean = false,
    val installedModel: LocalLlmModel? = null,
    val error: String? = null,
)

/** Stores optional model weights only in private app storage; never bundles them in the APK/AAB. */
class LocalLlmModelManager(context: Context) {
    private val appContext = context.applicationContext
    private val modelDirectory = File(appContext.filesDir, "models").apply { mkdirs() }
    private val mutableState = MutableStateFlow(LocalModelDownloadState(installedModel = installedModel()))
    val state: StateFlow<LocalModelDownloadState> = mutableState.asStateFlow()

    fun recommendedModel(): LocalLlmModel {
        val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(manager::getMemoryInfo).totalMem
        return if (memory < 6L * 1024 * 1024 * 1024) LocalLlmModel.QWEN_06B else LocalLlmModel.QWEN_17B
    }

    fun installedModel(): LocalLlmModel? = LocalLlmModel.entries.firstOrNull { File(modelDirectory, it.fileName).isFile }

    suspend fun download(model: LocalLlmModel) = withContext(Dispatchers.IO) {
        val destination = File(modelDirectory, model.fileName)
        val temporary = File(modelDirectory, "${model.fileName}.part")
        mutableState.value = LocalModelDownloadState(model, 0, true, installedModel())
        var connection: HttpURLConnection? = null
        try {
            check(modelDirectory.usableSpace >= model.estimatedBytes + MIN_DOWNLOAD_HEADROOM_BYTES) {
                "Not enough free space to install this offline model"
            }
            connection = (URL(model.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                connect()
            }
            check(connection.responseCode in 200..299) { "Download failed (${connection.responseCode})" }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: model.estimatedBytes
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 16)
                    var received = 0L
                    while (true) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        mutableState.value = LocalModelDownloadState(
                            model = model,
                            progressPercent = ((received * 100 / total).toInt()).coerceIn(0, 99),
                            isDownloading = true,
                        )
                    }
                    output.flush()
                    check(received > 0) { "Downloaded model is empty" }
                    check(received >= model.estimatedBytes * 9L / 10L) {
                        "The downloaded file is smaller than the expected model"
                    }
                }
            }
            check(temporary.renameTo(destination)) { "Could not finalize model file" }
            mutableState.value = LocalModelDownloadState(model, 100, false, model)
        } catch (error: Throwable) {
            temporary.delete()
            mutableState.value = LocalModelDownloadState(
                model = model,
                isDownloading = false,
                installedModel = installedModel(),
                error = error.message,
            )
            throw error
        } finally {
            connection?.disconnect()
        }
    }

    fun deleteInstalledModel() {
        modelDirectory.listFiles()?.filter { it.extension == "litertlm" || it.name.endsWith(".litertlm.part") }?.forEach { it.delete() }
        mutableState.value = LocalModelDownloadState()
    }

    fun modelFile(model: LocalLlmModel): File = File(modelDirectory, model.fileName)

    private companion object {
        const val MIN_DOWNLOAD_HEADROOM_BYTES = 64L * 1024L * 1024L
    }
}
