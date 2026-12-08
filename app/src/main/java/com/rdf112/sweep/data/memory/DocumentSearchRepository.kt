package com.rdf112.sweep.data.memory

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Thin local-only repository for instant FTS queries and plan-aware protection controls. */
class DocumentSearchRepository(
    context: Context,
    val store: DocumentIndexStore = DocumentIndexStore(context.applicationContext),
) {
    suspend fun search(
        query: String,
        category: MemoryCategory? = null,
        isPro: Boolean = false,
    ): List<IndexedDocument> = withContext(Dispatchers.IO) {
        store.search(query, category, limit = if (isPro) 500 else FREE_SEARCH_LIMIT)
    }

    suspend fun categoryCounts(): Map<MemoryCategory, Int> = withContext(Dispatchers.IO) {
        store.categoryCounts()
    }

    suspend fun get(mediaUri: String): IndexedDocument? = withContext(Dispatchers.IO) {
        store.getByUri(mediaUri)
    }

    suspend fun setProtected(mediaUri: String, protected: Boolean, isPro: Boolean): ProtectionUpdate =
        withContext(Dispatchers.IO) { store.setProtected(mediaUri, protected, isPro) }

    suspend fun protectedCount(): Int = withContext(Dispatchers.IO) {
        store.protectedCount()
    }

    suspend fun unprotectedCount(): Int = withContext(Dispatchers.IO) {
        store.unprotectedCount()
    }

    companion object {
        const val FREE_SEARCH_LIMIT = 100
        const val FREE_PROTECTED_LIMIT = DocumentIndexStore.FREE_PROTECTED_LIMIT
    }
}
