package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchQualityPreset
import com.example.data.model.BatchUrlItem
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.ui.MainViewModel
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun BatchDownloadDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onNavigateToQueue: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val batchItems by viewModel.batchItems.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isBatchAnalyzing.collectAsStateWithLifecycle()
    val qualityPreset by viewModel.batchQualityPreset.collectAsStateWithLifecycle()
    val duplicatesCount by viewModel.batchDuplicatesCount.collectAsStateWithLifecycle()
    val detectedClipboardUrls by viewModel.detectedClipboardUrls.collectAsStateWithLifecycle()

    var inputUrlsText by remember { mutableStateOf("") }
    var showPresetSelector by remember { mutableStateOf(false) }

    // File picker launcher for .txt URL list
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importBatchUrlsFromUri(uri)
        }
    }

    val readyCount = batchItems.count { it.status == BatchItemStatus.READY && it.isSelected }
    val totalCount = batchItems.size
    val allSelected = batchItems.isNotEmpty() && batchItems.all { it.isSelected }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .testTag("batch_download_dialog"),
            color = ElegantDarkBg,
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElegantDeepPlum,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Batch Video Downloader",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = "Paste multiple links or import a text list",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("close_batch_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = ElegantTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Input Section (Card with Multiline text field & import buttons)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = inputUrlsText,
                            onValueChange = { inputUrlsText = it },
                            placeholder = {
                                Text(
                                    text = "Paste multiple video URLs here (one per line, comma or space separated)...",
                                    color = ElegantTextMuted,
                                    fontSize = 12.sp
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(95.dp)
                                .testTag("batch_urls_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ElegantDarkBg,
                                unfocusedContainerColor = ElegantDarkBg,
                                focusedBorderColor = ElegantLavender,
                                unfocusedBorderColor = ElegantDarkBorder,
                                focusedTextColor = ElegantTextPrimary,
                                unfocusedTextColor = ElegantTextPrimary
                            ),
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    if (inputUrlsText.isNotBlank()) {
                                        viewModel.addBatchUrlsFromText(inputUrlsText)
                                        inputUrlsText = ""
                                    }
                                }
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Smart Import from Clipboard Button
                                Button(
                                    onClick = {
                                        viewModel.importFromClipboard(autoAnalyze = true)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElegantLavender,
                                        contentColor = Color(0xFF0B0D14)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("batch_import_clipboard_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (detectedClipboardUrls.isNotEmpty()) {
                                            "Clipboard (${detectedClipboardUrls.size})"
                                        } else {
                                            "Clipboard"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                // Import .txt file
                                OutlinedButton(
                                    onClick = { filePickerLauncher.launch("text/*") },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ElegantDarkBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElegantTextPrimary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("batch_import_file_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FileUpload,
                                        contentDescription = null,
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Import .txt",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            // Parse / Add Button (clean full-width row so it never clips)
                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    if (inputUrlsText.isNotBlank()) {
                                        viewModel.pasteAndAutoParseBatch(inputUrlsText, autoEnqueue = false)
                                        inputUrlsText = ""
                                    }
                                },
                                enabled = inputUrlsText.isNotBlank() || batchItems.any { it.status == BatchItemStatus.IDLE },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantDeepPlum,
                                    contentColor = ElegantLavender,
                                    disabledContainerColor = ElegantDarkBg,
                                    disabledContentColor = ElegantTextMuted
                                ),
                                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .testTag("batch_add_links_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Parse Links & Preview",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Duplicate Protection Banner if duplicates were found
                if (duplicatesCount > 0 || batchItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElegantDarkSurface,
                        border = BorderStroke(1.dp, if (duplicatesCount > 0) ElegantLavender.copy(alpha = 0.4f) else ElegantDarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (duplicatesCount > 0) {
                                    "${batchItems.size} Unique Links • $duplicatesCount Duplicates Removed"
                                } else {
                                    "${batchItems.size} Links in Batch Queue"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (duplicatesCount > 0) ElegantLavender else ElegantTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (duplicatesCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ElegantDeepPlum
                                ) {
                                    Text(
                                        text = "Duplicate Protected",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ElegantLavender,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Preset Selection Bar (horizontally scrollable to avoid overflow)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Preset:",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ElegantTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BatchQualityPreset.values().forEach { preset ->
                            val isSelected = qualityPreset == preset
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) ElegantDeepPlum else ElegantDarkSurface,
                                border = BorderStroke(1.dp, if (isSelected) ElegantLavender else ElegantDarkBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setBatchQualityPreset(preset) }
                                    .testTag("preset_${preset.name}")
                            ) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isSelected) ElegantLavender else ElegantTextMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Items List Header
                if (batchItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = allSelected,
                                onCheckedChange = { viewModel.setAllBatchItemsSelection(it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = ElegantLavender,
                                    checkmarkColor = ElegantDeepPlum,
                                    uncheckedColor = ElegantTextMuted
                                ),
                                modifier = Modifier.size(28.dp).testTag("batch_select_all_checkbox")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Queue Items (${readyCount}/${totalCount} Ready)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary,
                                fontSize = 12.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (batchItems.any { it.status == BatchItemStatus.IDLE || it.status == BatchItemStatus.ERROR }) {
                                TextButton(
                                    onClick = { viewModel.analyzeBatchUrls() },
                                    enabled = !isAnalyzing,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    if (isAnalyzing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = ElegantLavender,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Analyzing...", fontSize = 11.sp, color = ElegantLavender)
                                    } else {
                                        Icon(Icons.Filled.Search, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Analyze All", fontSize = 11.sp, color = ElegantLavender, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            TextButton(
                                onClick = { viewModel.clearBatchItems() },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Clear", fontSize = 11.sp, color = ElegantError)
                            }
                        }
                    }
                }

                // URL Items List
                Box(modifier = Modifier.weight(1f)) {
                    if (batchItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = null,
                                tint = ElegantTextMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No links added yet",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Paste video URLs above or import a list to start simultaneous downloading.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                fontSize = 11.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(batchItems, key = { it.id }) { item ->
                                BatchItemRow(
                                    item = item,
                                    onToggleSelection = { viewModel.toggleBatchItemSelection(item.id) },
                                    onRemove = { viewModel.removeBatchItem(item.id) },
                                    onOptionSelected = { option -> viewModel.setBatchItemOption(item.id, option) },
                                    onRetry = { viewModel.analyzeBatchUrls() }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElegantTextSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel", fontSize = 13.sp)
                    }

                    val pendingTextCount = remember(inputUrlsText) {
                        if (inputUrlsText.isBlank()) 0 else com.example.util.ClipboardHelper.extractAllUniversalUrls(inputUrlsText).size
                    }

                    Button(
                        onClick = {
                            if (inputUrlsText.isNotBlank()) {
                                viewModel.addBatchUrlsFromText(inputUrlsText)
                                inputUrlsText = ""
                            }
                            viewModel.downloadAllBatch { count ->
                                onDismiss()
                                onNavigateToQueue()
                            }
                        },
                        enabled = batchItems.isNotEmpty() || inputUrlsText.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantLavender,
                            contentColor = ElegantDeepPlum,
                            disabledContainerColor = ElegantDarkBorder.copy(alpha = 0.5f),
                            disabledContentColor = ElegantTextMuted
                        ),
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp)
                            .testTag("batch_download_confirm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (batchItems.isNotEmpty()) {
                                "DOWNLOAD ALL (${batchItems.size})"
                            } else if (pendingTextCount > 0) {
                                "QUEUE ALL ($pendingTextCount)"
                            } else {
                                "DOWNLOAD ALL"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchItemRow(
    item: BatchUrlItem,
    onToggleSelection: () -> Unit,
    onRemove: () -> Unit,
    onOptionSelected: (MediaQualityOption) -> Unit,
    onRetry: () -> Unit
) {
    var showFormatMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (item.status) {
                BatchItemStatus.ERROR -> ElegantError.copy(alpha = 0.08f)
                BatchItemStatus.ENQUEUED -> ElegantSuccess.copy(alpha = 0.08f)
                else -> ElegantDarkSurface
            }
        ),
        border = BorderStroke(
            1.dp,
            when (item.status) {
                BatchItemStatus.READY -> ElegantLavender.copy(alpha = 0.4f)
                BatchItemStatus.ERROR -> ElegantError.copy(alpha = 0.4f)
                BatchItemStatus.ENQUEUED -> ElegantSuccess.copy(alpha = 0.4f)
                else -> ElegantDarkBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox
            Checkbox(
                checked = item.isSelected,
                onCheckedChange = { onToggleSelection() },
                colors = CheckboxDefaults.colors(
                    checkedColor = ElegantLavender,
                    checkmarkColor = ElegantDeepPlum,
                    uncheckedColor = ElegantTextMuted
                ),
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Thumbnail / Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElegantDarkBg),
                contentAlignment = Alignment.Center
            ) {
                if (!item.metadata?.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.metadata?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.selectedOption?.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = if (item.status == BatchItemStatus.READY) ElegantLavender else ElegantTextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Title & Status
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.metadata?.title ?: item.originalUrl,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    color = ElegantTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                when (item.status) {
                    BatchItemStatus.IDLE -> {
                        Text(
                            text = "Pending analysis",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextMuted,
                            fontSize = 10.sp
                        )
                    }
                    BatchItemStatus.ANALYZING -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                color = ElegantLavender,
                                strokeWidth = 1.5.dp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Analyzing URL...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantLavender,
                                fontSize = 10.sp
                            )
                        }
                    }
                    BatchItemStatus.READY -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ElegantDeepPlum,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showFormatMenu = true }
                                ) {
                                    Text(
                                        text = "${item.selectedOption?.quality ?: "Default"} (${item.selectedOption?.format?.uppercase() ?: "MP4"}) ▾",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        color = ElegantLavender,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showFormatMenu,
                                    onDismissRequest = { showFormatMenu = false },
                                    modifier = Modifier.background(ElegantDarkSurface)
                                ) {
                                    item.metadata?.availableFormats?.forEach { opt ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "${opt.quality} (${opt.format.uppercase()})${if (opt.fileSize != null) " • ${opt.fileSize}" else ""}",
                                                    color = ElegantTextPrimary,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            onClick = {
                                                onOptionSelected(opt)
                                                showFormatMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (!item.metadata?.duration.isNullOrBlank()) {
                                Text(
                                    text = "• ${item.metadata?.duration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    BatchItemStatus.ERROR -> {
                        Text(
                            text = item.errorMessage ?: "Analysis failed",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantError,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BatchItemStatus.ENQUEUED -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = ElegantSuccess,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Added to download queue",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantSuccess,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Action: Retry or Remove
            if (item.status == BatchItemStatus.ERROR) {
                IconButton(
                    onClick = onRetry,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Retry",
                        tint = ElegantLavender,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Remove",
                    tint = ElegantTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
