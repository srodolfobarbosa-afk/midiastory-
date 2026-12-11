package com.rdf112.sweep.presentation.ui

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.rdf112.sweep.R
import com.rdf112.sweep.domain.analysis.AppCacheRadarPlanner
import com.rdf112.sweep.domain.analysis.AppStorageFootprint
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import java.text.DateFormat
import java.util.Date
import java.util.Locale

data class UnusedAppUiItem(
    val packageName: String,
    val displayName: String,
    val lastUsedMillis: Long,
)

@Composable
fun HeavyAppsRadarScreen(
    heavyApps: List<AppStorageFootprint>,
    unusedApps: List<UnusedAppUiItem>,
    locale: Locale,
    onBack: () -> Unit,
    onSelectHeavyApp: (AppStorageFootprint) -> Unit,
    onUninstallUnusedApp: (UnusedAppUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (heavyApps.isNotEmpty()) 0 else 1) }
    val totalSafeCache = remember(heavyApps) { AppCacheRadarPlanner.totalSafeCacheBytes(heavyApps) }
    val totalSafeCacheFmt = remember(totalSafeCache) { Formatter.formatFileSize(context, totalSafeCache) }
    val dateFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidiastoreColors.OledBlack)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.memory_back),
                    color = MidiastoreColors.AccentBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
            Text(
                text = stringResource(R.string.app_cache_radar_title),
                color = MidiastoreColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (heavyApps.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidiastoreColors.AccentBlueSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_cache_radar_summary, totalSafeCacheFmt, heavyApps.size),
                    color = MidiastoreColors.AccentBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }

        // Clean 2-tab pill switcher: Heavy Apps (Cache) vs Unused Apps (90+ days)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MidiastoreColors.CardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(14.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RadarSegmentTab(
                    label = "${stringResource(R.string.app_cache_radar_title).substringBefore("·").take(18)} (${heavyApps.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                RadarSegmentTab(
                    label = stringResource(R.string.app_cache_radar_unused_btn, unusedApps.size),
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (selectedTab == 0) {
            if (heavyApps.isEmpty()) {
                EmptyRadarPlaceholder(message = stringResource(R.string.pro_unused_apps_empty))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(heavyApps, key = { it.packageName }) { app ->
                        HeavyAppRowCard(
                            app = app,
                            onClick = { onSelectHeavyApp(app) },
                        )
                    }
                }
            }
        } else {
            if (unusedApps.isEmpty()) {
                EmptyRadarPlaceholder(message = stringResource(R.string.pro_unused_apps_empty))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(unusedApps, key = { it.packageName }) { app ->
                        val usageText = if (app.lastUsedMillis > 0L) {
                            stringResource(R.string.pro_unused_apps_last_used, dateFormat.format(Date(app.lastUsedMillis)))
                        } else {
                            stringResource(R.string.pro_unused_apps_never_used)
                        }
                        UnusedAppRowCard(
                            app = app,
                            usageSubtitle = usageText,
                            onUninstall = { onUninstallUnusedApp(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MidiastoreColors.AccentBlue else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else MidiastoreColors.TextMuted,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeavyAppRowCard(
    app: AppStorageFootprint,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val totalFmt = remember(app.totalBytes) { Formatter.formatFileSize(context, app.totalBytes) }
    val cacheFmt = remember(app.cacheBytes) { Formatter.formatFileSize(context, app.cacheBytes) }
    val dataFmt = remember(app.userDataBytes) { Formatter.formatFileSize(context, app.userDataBytes) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidiastoreColors.CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconBadge(packageName = app.packageName, displayName = app.displayName)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = app.displayName,
                    color = MidiastoreColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.app_cache_radar_row_meta, cacheFmt, dataFmt),
                    color = MidiastoreColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = totalFmt,
                    color = MidiastoreColors.AccentBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "›",
                    color = MidiastoreColors.TextMuted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun UnusedAppRowCard(
    app: UnusedAppUiItem,
    usageSubtitle: String,
    onUninstall: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidiastoreColors.CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onUninstall),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconBadge(packageName = app.packageName, displayName = app.displayName)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = app.displayName,
                    color = MidiastoreColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = usageSubtitle,
                    color = MidiastoreColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFE4E6),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onUninstall),
            ) {
                Text(
                    text = stringResource(R.string.remove_review_item),
                    color = Color(0xFFBA1A1A),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun AppIconBadge(
    packageName: String,
    displayName: String,
) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = displayName,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(11.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MidiastoreColors.AccentBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                color = MidiastoreColors.AccentBlue,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun EmptyRadarPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            color = MidiastoreColors.TextMuted,
            fontSize = 14.sp,
        )
    }
}
