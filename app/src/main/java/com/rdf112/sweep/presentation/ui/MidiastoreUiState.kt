package com.rdf112.sweep.presentation.ui

enum class MidiastoreTab { Clean, Files, Pro }

enum class CleanMission {
    DUPLICATES,
    SIMILAR_PHOTOS,
    LARGE_VIDEOS,
    WHATSAPP,
    TRASH_DOWNLOADS,
    APPS_BATTERY_RADAR,
    OLD_SCREENSHOTS,
    BLURRY_PHOTOS,
}

enum class FilesFilter { ALL, DUPLICATES, LARGE, SCREENSHOTS, WHATSAPP }

data class CleanCollectionUiModel(
    val mission: CleanMission,
    val title: String,
    val subtitle: String,
    val sizeLabel: String,
    val itemCount: Int,
    val badgeText: String? = null,
    val isProtectedBadge: Boolean = false,
)

data class HomeUiState(
    val usedLabel: String = "—",
    val totalLabel: String = "—",
    val freeLabel: String = "",
    val usedPercent: Int = 0,
    val usedFraction: Float = 0f,
    val recoverableBytes: Long = 0L,
    val recoverableLabel: String = "",
    val whatsappMapLabel: String = "",
    val largeVideosMapLabel: String = "",
    val copiesMapLabel: String = "",
    val trashedMapLabel: String = "",
    val trashedCount: Int = 0,
    val downloadsMapLabel: String = "",
    val categoryFractions: List<Float> = emptyList(),
    val collections: List<CleanCollectionUiModel> = emptyList(),
    val isScanning: Boolean = false,
    val needsMediaPermissionPrompt: Boolean = false,
    val momPhoneModeEnabled: Boolean = false,
    /** Live feedback of the cleanup flow (progress, result, freed bytes) rendered under the primary button. */
    val statusMessage: String? = null,
    val shareAchievementAvailable: Boolean = false,
    /** Overrides the primary button label, e.g. "Review 12 files · 1.2 GB" once candidates are ready. */
    val primaryActionLabel: String? = null,
    /** Cumulative bytes confirmed freed on this device across sessions. */
    val lifetimeFreedBytes: Long = 0L,
    val lifetimeFreedLabel: String = "",
)

data class MediaItemUiModel(
    val id: Long,
    val displayName: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val categoryLabel: String,
    val mimeType: String = "",
    /** Protected documents cannot be selected for bulk trash or permanent deletion. */
    val isProtected: Boolean = false,
)

data class FilesUiState(
    val activeFilter: FilesFilter = FilesFilter.ALL,
    val items: List<MediaItemUiModel> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val isPartialCoverage: Boolean = false,
) {
    val selectedCount: Int get() = selectedIds.size
    val selectedBytes: Long
        get() = items.asSequence()
            .filter { it.id in selectedIds }
            .sumOf { it.sizeBytes }
}

data class ProPlanUiModel(
    val productId: String,
    val title: String,
    val priceLabel: String,
    val description: String,
    val isFeatured: Boolean = false,
)

data class ProUiState(
    val isProActive: Boolean = false,
    val plans: List<ProPlanUiModel> = emptyList(),
    val isPurchasing: Boolean = false,
)

data class MidiastoreUiState(
    val selectedTab: MidiastoreTab = MidiastoreTab.Clean,
    val home: HomeUiState = HomeUiState(),
    val files: FilesUiState = FilesUiState(),
    val pro: ProUiState = ProUiState(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class MidiastoreCallbacks(
    val onTabSelected: (MidiastoreTab) -> Unit,
    val onAnalyzeStorage: () -> Unit,
    val onMissionClick: (CleanMission) -> Unit,
    val onFilterSelected: (FilesFilter) -> Unit,
    val onToggleFileSelection: (Long) -> Unit,
    val onClearSelection: () -> Unit,
    val onDeleteSelected: () -> Unit,
    val onPurchaseRequested: (String) -> Unit,
    val onRestorePurchases: () -> Unit,
    val onDismissError: () -> Unit = {},
)
