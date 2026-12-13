package com.rdf112.sweep.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rdf112.sweep.R
import com.rdf112.sweep.domain.doctor.PhoneHealthReport
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors

/**
 * Midiastore v3.1 Home Screen (Sections 12.2, 14.1, 14.2):
 * - Top Maria card (native voice + text fallback, Qwen3 hidden, discreet report response link).
 * - 1-Screen Space Map (WhatsApp, Large Videos, Copies, Stuck in Trash) with real MB/GB metrics.
 * - 6-Card Grid without jargon or "..." truncation:
 *   1. Cópias idênticas
 *   2. Fotos quase iguais (with "Família protegida" seal)
 *   3. Vídeos grandes
 *   4. WhatsApp & Chats (with real GB/MB and "Grátis para sempre")
 *   5. Lixeira & Downloads
 *   6. Radar de Apps & Bateria
 * - Discreet toggle for "Modo Celular da Mãe" (+25% typography scale & 3 wide buttons).
 * - Fixed trust seal: "100% no seu celular • Sem nuvem • Nada apaga sem sua confirmação".
 */
@Composable
fun CleanerHomeScreen(
    state: HomeUiState,
    isProActive: Boolean,
    onAnalyze: () -> Unit,
    onMissionClick: (CleanMission) -> Unit,
    onOpenPro: () -> Unit,
    onOpenMemory: () -> Unit = {},
    onOpenPhoneDoctor: () -> Unit = {},
    phoneDoctorReport: PhoneHealthReport? = null,
    onMariaCommand: (String) -> Unit = {},
    onMariaVoice: () -> Unit = {},
    isMariaListening: Boolean = false,
    onManagePermissions: () -> Unit = {},
    onShareResultOrInvite: (Long) -> Unit = {},
    onShareAchievement: () -> Unit = {},
    onOpenLanguageSelector: () -> Unit = {},
    onOpenHeavyAppsRadar: () -> Unit = {},
    onToggleMomPhoneMode: () -> Unit = {},
    hasAnnualFreeTrial: Boolean = false,
    modifier: Modifier = Modifier,
    showProBadge: Boolean = false,
    isTabActive: Boolean = true,
) {
    val defaultCaption = when {
        state.isScanning -> stringResource(R.string.cleaner_home_scanning)
        state.recoverableBytes > 0L -> MariaI18n.homeDefaultGreeting(state.recoverableLabel)
        !state.statusMessage.isNullOrBlank() -> state.statusMessage
        else -> MariaI18n.homeDefaultGreeting(null)
    }
    var customCaption by remember { mutableStateOf<String?>(null) }
    var activeAudioRes by remember { mutableIntStateOf(R.raw.maria_clean) }
    var speechNonce by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(MidiastoreColors.OledBlack)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top Utility Row: Discreet Mom Phone Mode Toggle + Language Selector (min touch 48.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onToggleMomPhoneMode,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(
                        if (state.momPhoneModeEnabled) R.string.mom_phone_mode_exit_btn
                        else R.string.mom_phone_mode_toggle_btn,
                    ),
                    color = if (state.momPhoneModeEnabled) MidiastoreColors.GreenSegment else MidiastoreColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(
                onClick = onOpenLanguageSelector,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_language_button),
                    color = MidiastoreColors.AccentBlue,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        MariaHeroBanner(
            tabKey = "clean",
            captionText = customCaption ?: defaultCaption,
            rawAudioResId = activeAudioRes,
            isActive = isTabActive,
            speechNonce = speechNonce,
            bottomContent = {
                MariaCommandInput(
                    onSubmit = onMariaCommand,
                    onVoice = onMariaVoice,
                    isListening = isMariaListening,
                )
            },
        )

        if (state.needsMediaPermissionPrompt) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidiastoreColors.AccentBlueSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .border(1.dp, MidiastoreColors.AccentBlue, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onManagePermissions),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.limited_access_banner),
                        color = MidiastoreColors.AccentBlue,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "›",
                        color = MidiastoreColors.AccentBlue,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }

        if (state.momPhoneModeEnabled) {
            MomPhoneModeSection(
                state = state,
                onCleanWhatsAppAndVideos = {
                    customCaption = MariaI18n.socialChatTileTitle()
                    activeAudioRes = R.raw.maria_whatsapp
                    speechNonce++
                    onMissionClick(CleanMission.WHATSAPP)
                },
                onReviewRepeatedPhotos = {
                    customCaption = MariaI18n.similarPhotosTitle()
                    activeAudioRes = R.raw.maria_dup
                    speechNonce++
                    onMissionClick(CleanMission.SIMILAR_PHOTOS)
                },
                onOpenHealthAndBattery = {
                    customCaption = null
                    activeAudioRes = R.raw.maria_clean
                    speechNonce++
                    onOpenPhoneDoctor()
                },
                onExitMomMode = onToggleMomPhoneMode,
            )
        } else {
            SpaceMapOneScreenCard(
                state = state,
                onAnalyze = {
                    customCaption = null
                    activeAudioRes = R.raw.maria_clean
                    speechNonce++
                    onAnalyze()
                },
                onShareFreed = { bytes -> onShareResultOrInvite(bytes) },
            )

            if (state.shareAchievementAvailable) {
                TextButton(
                    onClick = onShareAchievement,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.share_achievement_button), color = MidiastoreColors.AccentBlue)
                }
            }

            SixCardExpressiveGrid(
                state = state,
                onMissionClick = { mission ->
                    when (mission) {
                        CleanMission.DUPLICATES -> {
                            customCaption = MariaI18n.duplicatesTitle()
                            activeAudioRes = R.raw.maria_dup
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.SIMILAR_PHOTOS -> {
                            customCaption = MariaI18n.similarPhotosTitle() + " • " + MariaI18n.bestShotProtectedSub()
                            activeAudioRes = R.raw.maria_dup
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.LARGE_VIDEOS -> {
                            customCaption = MariaI18n.largeVideosTitle()
                            activeAudioRes = R.raw.maria_videos
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.WHATSAPP -> {
                            customCaption = MariaI18n.socialChatTileTitle()
                            activeAudioRes = R.raw.maria_whatsapp
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.TRASH_DOWNLOADS -> {
                            customCaption = null
                            activeAudioRes = R.raw.maria_files
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.APPS_BATTERY_RADAR -> {
                            customCaption = null
                            activeAudioRes = R.raw.maria_pro
                            speechNonce++
                            onOpenHeavyAppsRadar()
                        }
                        CleanMission.OLD_SCREENSHOTS -> {
                            customCaption = MariaI18n.oldScreenshotsTitle()
                            activeAudioRes = R.raw.maria_screenshots
                            speechNonce++
                            onMissionClick(mission)
                        }
                        CleanMission.BLURRY_PHOTOS -> {
                            customCaption = MariaI18n.blurryPhotosTitle()
                            activeAudioRes = R.raw.maria_clean
                            speechNonce++
                            onMissionClick(mission)
                        }
                    }
                },
            )

            // Quick Swipe Review row for Screenshots (+30d) & Blurry Photos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { onMissionClick(CleanMission.OLD_SCREENSHOTS) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = MariaI18n.oldScreenshotsTitle(),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                OutlinedButton(
                    onClick = { onMissionClick(CleanMission.BLURRY_PHOTOS) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = MariaI18n.blurryPhotosTitle(),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Fixed On-Device Trust Seal (Section 12.2)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidiastoreColors.CardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp)),
        ) {
            Text(
                text = stringResource(R.string.trust_seal_on_device),
                color = MidiastoreColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MomPhoneModeSection(
    state: HomeUiState,
    onCleanWhatsAppAndVideos: () -> Unit,
    onReviewRepeatedPhotos: () -> Unit,
    onOpenHealthAndBattery: () -> Unit,
    onExitMomMode: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidiastoreColors.CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.mom_phone_mode_headline),
                color = MidiastoreColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = if (state.freeLabel.isNotBlank()) {
                    stringResource(R.string.cleaner_home_free_storage, state.freeLabel) + " • " + state.totalLabel
                } else {
                    stringResource(R.string.storage_used_headline, state.usedLabel)
                },
                color = MidiastoreColors.AccentBlue,
                style = MaterialTheme.typography.titleMedium,
            )

            Button(
                onClick = onCleanWhatsAppAndVideos,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MidiastoreColors.GreenSegment,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp),
            ) {
                Text(
                    text = stringResource(R.string.mom_phone_mode_btn_whatsapp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }

            Button(
                onClick = onReviewRepeatedPhotos,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp),
            ) {
                Text(
                    text = stringResource(R.string.mom_phone_mode_btn_photos),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }

            OutlinedButton(
                onClick = onOpenHealthAndBattery,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp),
            ) {
                Text(
                    text = stringResource(R.string.mom_phone_mode_btn_battery),
                    color = MidiastoreColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }

            TextButton(
                onClick = onExitMomMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.mom_phone_mode_exit_btn),
                    color = MidiastoreColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun SpaceMapOneScreenCard(
    state: HomeUiState,
    onAnalyze: () -> Unit,
    onShareFreed: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hasRecoverable = state.recoverableBytes > 0L
    val metricNotScanned = stringResource(R.string.metric_not_scanned)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidiastoreColors.CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.space_map_title),
                        color = MidiastoreColors.AccentBlue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hasRecoverable) {
                            state.recoverableLabel
                        } else {
                            stringResource(R.string.storage_used_headline, state.usedLabel)
                        },
                        color = MidiastoreColors.TextPrimary,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = if (state.freeLabel.isNotBlank()) {
                            stringResource(R.string.cleaner_home_free_storage, state.freeLabel) +
                                " • " + state.totalLabel
                        } else {
                            stringResource(R.string.cleaner_home_used_of_total, state.usedLabel, state.totalLabel)
                        },
                        color = MidiastoreColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Spacer(Modifier.width(12.dp))

                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(
                            color = MidiastoreColors.AccentBlue,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(46.dp),
                        )
                    } else {
                        val sweepAngle = if (state.usedPercent > 0) {
                            state.usedFraction.coerceIn(0f, 1f) * 360f
                        } else 0f
                        val trackColor = MidiastoreColors.CardSurfaceAlt
                        val progressColor = when {
                            state.usedPercent >= 90 -> colors.error
                            state.usedPercent >= 85 -> MidiastoreColors.AmberSegment
                            else -> MidiastoreColors.AccentBlue
                        }
                        Canvas(modifier = Modifier.size(52.dp)) {
                            val strokePx = 6.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokePx),
                            )
                            drawArc(
                                color = progressColor,
                                startAngle = -90f,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                            )
                        }
                        Text(
                            text = if (state.usedPercent > 0) "${state.usedPercent}%" else "—",
                            color = MidiastoreColors.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            SegmentedBar(fractions = state.categoryFractions)

            // 1-Screen Space Map Pills: WhatsApp | Vídeos grandes | Cópias | Preso na Lixeira
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpaceMapMetricChip(
                        label = stringResource(R.string.home_card_whatsapp_chats_title),
                        value = state.whatsappMapLabel.ifBlank { metricNotScanned },
                        accent = MidiastoreColors.GreenSegment,
                        modifier = Modifier.weight(1f),
                    )
                    SpaceMapMetricChip(
                        label = stringResource(R.string.home_card_large_videos_title),
                        value = state.largeVideosMapLabel.ifBlank { metricNotScanned },
                        accent = MidiastoreColors.PurpleSegment,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpaceMapMetricChip(
                        label = stringResource(R.string.home_card_exact_copies_title),
                        value = state.copiesMapLabel.ifBlank { metricNotScanned },
                        accent = MidiastoreColors.AccentBlue,
                        modifier = Modifier.weight(1f),
                    )
                    SpaceMapMetricChip(
                        label = stringResource(R.string.space_map_stuck_in_trash),
                        value = state.trashedMapLabel.ifBlank { metricNotScanned },
                        accent = MidiastoreColors.AmberSegment,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.lifetimeFreedBytes > 0L && state.lifetimeFreedLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidiastoreColors.GreenSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onShareFreed(state.lifetimeFreedBytes) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.lifetime_freed_home_badge, state.lifetimeFreedLabel),
                            color = MidiastoreColors.GreenSegment,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.share_home_pill_action),
                            color = MidiastoreColors.GreenSegment,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            Button(
                onClick = onAnalyze,
                enabled = !state.isScanning,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = MidiastoreColors.CardSurfaceAlt,
                    disabledContentColor = MidiastoreColors.TextMuted,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = when {
                        state.isScanning -> stringResource(R.string.cleaner_home_scanning)
                        !state.primaryActionLabel.isNullOrBlank() -> state.primaryActionLabel
                        else -> stringResource(R.string.cleaner_home_analyze)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SpaceMapMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidiastoreColors.CardSurfaceAlt,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = MidiastoreColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
            )
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SixCardExpressiveGrid(
    state: HomeUiState,
    onMissionClick: (CleanMission) -> Unit,
) {
    val byMission = state.collections.associateBy { it.mission }
    val metricNotScanned = stringResource(R.string.metric_not_scanned)

    fun metricFor(mission: CleanMission, fallback: String): String {
        val raw = byMission[mission]?.sizeLabel?.trim().orEmpty()
        if (raw.isBlank() || raw.equals("Midiastore", ignoreCase = true) ||
            raw.equals("SHA-256", ignoreCase = true) || raw.equals("dHash", ignoreCase = true)
        ) {
            return fallback
        }
        return raw
    }

    val sixCards = listOf(
        CleanCollectionUiModel(
            mission = CleanMission.DUPLICATES,
            title = stringResource(R.string.home_card_exact_copies_title),
            subtitle = stringResource(R.string.home_card_exact_copies_sub),
            sizeLabel = metricFor(CleanMission.DUPLICATES, metricNotScanned),
            itemCount = byMission[CleanMission.DUPLICATES]?.itemCount ?: 0,
        ),
        CleanCollectionUiModel(
            mission = CleanMission.SIMILAR_PHOTOS,
            title = stringResource(R.string.home_card_similar_photos_title),
            subtitle = stringResource(R.string.badge_family_protected),
            sizeLabel = metricFor(CleanMission.SIMILAR_PHOTOS, metricNotScanned),
            itemCount = byMission[CleanMission.SIMILAR_PHOTOS]?.itemCount ?: 0,
            badgeText = stringResource(R.string.badge_family_protected),
            isProtectedBadge = true,
        ),
        CleanCollectionUiModel(
            mission = CleanMission.LARGE_VIDEOS,
            title = stringResource(R.string.home_card_large_videos_title),
            subtitle = stringResource(R.string.home_card_large_videos_sub),
            sizeLabel = metricFor(CleanMission.LARGE_VIDEOS, metricNotScanned),
            itemCount = byMission[CleanMission.LARGE_VIDEOS]?.itemCount ?: 0,
        ),
        CleanCollectionUiModel(
            mission = CleanMission.WHATSAPP,
            title = stringResource(R.string.home_card_whatsapp_chats_title),
            subtitle = stringResource(R.string.badge_free_forever),
            sizeLabel = metricFor(CleanMission.WHATSAPP, metricNotScanned),
            itemCount = byMission[CleanMission.WHATSAPP]?.itemCount ?: 0,
            badgeText = stringResource(R.string.badge_free_forever),
            isProtectedBadge = true,
        ),
        CleanCollectionUiModel(
            mission = CleanMission.TRASH_DOWNLOADS,
            title = stringResource(R.string.home_card_trash_downloads_title),
            subtitle = stringResource(R.string.home_card_trash_downloads_sub),
            sizeLabel = if (state.trashedCount > 0) {
                state.trashedMapLabel.ifBlank { metricNotScanned }
            } else {
                state.downloadsMapLabel.ifBlank { metricNotScanned }
            },
            itemCount = state.trashedCount,
        ),
        CleanCollectionUiModel(
            mission = CleanMission.APPS_BATTERY_RADAR,
            title = stringResource(R.string.home_card_apps_battery_title),
            subtitle = stringResource(R.string.home_card_apps_battery_sub),
            sizeLabel = stringResource(R.string.phone_doctor_action_battery),
            itemCount = 0,
        ),
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        sixCards.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowItems.forEach { card ->
                    ExpressiveMissionCard(
                        item = card,
                        onClick = { onMissionClick(card.mission) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExpressiveMissionCard(
    item: CleanCollectionUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (item.mission) {
        CleanMission.DUPLICATES -> MidiastoreColors.AmberSegment
        CleanMission.SIMILAR_PHOTOS -> MidiastoreColors.AccentBlue
        CleanMission.LARGE_VIDEOS -> MidiastoreColors.PurpleSegment
        CleanMission.WHATSAPP -> MidiastoreColors.GreenSegment
        CleanMission.TRASH_DOWNLOADS -> MidiastoreColors.AmberSegment
        CleanMission.APPS_BATTERY_RADAR -> MidiastoreColors.AccentBlue
        CleanMission.OLD_SCREENSHOTS, CleanMission.BLURRY_PHOTOS -> MidiastoreColors.AccentBlue
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidiastoreColors.CardSurface,
        modifier = modifier
            .heightIn(min = 116.dp)
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.title,
                color = MidiastoreColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.sizeLabel,
                color = accent,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            if (!item.badgeText.isNullOrBlank() && item.isProtectedBadge) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MidiastoreColors.GreenSoft,
                ) {
                    Text(
                        text = item.badgeText,
                        color = MidiastoreColors.GreenSegment,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            } else {
                Text(
                    text = if (item.itemCount > 0) {
                        stringResource(R.string.cleaner_home_items_count, item.itemCount)
                    } else {
                        item.subtitle
                    },
                    color = MidiastoreColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun SegmentedBar(fractions: List<Float>) {
    val palette = listOf(
        MidiastoreColors.AccentBlue,
        MidiastoreColors.PurpleSegment,
        MidiastoreColors.GreenSegment,
        MidiastoreColors.AmberSegment,
    )
    val safeFractions = fractions.filter { it.isFinite() && it > 0f }
    if (safeFractions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MidiastoreColors.CardSurfaceAlt),
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MidiastoreColors.CardSurfaceAlt),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        safeFractions.take(4).forEachIndexed { idx, frac ->
            val clamped = frac.coerceIn(0.03f, 1f)
            Box(
                modifier = Modifier
                    .weight(clamped)
                    .height(8.dp)
                    .background(palette[idx % palette.size]),
            )
        }
        val remaining = (1f - safeFractions.take(4).sum()).coerceAtLeast(0.05f)
        Spacer(Modifier.weight(remaining))
    }
}
