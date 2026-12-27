package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DownloadEntity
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
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentCyanContainer
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.FileUtils
import com.example.util.NetworkConnectionType
import java.io.File

/**
 * Unified Downloader Screen:
 * Houses the complete Video/Audio download management experience:
 * - Active Queue (Real-time speed, pause/resume, concurrency, batch add)
 * - Downloaded Files (Instant playback in Player, sharing, file details, delete)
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
    val isBatchDialogOpen by viewModel.isBatchDialogOpen.collectAsStateWithLifecycle()

    // Tab state: 0 = Active Queue, 1 = Downloaded Files
    var selectedTab by remember { mutableIntStateOf(0) }

    // Queue Filter & Dialog States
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

    itemToSchedule?.let { scheduleTarget ->
        ScheduleDownloadDialog(
            entity = scheduleTarget,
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
            title = { Text("Clear Download History", color = ElegantTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove all completed download records from history? Your saved video and audio files will remain in device storage.",
                    color = ElegantTextSecondary,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCompletedHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Clear All", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = ElegantLavender, fontWeight = FontWeight.SemiBold)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    itemToDelete?.let { deleteTarget ->
        DeleteConfirmDialog(
            title = deleteTarget.title,
            onDismiss = { itemToDelete = null },
            onConfirm = { deletePhysicalFile ->
                viewModel.deleteDownload(deleteTarget, deletePhysicalFile)
                itemToDelete = null
            }
        )
    }

    itemToRename?.let { renameTarget ->
        RenameFileDialog(
            currentName = renameTarget.title,
            onDismiss = { itemToRename = null },
            onConfirm = { newTitle ->
                viewModel.renameDownload(renameTarget.id, newTitle)
                itemToRename = null
            }
        )
    }

    itemForInfo?.let { infoTarget ->
        FileInfoDialog(
            entity = infoTarget,
            onDismiss = { itemForInfo = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("downloader_screen")
    ) {
        // Top Tab Switcher: Active Queue vs Downloaded Files
        Surface(
            color = ElegantDarkSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = ElegantDarkSurface,
                    contentColor = ElegantLavender,
                    divider = {},
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = ElegantLavender,
                            height = 2.5.dp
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
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false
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
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        },
                        modifier = Modifier.testTag("downloader_tab_completed")
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = ElegantDarkBorder)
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

                // Minimal Network Alert
                AnimatedVisibility(
                    visible = isOffline || isCellularWithWifiOnly,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOffline) ElegantError.copy(alpha = 0.12f) else ElegantDarkCard
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isOffline) ElegantError.copy(alpha = 0.45f) else AccentCyan.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isOffline) Icons.Default.SignalCellularAlt else Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (isOffline) ElegantError else AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isOffline) {
                                    "Offline — No internet connection detected."
                                } else {
                                    "Wi-Fi Only mode active — Downloads paused on mobile data."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = ElegantTextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (queueDownloads.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyStateView(
                            icon = Icons.Outlined.Download,
                            title = "Download Queue is Empty",
                            description = "Paste any supported video or audio link on the Home screen to start downloading.",
                            actionButtonText = "Go to Home",
                            onActionClick = onNavigateToHome,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { viewModel.openBatchDialog() },
                            colors = ButtonDefaults.textButtonColors(contentColor = ElegantLavender)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlaylistAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Batch Add Multiple Links",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    // Uncluttered Queue Action Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Active (${queueDownloads.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = ElegantTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (totalSpeedBytesPerSec > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AccentCyanContainer,
                                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = AccentCyan,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = FileUtils.formatSpeed(totalSpeedBytesPerSec),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AccentCyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Compact Quick Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (failedCount > 0) {
                                Button(
                                    onClick = { viewModel.retryAllFailedDownloads() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry ($failedCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }

                            if (activeDownloadingCount > 0) {
                                Button(
                                    onClick = { viewModel.pauseAllDownloads() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkCard),
                                    border = BorderStroke(1.dp, ElegantDarkBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElegantTextPrimary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pause", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ElegantTextPrimary, maxLines = 1, softWrap = false)
                                }
                            } else if (pausedCount > 0) {
                                Button(
                                    onClick = { viewModel.resumeAllDownloads() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDeepPlum),
                                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElegantLavender)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resume", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ElegantLavender, maxLines = 1, softWrap = false)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElegantDeepPlum,
                                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                                modifier = Modifier.size(32.dp)
                            ) {
                                IconButton(
                                    onClick = { viewModel.openBatchDialog() },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlaylistAdd,
                                        contentDescription = "Batch Add",
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Active Queue List
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 2.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = queueDownloads,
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
            // TAB 1: DOWNLOADED FILES
            // ==========================================
            if (selectedTab == 1) {
                if (completedDownloads.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedCompletedCategory == null,
                                onClick = { selectedCompletedCategory = null },
                                label = {
                                    Text(
                                        text = "All (${completedDownloads.size})",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedCompletedCategory == null,
                                    borderColor = ElegantDarkBorder,
                                    selectedBorderColor = ElegantLavender.copy(alpha = 0.5f)
                                )
                            )
                            FilterChip(
                                selected = selectedCompletedCategory == MediaType.VIDEO,
                                onClick = { selectedCompletedCategory = MediaType.VIDEO },
                                leadingIcon = {
                                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text(
                                        text = "Videos",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedCompletedCategory == MediaType.VIDEO,
                                    borderColor = ElegantDarkBorder,
                                    selectedBorderColor = ElegantLavender.copy(alpha = 0.5f)
                                )
                            )
                            FilterChip(
                                selected = selectedCompletedCategory == MediaType.AUDIO,
                                onClick = { selectedCompletedCategory = MediaType.AUDIO },
                                leadingIcon = {
                                    Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text(
                                        text = "Audio",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedCompletedCategory == MediaType.AUDIO,
                                    borderColor = ElegantDarkBorder,
                                    selectedBorderColor = ElegantLavender.copy(alpha = 0.5f)
                                )
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDarkCard,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(
                                onClick = { showClearHistoryDialog = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("clear_completed_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear History",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (completedDownloads.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Folder,
                        title = "No Downloaded Files Yet",
                        description = "Completed videos and audio tracks appear here for offline playback and quick sharing.",
                        actionButtonText = "Download Media",
                        onActionClick = onNavigateToHome,
                        modifier = Modifier.weight(1f)
                    )
                } else if (filteredCompleted.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Folder,
                        title = "No Files in This Category",
                        description = "Switch filters to view all of your saved downloads.",
                        actionButtonText = "Show All Files",
                        onActionClick = { selectedCompletedCategory = null },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = filteredCompleted,
                            key = { it.id }
                        ) { item ->
                            HistoryItemCard(
                                entity = item,
                                onPlay = { clickedItem ->
                                    val path = clickedItem.filePath?.trim().orEmpty()
                                    val resolvedClickedUri = com.example.util.MediaStoreHelper.resolvePlayableUri(
                                        context = context,
                                        filePathOrUri = path,
                                        mediaType = clickedItem.mediaType
                                    )

                                    if (resolvedClickedUri != null) {
                                        val playlist = filteredCompleted
                                            .filter { it.mediaType == clickedItem.mediaType && !it.filePath.isNullOrBlank() }
                                            .mapNotNull { entity ->
                                                val p = entity.filePath?.trim().orEmpty()
                                                val uri = com.example.util.MediaStoreHelper.resolvePlayableUri(
                                                    context = context,
                                                    filePathOrUri = p,
                                                    mediaType = entity.mediaType
                                                ) ?: return@mapNotNull null
                                                com.example.media.MediaTrack(
                                                    id = "history_${entity.id}",
                                                    title = entity.title,
                                                    artist = "Smart Downloader",
                                                    album = if (entity.mediaType == MediaType.AUDIO) "Audio Downloads" else "Video Downloads",
                                                    mediaUri = uri,
                                                    filePath = p,
                                                    durationMs = 0L,
                                                    mediaType = entity.mediaType,
                                                    folderName = "Downloads",
                                                    sizeBytes = if (uri.scheme == "file") File(p).length() else entity.totalBytes,
                                                    dateAdded = entity.completedAt ?: System.currentTimeMillis()
                                                )
                                            }
                                        val targetTrack = playlist.find { it.id == "history_${clickedItem.id}" }
                                            ?: com.example.media.MediaTrack(
                                                id = "history_${clickedItem.id}",
                                                title = clickedItem.title,
                                                artist = "Smart Downloader",
                                                album = if (clickedItem.mediaType == MediaType.AUDIO) "Audio Downloads" else "Video Downloads",
                                                mediaUri = resolvedClickedUri,
                                                filePath = path,
                                                durationMs = 0L,
                                                mediaType = clickedItem.mediaType,
                                                folderName = "Downloads",
                                                sizeBytes = clickedItem.totalBytes,
                                                dateAdded = clickedItem.completedAt ?: System.currentTimeMillis()
                                            )
                                        MediaPlaybackService.startServiceAndPlay(
                                            context,
                                            targetTrack,
                                            playlist.ifEmpty { listOf(targetTrack) }
                                        )
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "ফাইলটি ফোনে খুঁজে পাওয়া যায়নি। দয়া করে আবার ডাউনলোড করুন।",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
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
                    }
                }
            }
        }
    }
}
