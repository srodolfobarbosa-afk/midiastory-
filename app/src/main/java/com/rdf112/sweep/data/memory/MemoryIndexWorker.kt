package com.rdf112.sweep.data.memory

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Incremental on-device OCR. Repeated runs skip unchanged MediaStore rows by size and mtime. */
class MemoryIndexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val isPro = inputData.getBoolean(KEY_IS_PRO, false)
        val limit = if (isPro) null else FREE_RECENT_IMAGE_LIMIT
        val store = DocumentIndexStore(applicationContext)
        val indexer = AndroidDocumentOcrIndexer(applicationContext, store)
        var indexed = 0
        val visibleUris = LinkedHashSet<String>()
        try {
            for (candidate in AndroidDocumentOcrIndexer.queryRecentImages(applicationContext.contentResolver, limit)) {
                if (isStopped) throw kotlinx.coroutines.CancellationException("Memory indexing stopped")
                visibleUris += candidate.uri
                val old = store.getMetadata(candidate.uri)
                if (old?.sizeBytes == candidate.sizeBytes && old.dateModifiedSeconds == candidate.dateModifiedSeconds) continue
                try {
                    indexer.index(candidate)
                    indexed++
                    if (indexed % 5 == 0) setProgress(progressData(indexed, isPro))
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: SecurityException) {
                    // Partial/selected-only media access can change while WorkManager is running.
                    continue
                } catch (_: Exception) {
                    // One unreadable image must not prevent indexing other accessible items.
                    continue
                }
            }
            if (!isPro && visibleUris.isNotEmpty()) store.retainOnlyUris(visibleUris)
            Result.success(progressData(indexed, isPro))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            Result.success(progressData(indexed, isPro))
        } catch (_: Exception) {
            Result.retry()
        } finally {
            try {
                indexer.close()
            } finally {
                store.close()
            }
        }
    }

    private fun progressData(indexed: Int, isPro: Boolean) = Data.Builder()
        .putInt(KEY_INDEXED, indexed)
        .putBoolean(KEY_IS_PRO, isPro)
        .build()

    companion object {
        private const val KEY_IS_PRO = "memory_is_pro"
        const val KEY_INDEXED = "memory_indexed_count"
        const val FREE_RECENT_IMAGE_LIMIT = 100
        const val UNIQUE_WORK_NAME = "offline_document_memory_index"

        /** Called after the user opens Memory; NetworkType.NOT_REQUIRED documents the offline job. */
        fun enqueue(context: Context, isPro: Boolean) {
            val request = OneTimeWorkRequestBuilder<MemoryIndexWorker>()
                .setInputData(Data.Builder().putBoolean(KEY_IS_PRO, isPro).build())
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
