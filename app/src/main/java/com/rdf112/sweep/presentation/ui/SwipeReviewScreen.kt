package com.rdf112.sweep.presentation.ui

import android.graphics.Bitmap
import android.net.Uri
import android.text.format.Formatter
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rdf112.sweep.R
import com.rdf112.sweep.domain.model.MediaRecord
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class SwipeReviewCandidate(
    val record: MediaRecord,
    val isFamilyProtected: Boolean = false,
    val groupHint: String? = null,
)

private enum class ReviewDisplayMode { SWIPE, LIST }
private enum class SwipeDecision { KEEP, TRASH_30D }
private data class SwipeHistoryEntry(val index: Int, val uri: String, val previousDecision: SwipeDecision?)

/**
 * Swipe & List Review Screen (Section 15.1 & Section 11 Rule 3):
 * - Opens with 0 items pre-selected for deletion.
 * - Mode toggle: Swipe vs List for Blurry Photos, Nearly Identical Photos, and Old Screenshots (+30d).
 * - Swipe left = queue for Safe Trash (30 days); Swipe right = Keep; 1-tap Undo (`Desfazer`).
 * - Extra confirmation dialog when queuing an item tagged with `Família protegida`.
 * - Contextual red/trash action bar appears ONLY when `selectedCount > 0`.
 */
@Composable
fun SwipeReviewScreen(
    title: String,
    subtitle: String,
    candidates: List<SwipeReviewCandidate>,
    onBack: () -> Unit,
    onPreviewRecord: (MediaRecord) -> Unit,
    onConfirmMoveToTrash: (List<MediaRecord>) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var mode by remember { mutableStateOf(ReviewDisplayMode.SWIPE) }
    var currentIndex by remember { mutableIntStateOf(0) }
    val decisions = remember { mutableStateMapOf<String, SwipeDecision>() }
    val history = remember { mutableStateListOf<SwipeHistoryEntry>() }
    var pendingFamilyConfirmCandidate by remember { mutableStateOf<SwipeReviewCandidate?>(null) }

    val selectedRecords = remember(candidates, decisions.toMap()) {
        candidates.filter { decisions[it.record.uri] == SwipeDecision.TRASH_30D }.map { it.record }
    }
    val selectedBytes = selectedRecords.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    val selectedSizeLabel = Formatter.formatFileSize(context, selectedBytes)

    fun applySwipeDecision(candidate: SwipeReviewCandidate, index: Int, decision: SwipeDecision) {
        val uri = candidate.record.uri
        history.add(SwipeHistoryEntry(index = index, uri = uri, previousDecision = decisions[uri]))
        decisions[uri] = decision
        if (mode == ReviewDisplayMode.SWIPE && index == currentIndex) {
            currentIndex = (index + 1).coerceAtMost(candidates.size)
        }
    }

    fun requestTrashDecision(candidate: SwipeReviewCandidate, index: Int) {
        if (candidate.isFamilyProtected && decisions[candidate.record.uri] != SwipeDecision.TRASH_30D) {
            pendingFamilyConfirmCandidate = candidate
        } else {
            applySwipeDecision(candidate, index, SwipeDecision.TRASH_30D)
        }
    }

    fun undoLastSwipe() {
        val last = history.removeLastOrNull() ?: return
        if (last.previousDecision == null) {
            decisions.remove(last.uri)
        } else {
            decisions[last.uri] = last.previousDecision
        }
        currentIndex = last.index.coerceIn(0, (candidates.size - 1).coerceAtLeast(0))
    }

    pendingFamilyConfirmCandidate?.let { protectedItem ->
        AlertDialog(
            onDismissRequest = { pendingFamilyConfirmCandidate = null },
            title = {
                Text(
                    text = stringResource(R.string.family_protected_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.family_protected_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idx = candidates.indexOfFirst { it.record.uri == protectedItem.record.uri }
                            .coerceAtLeast(0)
                        applySwipeDecision(protectedItem, idx, SwipeDecision.TRASH_30D)
                        pendingFamilyConfirmCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onError,
                    ),
                ) {
                    Text(stringResource(R.string.swipe_send_to_trash_30d))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val idx = candidates.indexOfFirst { it.record.uri == protectedItem.record.uri }
                            .coerceAtLeast(0)
                        applySwipeDecision(protectedItem, idx, SwipeDecision.KEEP)
                        pendingFamilyConfirmCandidate = null
                    },
                ) {
                    Text(stringResource(R.string.swipe_keep_photo))
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidiastoreColors.OledBlack)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Back + Undo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.memory_back),
                    color = MidiastoreColors.AccentBlue,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    color = MidiastoreColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = subtitle,
                    color = MidiastoreColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                )
            }
            TextButton(
                onClick = ::undoLastSwipe,
                enabled = history.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.swipe_undo_action),
                    color = if (history.isNotEmpty()) MidiastoreColors.AccentBlue else MidiastoreColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Mode Toggle: Deslizar | Lista
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidiastoreColors.CardSurfaceAlt,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModeSegmentButton(
                    label = stringResource(R.string.swipe_mode_tab_swipe),
                    active = mode == ReviewDisplayMode.SWIPE,
                    onClick = { mode = ReviewDisplayMode.SWIPE },
                    modifier = Modifier.weight(1f),
                )
                ModeSegmentButton(
                    label = stringResource(R.string.swipe_mode_tab_list, candidates.size),
                    active = mode == ReviewDisplayMode.LIST,
                    onClick = { mode = ReviewDisplayMode.LIST },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (mode == ReviewDisplayMode.SWIPE) {
            SwipeCardDeckArea(
                candidates = candidates,
                currentIndex = currentIndex,
                onSwipeTrash = { candidate -> requestTrashDecision(candidate, currentIndex) },
                onSwipeKeep = { candidate -> applySwipeDecision(candidate, currentIndex, SwipeDecision.KEEP) },
                onPreview = onPreviewRecord,
                onRestartDeck = { currentIndex = 0 },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(candidates, key = { it.record.uri }) { candidate ->
                    val markedForTrash = decisions[candidate.record.uri] == SwipeDecision.TRASH_30D
                    SwipeListCandidateRow(
                        candidate = candidate,
                        markedForTrash = markedForTrash,
                        onToggle = {
                            val idx = candidates.indexOf(candidate).coerceAtLeast(0)
                            if (markedForTrash) {
                                applySwipeDecision(candidate, idx, SwipeDecision.KEEP)
                            } else {
                                requestTrashDecision(candidate, idx)
                            }
                        },
                        onPreview = { onPreviewRecord(candidate.record) },
                    )
                }
            }
        }

        // Contextual Action Bar — strictly hidden when 0 items are selected (Section 11 Rule 3)
        if (selectedRecords.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidiastoreColors.CardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.error, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.contextual_selected_count_size,
                                selectedRecords.size,
                                selectedSizeLabel,
                            ),
                            color = MidiastoreColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                        )
                        Text(
                            text = stringResource(R.string.safe_trash_30d_reassurance),
                            color = MidiastoreColors.TextMuted,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                        )
                    }
                    Button(
                        onClick = { onConfirmMoveToTrash(selectedRecords) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onError,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.swipe_confirm_trash_cta),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) colors.primary else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                color = if (active) colors.onPrimary else MidiastoreColors.TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SwipeCardDeckArea(
    candidates: List<SwipeReviewCandidate>,
    currentIndex: Int,
    onSwipeTrash: (SwipeReviewCandidate) -> Unit,
    onSwipeKeep: (SwipeReviewCandidate) -> Unit,
    onPreview: (MediaRecord) -> Unit,
    onRestartDeck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val swipeThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }
    val current = candidates.getOrNull(currentIndex)

    if (current == null) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidiastoreColors.CardSurface,
            modifier = modifier
                .fillMaxWidth()
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.swipe_deck_finished_title),
                    color = MidiastoreColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.swipe_deck_finished_body),
                    color = MidiastoreColors.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onRestartDeck,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.swipe_review_again_cta))
                }
            }
        }
        return
    }

    var dragOffsetX by remember(current.record.uri) { mutableFloatStateOf(0f) }
    val sizeFormatted = Formatter.formatFileSize(context, current.record.sizeBytes)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidiastoreColors.CardSurface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp))
                .pointerInput(current.record.uri) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                layoutDirection == LayoutDirection.Rtl && dragOffsetX >= swipeThresholdPx -> onSwipeTrash(current)
                                layoutDirection == LayoutDirection.Ltr && dragOffsetX <= -swipeThresholdPx -> onSwipeTrash(current)
                                layoutDirection == LayoutDirection.Rtl && dragOffsetX <= -swipeThresholdPx -> onSwipeKeep(current)
                                layoutDirection == LayoutDirection.Ltr && dragOffsetX >= swipeThresholdPx -> onSwipeKeep(current)
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-420f, 420f)
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${currentIndex + 1} / ${candidates.size}",
                        color = MidiastoreColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (current.isFamilyProtected) {
                        FamilyProtectedPill()
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MidiastoreColors.CardSurfaceAlt)
                        .clickable { onPreview(current.record) },
                    contentAlignment = Alignment.Center,
                ) {
                    MediaRecordThumbnail(
                        uriString = current.record.uri,
                        targetPx = 480,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = current.record.displayName?.ifBlank { null }
                            ?: stringResource(R.string.unnamed_file),
                        color = MidiastoreColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                    )
                    Text(
                        text = listOfNotNull(sizeFormatted, current.groupHint).joinToString(" • "),
                        color = MidiastoreColors.AccentBlue,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { onSwipeTrash(current) },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = stringResource(R.string.swipe_left_trash_btn),
                    color = colors.error,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
            Button(
                onClick = { onSwipeKeep(current) },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MidiastoreColors.GreenSegment,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = stringResource(R.string.swipe_right_keep_btn),
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SwipeListCandidateRow(
    candidate: SwipeReviewCandidate,
    markedForTrash: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    val context = LocalContext.current
    val sizeFormatted = Formatter.formatFileSize(context, candidate.record.sizeBytes)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (markedForTrash) MidiastoreColors.AccentBlueSoft else MidiastoreColors.CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (markedForTrash) MidiastoreColors.AccentBlue else MidiastoreColors.CardStroke,
                shape = RoundedCornerShape(20.dp),
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MidiastoreColors.CardSurfaceAlt)
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center,
            ) {
                MediaRecordThumbnail(
                    uriString = candidate.record.uri,
                    targetPx = 160,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = candidate.record.displayName?.ifBlank { null }
                        ?: stringResource(R.string.unnamed_file),
                    color = MidiastoreColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = sizeFormatted,
                        color = MidiastoreColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (candidate.isFamilyProtected) {
                        FamilyProtectedPill()
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (markedForTrash) MidiastoreColors.AccentBlue else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (markedForTrash) MidiastoreColors.AccentBlue else MidiastoreColors.TextMuted,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (markedForTrash) {
                    Text("✓", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun FamilyProtectedPill(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MidiastoreColors.GreenSoft,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.badge_family_protected),
            color = MidiastoreColors.GreenSegment,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun MediaRecordThumbnail(
    uriString: String,
    targetPx: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(uriString, targetPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uriString, targetPx) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(uriString),
                    Size(targetPx, targetPx),
                    null,
                )
            }.getOrNull()
        }
    }

    val bmp = bitmap
    if (bmp != null && !bmp.isRecycled) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Text(
            text = "▣",
            color = MidiastoreColors.TextMuted,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
