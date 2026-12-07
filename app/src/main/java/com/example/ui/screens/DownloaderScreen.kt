package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.service.MediaPlaybackService
import com.example.ui.MainViewModel
import com.example.ui.components.BatchDownloadDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DownloadItemCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FileInfoDialog
import com.example.ui.components.HistoryItemCard
import com.example.ui.components.RenameFileDialog
import com.example.ui.components.ScheduleBatchQueueDialog
import com.example.ui.components.ScheduleDownloadDialog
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
import com.example.util.FileUtils
import com.example.util.NetworkConnectionType
import java.io.File

/**
 * Unified Downloader Screen:
 * Houses the complete Video/Audio download management experience:
 * - Active Downloads Queue (Real-time speed, pause/resume, concurrency, batch add)
 * - Completed Downloads (Instant playback in Player, sharing, file details, delete)
 */
@Composable
fun DownloaderScreen(
    viewModel: MainViewModel,
    onNavigateToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // State from ViewModel
    val queueDownloads by viewModel.queueDownloads.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val liveProgress by viewModel.liveProgress.collectAsStateWithLifecycle()
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val maxConcurrentDownloads by viewModel.maxConcurrentDownloads.collectAsStateWithLifecycle()
    val isBatchDialogOpen by viewModel.isBatchDialogOpen.collectAsStateWithLifecycle()

    // Tab state: 0 = Active Queue, 1 = Completed Files
    var selectedTab by remember { mutableIntStateOf(0) }

    // Queue Filter & Dialog States
    var selectedQueueFilter by remember { mutableStateOf<DownloadStatus?>(null) }
    var itemToSchedule by remember { mutableStateOf<DownloadEntity?>(null) }
    var showBatchScheduleDialog by remember { mutableStateOf(false) }

    // Completed Filter & Dialog States
    var selectedCompletedCategory by remember { mutableStateOf<MediaType?>(null) }
    var itemToRename by remember { mutableStateOf<DownloadEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<DownloadEntity?>(null) }
    var itemForInfo by remember { mutableStateOf<DownloadEntity?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val activeDownloadingCount = queueDownloads.count { (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.DOWNLOADING }
    val pausedCount = queueDownloads.count { (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.PAUSED }
    val failedCount = queueDownloads.count { (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.FAILED }
    val totalSpeedBytesPerSec = liveProgress.values
        .filter { it.status == DownloadStatus.DOWNLOADING }
        .sumOf { it.speedBytesPerSec }

    // Filtered Queue
    val filteredQueue = remember(selectedQueueFilter, queueDownloads, liveProgress) {
        if (selectedQueueFilter == null) {
            queueDownloads
        } else {
            queueDownloads.filter { entity ->
                val currentStatus = liveProgress[entity.id]?.status ?: entity.status
                currentStatus == selectedQueueFilter
            }
        }
    }

    // Filtered Completed
    val filteredCompleted = remember(selectedCompletedCategory, completedDownloads) {
        if (selectedCompletedCategory == null) {
            completedDownloads
        } else {
            completedDownloads.filter { it.mediaType == selectedCompletedCategory }
        }
    }

    // Batch Dialog
    if (isBatchDialogOpen) {
        BatchDownloadDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.closeBatchDialog() },
            onNavigateToQueue = { viewModel.closeBatchDialog() }
        )
    }

    // Schedule Dialogs
    if (showBatchScheduleDialog) {
        ScheduleBatchQueueDialog(
            queueCount = queueDownloads.size,
            onDismiss = { showBatchScheduleDialog = false },
            onConfirmSchedule = { scheduledTime, resumeOnWifi ->
                viewModel.scheduleAllQueueDownloads(scheduledTime, resumeOnWifi)
                showBatchScheduleDialog = false
            },
            onCancelSchedule = {
                viewModel.cancelAllQueueSchedule()
                showBatchScheduleDialog = false
            }
        )
    }

    if (itemToSchedule != null) {
        ScheduleDownloadDialog(
            entity = itemToSchedule!!,
            onDismiss = { itemToSchedule = null },
            onConfirmSchedule = { downloadId, scheduledTime, resumeOnWifi ->
                viewModel.scheduleDownload(downloadId, scheduledTime, resumeOnWifi)
                itemToSchedule = null
            },
            onCancelSchedule = { downloadId ->
                viewModel.cancelSchedule(downloadId)
                itemToSchedule = null
            }
        )
    }

    // Clear completed history dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear All History", color = ElegantTextPrimary) },
            text = {
                Text(
                    "Are you sure you want to clear all download history records? (Downloaded files will remain safely in storage)",
                    color = ElegantTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCompletedHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError, contentColor = Color.White)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    if (itemToDelete != null) {
        DeleteConfirmDialog(
            title = itemToDelete!!.title,
            onDismiss = { itemToDelete = null },
            onConfirm = { deletePhysicalFile ->
                viewModel.deleteDownload(itemToDelete!!, deletePhysicalFile)
                itemToDelete = null
            }
        )
    }

    if (itemToRename != null) {
        RenameFileDialog(
            currentName = itemToRename!!.title,
            onDismiss = { itemToRename = null },
            onConfirm = { newTitle ->
                viewModel.renameDownload(itemToRename!!.id, newTitle)
                itemToRename = null
            }
        )
    }

    if (itemForInfo != null) {
        FileInfoDialog(
            entity = itemForInfo!!,
            onDismiss = { itemForInfo = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("downloader_screen")
    ) {
        // Top Tab Switcher: Active Queue vs Completed Files
        Surface(
            color = ElegantDarkSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ElegantDarkSurface,
                contentColor = ElegantLavender,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ElegantLavender,
                        height = 3.dp
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Filled.Download else Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Queue (${queueDownloads.size})",
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    },
                    modifier = Modifier.testTag("downloader_tab_queue")
                )

                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 1) Icons.Filled.Folder else Icons.Outlined.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Downloaded (${completedDownloads.size})",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    },
                    modifier = Modifier.testTag("downloader_tab_completed")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // ==========================================
            // TAB 0: ACTIVE QUEUE
            // ==========================================
            if (selectedTab == 0) {
                val isOffline = !networkState.hasInternet || networkState.type == NetworkConnectionType.NONE
                val isCellularWithWifiOnly = !isOffline && networkState.type == NetworkConnectionType.CELLULAR && wifiOnly

                // Minimal Network Alert (only when disconnected or restricted)
                AnimatedVisibility(
                    visible = isOffline || isCellularWithWifiOnly,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOffline) Color(0xFF241514) else ElegantDarkCard
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isOffline) ElegantError.copy(alpha = 0.5f) else ElegantDeepPlum
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOffline) Icons.Default.SignalCellularAlt else Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (isOffline) ElegantError else ElegantLavender,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOffline) {
                                    "অফলাইন: ইন্টারনেট সংযোগ পাওয়া যায়নি।"
                                } else {
                                    "ওয়াই-ফাই অনলি: মোবাইল ডেটায় ডাউনলোড স্থগিত রয়েছে।"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (queueDownloads.isEmpty()) {
                    // Clean, distraction-free empty state
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyStateView(
                            icon = Icons.Outlined.Download,
                            title = "ডাউনলোড তালিকা খালি",
                            description = "হোম পেজ থেকে যে কোনো ভিডিও লিংক পেস্ট করে দ্রুত ডাউনলোড শুরু করুন।",
                            actionButtonText = "হোম পেজে যান",
                            onActionClick = onNavigateToHome,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(
                            onClick = { viewModel.openBatchDialog() },
                            colors = ButtonDefaults.textButtonColors(contentColor = ElegantLavender)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlaylistAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "একাধিক লিংক একসাথে ডাউনলোড (Batch Add)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    // Slim, uncluttered status header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "চলমান ডাউনলোড (${queueDownloads.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = ElegantTextPrimary
                            )
                            if (totalSpeedBytesPerSec > 0L) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "• ⚡ ${FileUtils.formatSpeed(totalSpeedBytesPerSec)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ElegantSuccess
                                )
                            }
                        }

                        // Compact Quick Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (failedCount > 0) {
                                Button(
                                    onClick = { viewModel.retryAllFailedDownloads() },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("পুনরায় ($failedCount)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (activeDownloadingCount > 0) {
                                Button(
                                    onClick = { viewModel.pauseAllDownloads() },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkSurface),
                                    border = BorderStroke(1.dp, ElegantDarkBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(12.dp), tint = ElegantTextPrimary)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("সব থামান", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElegantTextPrimary)
                                }
                            } else if (pausedCount > 0) {
                                Button(
                                    onClick = { viewModel.resumeAllDownloads() },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDeepPlum),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(12.dp), tint = ElegantLavender)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("চালু করুন", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElegantLavender)
                                }
                            }

                            // Small Batch Add action
                            IconButton(
                                onClick = { viewModel.openBatchDialog() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlaylistAdd,
                                    contentDescription = "Batch Add",
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Direct, clean list of queue downloads without occluding FABs
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = filteredQueue,
                            key = { it.id }
                        ) { item ->
                            DownloadItemCard(
                                entity = item,
                                liveProgress = liveProgress[item.id],
                                onPause = { viewModel.pauseDownload(it) },
                                onResume = { viewModel.resumeDownload(it) },
                                onCancel = { viewModel.cancelDownload(it) },
                                onRetry = { viewModel.retryDownload(it) },
                                onSchedule = { itemToSchedule = it }
                            )
                        }
                    }
                }
            }

        // ==========================================
        // TAB 1: COMPLETED DOWNLOADS
        // ==========================================
        if (selectedTab == 1) {
            // Filter Bar
            if (completedDownloads.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedCompletedCategory == null,
                            onClick = { selectedCompletedCategory = null },
                            label = { Text("All (${completedDownloads.size})", fontSize = 12.sp) },
                            shape = RoundedCornerShape(18.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantDeepPlum,
                                selectedLabelColor = ElegantLavender,
                                containerColor = ElegantDarkSurface,
                                labelColor = ElegantTextSecondary
                            )
                        )
                        FilterChip(
                            selected = selectedCompletedCategory == MediaType.VIDEO,
                            onClick = { selectedCompletedCategory = MediaType.VIDEO },
                            leadingIcon = {
                                Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text("Videos", fontSize = 12.sp) },
                            shape = RoundedCornerShape(18.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantDeepPlum,
                                selectedLabelColor = ElegantLavender,
                                containerColor = ElegantDarkSurface,
                                labelColor = ElegantTextSecondary
                            )
                        )
                        FilterChip(
                            selected = selectedCompletedCategory == MediaType.AUDIO,
                            onClick = { selectedCompletedCategory = MediaType.AUDIO },
                            leadingIcon = {
                                Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text("Audio", fontSize = 12.sp) },
                            shape = RoundedCornerShape(18.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantDeepPlum,
                                selectedLabelColor = ElegantLavender,
                                containerColor = ElegantDarkSurface,
                                labelColor = ElegantTextSecondary
                            )
                        )
                    }

                    IconButton(
                        onClick = { showClearHistoryDialog = true },
                        modifier = Modifier.testTag("clear_completed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear History",
                            tint = ElegantTextMuted
                        )
                    }
                }
            }

            if (completedDownloads.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Folder,
                    title = "No downloaded files yet",
                    description = "Downloaded videos and audio will appear here for offline playback and sharing.",
                    actionButtonText = "Download a Video / Audio",
                    onActionClick = onNavigateToHome,
                    modifier = Modifier.weight(1f)
                )
            } else if (filteredCompleted.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Folder,
                    title = "No items in this category",
                    description = "Switch category to view all completed files.",
                    actionButtonText = "Show All Files",
                    onActionClick = { selectedCompletedCategory = null },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredCompleted,
                        key = { it.id }
                    ) { item ->
                        HistoryItemCard(
                            entity = item,
                            onPlay = { clickedItem ->
                                val localFile = File(clickedItem.filePath ?: "")
                                if (localFile.exists() && localFile.length() > 0) {
                                    val track = com.example.media.MediaTrack(
                                        id = "history_${clickedItem.id}",
                                        title = clickedItem.title,
                                        artist = "Smart Downloader",
                                        album = if (clickedItem.mediaType == MediaType.AUDIO) "Audio Downloads" else "Video Downloads",
                                        mediaUri = android.net.Uri.fromFile(localFile),
                                        filePath = localFile.absolutePath,
                                        durationMs = 0L,
                                        mediaType = clickedItem.mediaType,
                                        folderName = "Downloads",
                                        sizeBytes = localFile.length(),
                                        dateAdded = clickedItem.completedAt ?: localFile.lastModified()
                                    )
                                    MediaPlaybackService.startServiceAndPlay(context, track)
                                } else {
                                    viewModel.playMediaFile(context, clickedItem)
                                }
                            },
                            onShare = { viewModel.shareMediaFile(context, it) },
                            onRename = { itemToRename = it },
                            onDelete = { itemToDelete = it },
                            onRedownload = { viewModel.redownload(it) },
                            onInfo = { itemForInfo = it },
                            onToggleFavorite = { viewModel.toggleFavorite(it) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}
}
