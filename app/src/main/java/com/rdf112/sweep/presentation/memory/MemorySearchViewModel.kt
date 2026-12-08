package com.rdf112.sweep.presentation.memory

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.rdf112.sweep.data.memory.DocumentSearchRepository
import com.rdf112.sweep.data.memory.IndexedDocument
import com.rdf112.sweep.data.memory.MemoryCategory
import com.rdf112.sweep.data.memory.MemoryIndexWorker
import com.rdf112.sweep.data.memory.ProtectionUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class MemorySearchUiState(
    val query: String = "",
    val selectedCategory: MemoryCategory? = null,
    val results: List<IndexedDocument> = emptyList(),
    val categoryCounts: Map<MemoryCategory, Int> = emptyMap(),
    val selectedDocument: IndexedDocument? = null,
    val protectedCount: Int = 0,
    val isIndexing: Boolean = false,
    val freeProtectionLimitReached: Boolean = false,
)

class MemorySearchViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DocumentSearchRepository(application)
    private val workManager = WorkManager.getInstance(application)
    private val mutableState = MutableStateFlow(MemorySearchUiState())
    val state: StateFlow<MemorySearchUiState> = mutableState.asStateFlow()
    private var isPro = false
    private val queryRevision = AtomicLong()
    private var lastIndexedProgress = 0
    private var workObserver: Observer<List<WorkInfo>>? = null

    fun open(isProActive: Boolean) {
        isPro = isProActive
        observeIndexWork()
        refresh()
        MemoryIndexWorker.enqueue(getApplication(), isProActive)
    }

    fun setQuery(query: String) {
        mutableState.update { it.copy(query = query) }
        refreshResults()
    }

    fun setCategory(category: MemoryCategory?) {
        mutableState.update { it.copy(selectedCategory = category) }
        refreshResults()
    }

    fun select(document: IndexedDocument?) {
        mutableState.update { it.copy(selectedDocument = document) }
    }

    fun toggleProtection(document: IndexedDocument) {
        if (document.category.isSensitive) return
        viewModelScope.launch {
            val result = repository.setProtected(document.mediaUri, !document.isProtected, isPro)
            mutableState.update { it.copy(freeProtectionLimitReached = result == ProtectionUpdate.FreeLimitReached) }
            refresh()
        }
    }

    fun dismissProtectionLimitMessage() {
        mutableState.update { it.copy(freeProtectionLimitReached = false) }
    }

    fun refresh() {
        val revision = queryRevision.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            val counts = repository.categoryCounts()
            val protectedCount = repository.protectedCount()
            val results = repository.search(
                query = mutableState.value.query,
                category = mutableState.value.selectedCategory,
                isPro = isPro,
            )
            val selectedUri = mutableState.value.selectedDocument?.mediaUri
            val selected = selectedUri?.let(repository::get)
            mutableState.update {
                if (revision == queryRevision.get()) {
                    it.copy(
                        categoryCounts = counts,
                        protectedCount = protectedCount,
                        results = results,
                        selectedDocument = selected,
                    )
                } else {
                    it.copy(categoryCounts = counts, protectedCount = protectedCount)
                }
            }
        }
    }

    private fun refreshResults() {
        val revision = queryRevision.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = mutableState.value
            val results = repository.search(snapshot.query, snapshot.selectedCategory, isPro)
            mutableState.update { if (revision == queryRevision.get()) it.copy(results = results) else it }
        }
    }

    private fun observeIndexWork() {
        if (workObserver != null) return
        val observer = Observer<List<WorkInfo>> { infos ->
            val workInfos = infos.orEmpty()
            val indexing = workInfos.any { !it.state.isFinished }
            val indexedProgress = workInfos.maxOfOrNull { it.progress.getInt(MemoryIndexWorker.KEY_INDEXED, 0) } ?: 0
            val wasIndexing = mutableState.value.isIndexing
            mutableState.update { it.copy(isIndexing = indexing) }
            if ((wasIndexing && !indexing) || indexedProgress > lastIndexedProgress) refresh()
            lastIndexedProgress = indexedProgress
        }
        workObserver = observer
        workManager.getWorkInfosForUniqueWorkLiveData(MemoryIndexWorker.UNIQUE_WORK_NAME).observeForever(observer)
    }

    override fun onCleared() {
        workObserver?.let {
            workManager.getWorkInfosForUniqueWorkLiveData(MemoryIndexWorker.UNIQUE_WORK_NAME).removeObserver(it)
        }
        workObserver = null
        super.onCleared()
    }
}
