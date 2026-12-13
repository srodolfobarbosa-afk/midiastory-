package com.rdf112.sweep.data.memory

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** OCRs an explicitly shared image on-device and marks its local search record protected. */
class SharedImageOcrProcessor(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val store = DocumentIndexStore(appContext)
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun indexAndProtect(uri: Uri): String {
        require(uri.scheme == "content" || uri.scheme == "file") { "Unsupported image source" }
        val image = InputImage.fromFilePath(appContext, uri)
        val extracted = suspendCancellableCoroutine { continuation ->
            val task = recognizer.process(image)
            task.addOnSuccessListener { result ->
                if (continuation.isActive) continuation.resume(result.text.take(MAX_CHARS))
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
        val metadata = queryMetadata(uri)
        val category = AndroidDocumentOcrIndexer.classify("${metadata.first}\n$extracted")
        store.upsert(
            IndexedDocument(
                mediaUri = DocumentIndexStore.SHARED_SOURCE_URI_PREFIX + uri,
                displayName = metadata.first,
                extractedText = extracted,
                category = category,
                isProtected = true,
                indexedAt = System.currentTimeMillis(),
                sizeBytes = metadata.second,
                dateModifiedSeconds = 0L,
                mimeType = appContext.contentResolver.getType(uri),
            ),
        )
        return extracted
    }

    private fun queryMetadata(uri: Uri): Pair<String, Long> {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else "shared-image"
                    val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex).coerceAtLeast(0L) else 0L
                    return@runCatching name to size
                }
            }
            "shared-image" to 0L
        }.getOrDefault("shared-image" to 0L)
    }

    override fun close() {
        recognizer.close()
        store.close()
    }

    private companion object { const val MAX_CHARS = 32_000 }
}
