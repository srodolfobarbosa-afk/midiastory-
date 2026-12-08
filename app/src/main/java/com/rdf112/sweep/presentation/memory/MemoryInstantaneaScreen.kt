package com.rdf112.sweep.presentation.memory

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.window.Dialog
import com.rdf112.sweep.R
import com.rdf112.sweep.data.memory.IndexedDocument
import com.rdf112.sweep.data.memory.MemoryCategory
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MemoryInstantaneaScreen(
    viewModel: MemorySearchViewModel,
    isProActive: Boolean,
    onBack: () -> Unit,
    onOpenPro: () -> Unit = {},
    onShareAchievement: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    LaunchedEffect(isProActive) { viewModel.open(isProActive) }
    LaunchedEffect(state.freeProtectionLimitReached) {
        if (state.freeProtectionLimitReached) {
            Toast.makeText(context, R.string.memory_free_limit, Toast.LENGTH_LONG).show()
            viewModel.dismissProtectionLimitMessage()
        }
    }
    BackHandler(enabled = state.selectedDocument != null) { viewModel.select(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MidiastoreColors.OledBlack)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.memory_back), color = MidiastoreColors.AccentBlue)
            }
            Text(
                text = stringResource(R.string.memory_title),
                color = MidiastoreColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (state.isIndexing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
        if (state.isIndexing) {
            Text(
                stringResource(R.string.memory_indexing),
                color = MidiastoreColors.TextSubtle,
                fontSize = 11.sp,
            )
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.memory_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MidiastoreColors.TextPrimary,
                unfocusedTextColor = MidiastoreColors.TextPrimary,
                focusedBorderColor = MidiastoreColors.AccentBlue,
                unfocusedBorderColor = MidiastoreColors.CardStroke,
                cursorColor = MidiastoreColors.AccentBlue,
            ),
            shape = RoundedCornerShape(12.dp),
        )

        if (state.showProTrigger && !isProActive) {
            Surface(
                color = MidiastoreColors.CardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        stringResource(R.string.maria_pro_context_title),
                        color = MidiastoreColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Text(
                        stringResource(R.string.maria_pro_context_body),
                        color = MidiastoreColors.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenPro, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(stringResource(R.string.maria_pro_context_cta))
                        }
                        TextButton(onClick = viewModel::dismissProTrigger) {
                            Text(stringResource(R.string.maria_pro_continue_free))
                        }
                    }
                }
            }
        }

        if (!isProActive) {
            Text(
                stringResource(R.string.memory_free_limit),
                color = MidiastoreColors.TextSubtle,
                fontSize = 11.sp,
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item {
                MemoryCategoryChip(
                    label = stringResource(R.string.memory_category_all),
                    count = state.categoryCounts.values.sum(),
                    selected = state.selectedCategory == null,
                    onClick = { viewModel.setCategory(null) },
                )
            }
            items(MemoryCategory.entries) { category ->
                MemoryCategoryChip(
                    label = categoryLabel(category),
                    count = state.categoryCounts[category] ?: 0,
                    selected = state.selectedCategory == category,
                    onClick = { viewModel.setCategory(category) },
                )
            }
        }

        if (state.protectionCompleted || state.protectedCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.maria_command_protected_count, state.protectedCount),
                    color = MidiastoreColors.TextSubtle,
                    fontSize = 11.sp,
                )
                TextButton(onClick = onShareAchievement, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(stringResource(R.string.share_achievement_button))
                }
            }
        }

        if (state.results.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.memory_empty),
                    color = MidiastoreColors.TextMuted,
                    fontSize = 14.sp,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                state.results.forEach { document ->
                    MemoryDocumentRow(document, onClick = { viewModel.select(document) })
                }
            }
        }
    }

    state.selectedDocument?.let { document ->
        MemoryDocumentDialog(
            document = document,
            onDismiss = { viewModel.select(null) },
            onToggleProtection = { viewModel.toggleProtection(document) },
        )
    }
}

@Composable
private fun MemoryCategoryChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text("$label · $count", maxLines = 1) },
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            selectedContainerColor = MidiastoreColors.AccentBlue,
            selectedLabelColor = Color.White,
            labelColor = MidiastoreColors.TextPrimary,
        ),
    )
}

@Composable
private fun MemoryDocumentRow(document: IndexedDocument, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = MidiastoreColors.CardSurface,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    document.displayName.ifBlank { categoryLabel(document.category) },
                    color = MidiastoreColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (document.isProtectedForCleanup) {
                    Text(stringResource(R.string.memory_protected), color = MidiastoreColors.AccentBlue, fontSize = 10.sp)
                }
            }
            Text(
                text = document.extractedText.ifBlank { stringResource(R.string.memory_no_text) },
                color = MidiastoreColors.TextMuted,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MemoryDocumentDialog(
    document: IndexedDocument,
    onDismiss: () -> Unit,
    onToggleProtection: () -> Unit,
) {
    val context = LocalContext.current
    var thumbnail by remember(document.mediaUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(document.mediaUri) {
        thumbnail = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(android.net.Uri.parse(document.mediaUri), Size(720, 720), null)
                } else null
            }.getOrNull()
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MidiastoreColors.CardSurface,
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = document.displayName.ifBlank { categoryLabel(document.category) },
                    color = MidiastoreColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail!!.asImageBitmap(),
                        contentDescription = stringResource(R.string.memory_preview_description),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                }
                Text(
                    text = document.extractedText.ifBlank { stringResource(R.string.memory_no_text) },
                    color = MidiastoreColors.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (document.extractedText.isNotBlank()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText(document.displayName, document.extractedText))
                                Toast.makeText(context, R.string.memory_text_copied, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = document.extractedText.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MidiastoreColors.AccentBlue),
                    ) {
                        Text(stringResource(R.string.memory_copy_text), maxLines = 1)
                    }
                    if (document.isAutoProtected) {
                        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.memory_protected), maxLines = 1)
                        }
                    } else {
                        OutlinedButton(onClick = onToggleProtection, modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(if (document.isProtected) R.string.memory_unprotect else R.string.memory_protect),
                                maxLines = 1,
                            )
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.memory_back), color = MidiastoreColors.AccentBlue)
                }
            }
        }
    }
}

@Composable
private fun categoryLabel(category: MemoryCategory): String = stringResource(
    when (category) {
        MemoryCategory.PIX_RECEIPT -> R.string.memory_category_pix_receipt
        MemoryCategory.BILL_BOLETO -> R.string.memory_category_bill_boleto
        MemoryCategory.PASSWORD_WIFI -> R.string.memory_category_password_wifi
        MemoryCategory.DOC_HEALTH -> R.string.memory_category_doc_health
        MemoryCategory.OTHER -> R.string.memory_category_other
    },
)
