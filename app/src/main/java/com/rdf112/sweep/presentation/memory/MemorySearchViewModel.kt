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
import com.rdf112.sweep.domain.assistant.MemoryCommandCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
    val showProTrigger: Boolean = false,
    val protectionCompleted: Boolean = false,
)

class MemorySearchViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DocumentSearchRepository(application)
    private val workManager = WorkManager.getInstance(application)
    private val mutableState = MutableStateFlow(MemorySearchUiState())
    val state: StateFlow<MemorySearchUiState> = mutableState.asStateFlow()
    private var isPro = false
    private val queryRevision = AtomicLong()
    private var lastIndexedProgress = 0
    private var proTriggerDismissed = false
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

    fun openCommand(query: String, category: MemoryCommandCategory?) {
        val mapped = category?.let {
            when (it) {
                MemoryCommandCategory.PIX_RECEIPT -> MemoryCategory.PIX_RECEIPT
                MemoryCommandCategory.BILL_BOLETO -> MemoryCategory.BILL_BOLETO
                MemoryCommandCategory.PASSWORD_WIFI -> MemoryCategory.PASSWORD_WIFI
                MemoryCommandCategory.DOC_HEALTH -> MemoryCategory.DOC_HEALTH
            }
        }
        mutableState.update { it.copy(query = query, selectedCategory = mapped) }
        refreshResults()
    }

    fun protectCommandResults(query: String, category: MemoryCommandCategory?, onComplete: (Int) -> Unit) {
        val mapped = category?.let {
            when (it) {
                MemoryCommandCategory.PIX_RECEIPT -> MemoryCategory.PIX_RECEIPT
                MemoryCommandCategory.BILL_BOLETO -> MemoryCategory.BILL_BOLETO
                MemoryCommandCategory.PASSWORD_WIFI -> MemoryCategory.PASSWORD_WIFI
                MemoryCommandCategory.DOC_HEALTH -> MemoryCategory.DOC_HEALTH
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            var matches = repository.search(query, mapped, isPro)
            if (matches.isEmpty()) {
                withTimeoutOrNull(180_000L) {
                    workManager.getWorkInfosForUniqueWorkFlow(MemoryIndexWorker.UNIQUE_WORK_NAME).first { infos ->
                        infos.isNotEmpty() && infos.all { it.state.isFinished }
                    }
                }
                matches = repository.search(query, mapped, isPro)
            }
            var protected = 0
            val alreadyProtected = matches.count { it.isProtectedForCleanup }
            val existing = repository.protectedCount()
            val maxToProtect = if (isPro) Int.MAX_VALUE else (10 - existing).coerceAtLeast(0)
            for (document in matches) {
                if (document.isProtected) continue
                if (document.isAutoProtected) continue
                if (document.category.isSensitive) continue
                if (protected >= maxToProtect) break
                when (repository.setProtected(document.mediaUri, true, isPro)) {
                    ProtectionUpdate.FreeLimitReached -> break
                    ProtectionUpdate.Missing -> Unit
                    else -> protected++
                }
            }
            val count = protected + alreadyProtected
            mutableState.update {
                it.copy(
                    query = query,
                    selectedCategory = mapped,
                    freeProtectionLimitReached = !isPro && existing + protected >= 10,
                    showProTrigger = it.showProTrigger || (!isPro && existing + protected >= 10 && !proTriggerDismissed),
                    protectionCompleted = it.protectionCompleted || count > 0,
                )
            }
            refresh()
            onComplete(count)
        }
    }

    fun dismissProTrigger() {
        proTriggerDismissed = true
        mutableState.update { it.copy(showProTrigger = false) }
    }

    fun select(document: IndexedDocument?) {
        mutableState.update { it.copy(selectedDocument = document) }
    }

    fun toggleProtection(document: IndexedDocument) {
        if (document.category.isSensitive) return
        viewModelScope.launch {
            val result = repository.setProtected(document.mediaUri, !document.isProtected, isPro)
            mutableState.update {
                it.copy(
                    freeProtectionLimitReached = result == ProtectionUpdate.FreeLimitReached,
                    protectionCompleted = it.protectionCompleted || (!document.isProtected && result == ProtectionUpdate.Updated),
                )
            }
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
            val selected = if (selectedUri == null) null else repository.get(selectedUri)
            mutableState.update {
                if (revision == queryRevision.get()) {
                    val total = counts.values.sum()
                    val showTrigger = !isPro && !proTriggerDismissed &&
                        (total >= 100 || protectedCount >= 10 || (it.query.isNotBlank() && results.isNotEmpty()))
                    it.copy(
                        categoryCounts = counts,
                        protectedCount = protectedCount,
                        results = results,
                        selectedDocument = selected,
                        showProTrigger = it.showProTrigger || showTrigger,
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
            mutableState.update {
                if (revision == queryRevision.get()) {
                    val firstSuccessfulSearch = !isPro && snapshot.query.isNotBlank() && results.isNotEmpty()
                    it.copy(results = results, showProTrigger = it.showProTrigger || (firstSuccessfulSearch && !proTriggerDismissed))
                } else it
            }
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
