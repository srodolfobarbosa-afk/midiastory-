package com.rdf112.sweep.data.media

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import androidx.core.graphics.scale
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.rdf112.sweep.domain.model.MediaRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Runs only after a first-stage similar/blur candidate was selected. Unknown detection is protected. */
object LazyFaceShield {
    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
        .build()

    suspend fun hasProtectedFace(context: Context, record: MediaRecord): Boolean = withContext(Dispatchers.IO) {
        val modified = record.dateModifiedEpochSeconds ?: -1L
        val dao = FaceDetectionCacheDatabase.get(context).faceDao()
        val mediaId = record.uri
        dao.get(mediaId, modified)?.let { return@withContext it }
        dao.discardStale(mediaId, modified)
        val uri = android.net.Uri.parse(record.uri)
        val decoded = runCatching { context.contentResolver.loadThumbnail(uri, Size(320, 320), null) }.getOrNull()
            ?: return@withContext true
        val thumb = if (decoded.width > 320 || decoded.height > 320) {
            decoded.scale(320, 320, true).also { decoded.recycle() }
        } else decoded
        val detected = try {
            val detector = FaceDetection.getClient(options)
            try {
                suspendCancellableCoroutine { continuation ->
                    detector.process(InputImage.fromBitmap(thumb, 0))
                        .addOnSuccessListener { faces -> if (continuation.isActive) continuation.resume(faces.isNotEmpty()) }
                        .addOnFailureListener { if (continuation.isActive) continuation.resume(true) }
                }
            } finally { detector.close() }
        } catch (_: Exception) { true } finally { thumb.recycle() }
        dao.put(FaceCacheRow(mediaId, modified, detected))
        detected
    }
}
