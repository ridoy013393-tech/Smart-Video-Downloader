package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaType
import com.example.media.MediaScanner
import com.example.media.MediaTrack
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import kotlinx.coroutines.launch

/**
 * Full Media Library Screen automatically scanning storage for Audio and Video files,
 * with Folder groupings, Search, Shuffle Play, Refresh, and direct launch into Player.
 */
@Composable
fun MediaLibraryScreen(
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    vaultedPaths: Set<String> = emptySet(),
    hasVaultPin: () -> Boolean = { false },
    onSetVaultPin: (String) -> Unit = {},
    onVerifyVaultPin: (String) -> Boolean = { false },
    onAddFileToVault: (String) -> Unit = {},
    onRemoveFileFromVault: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Audio, 1 = Video, 2 = Folders
    var audioTracks by remember { mutableStateOf<List<MediaTrack>>(emptyList()) }
    var videoTracks by remember { mutableStateOf<List<MediaTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(true) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var selectedFolderFilter by remember { mutableStateOf<String?>(null) }
    var showVaultDialog by remember { mutableStateOf(false) }
    var toolTargetTrack by remember { mutableStateOf<MediaTrack?>(null) }

    suspend fun performScan() {
        isScanning = true
        try {
            val (audios, videos) = MediaScanner.scanDeviceMedia(context)
            audioTracks = audios
            videoTracks = videos
        } finally {
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        performScan()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isScanning) {
                coroutineScope.launch {
                    val (audios, videos) = MediaScanner.scanDeviceMedia(context)
                    audioTracks = audios
                    videoTracks = videos
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val vaultKeyOf: (MediaTrack) -> String = { it.filePath?.takeIf { p -> p.isNotBlank() } ?: it.mediaUri.toString() }

    val vaultTracks = remember(audioTracks, videoTracks, vaultedPaths) {
        (audioTracks + videoTracks).filter { vaultedPaths.contains(vaultKeyOf(it)) }
    }

    val currentList = remember(selectedTab, audioTracks, videoTracks, searchQuery, selectedFolderFilter, vaultedPaths) {
        val baseList = when (selectedTab) {
            0 -> audioTracks
            1 -> videoTracks
            else -> audioTracks + videoTracks
        }.filterNot { vaultedPaths.contains(vaultKeyOf(it)) }
        baseList.filter { track ->
            val matchSearch = searchQuery.isBlank() ||
                track.title.contains(searchQuery, ignoreCase = true) ||
                track.artist.contains(searchQuery, ignoreCase = true)
            val matchFolder = selectedFolderFilter == null || track.folderName.equals(selectedFolderFilter, ignoreCase = true)
            matchSearch && matchFolder
        }
    }

    val folders = remember(audioTracks, videoTracks, vaultedPaths) {
        (audioTracks + videoTracks)
            .filterNot { vaultedPaths.contains(vaultKeyOf(it)) }
            .map { it.folderName }
            .distinct()
            .sorted()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("media_library_screen")
    ) {
        // Compact Inline Tab Row (Audio / Video / Folders)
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
                        onClick = { selectedTab = 0; selectedFolderFilter = null },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Filled.Audiotrack else Icons.Outlined.Audiotrack,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Audio (${audioTracks.size})",
                                    fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; selectedFolderFilter = null },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Filled.Videocam else Icons.Outlined.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Video (${videoTracks.size})",
                                    fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 2) Icons.Filled.Folder else Icons.Outlined.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Folders (${folders.size})",
                                    fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = ElegantDarkBorder)
            }
        }

        // Subheader Controls: Folder Chips, Shuffle, Search & Refresh
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedTab != 2 && folders.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFolderFilter == null,
                                onClick = { selectedFolderFilter = null },
                                label = {
                                    Text("All", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedFolderFilter == null,
                                    borderColor = ElegantDarkBorder,
                                    selectedBorderColor = ElegantLavender.copy(alpha = 0.5f)
                                )
                            )
                        }
                        items(folders) { folder ->
                            FilterChip(
                                selected = selectedFolderFilter == folder,
                                onClick = {
                                    selectedFolderFilter = if (selectedFolderFilter == folder) null else folder
                                },
                                label = {
                                    Text(folder, fontSize = 11.sp, maxLines = 1, softWrap = false)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedFolderFilter == folder,
                                    borderColor = ElegantDarkBorder,
                                    selectedBorderColor = ElegantLavender.copy(alpha = 0.5f)
                                )
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (selectedTab == 2) "${folders.size} Folders" else "Your Library",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ElegantTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (currentList.isNotEmpty() && selectedTab != 2) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDeepPlum,
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                            modifier = Modifier.size(34.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val shuffled = currentList.shuffled()
                                    onPlayTrack(shuffled.first(), shuffled)
                                },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    Icons.Filled.Shuffle,
                                    contentDescription = "Shuffle Play",
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (vaultTracks.isNotEmpty()) ElegantDeepPlum else ElegantDarkCard,
                        border = BorderStroke(
                            1.dp,
                            if (vaultTracks.isNotEmpty()) ElegantLavender.copy(alpha = 0.5f) else ElegantDarkBorder
                        ),
                        modifier = Modifier.size(34.dp)
                    ) {
                        IconButton(
                            onClick = { showVaultDialog = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("open_private_vault_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Private Vault",
                                tint = ElegantLavender,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSearchExpanded) ElegantDeepPlum else ElegantDarkCard,
                        border = BorderStroke(1.dp, if (isSearchExpanded) ElegantLavender else ElegantDarkBorder),
                        modifier = Modifier.size(34.dp)
                    ) {
                        IconButton(
                            onClick = {
                                isSearchExpanded = !isSearchExpanded
                                if (!isSearchExpanded) searchQuery = ""
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = if (isSearchExpanded) Icons.Filled.Clear else Icons.Filled.Search,
                                contentDescription = "Search Media",
                                tint = if (isSearchExpanded) ElegantLavender else ElegantTextPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElegantDarkCard,
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier.size(34.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (!isScanning) {
                                    coroutineScope.launch { performScan() }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Rescan Library",
                                tint = ElegantTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isSearchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by title or artist...", color = ElegantTextMuted, fontSize = 13.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ElegantDarkSurface,
                        unfocusedContainerColor = ElegantDarkSurface,
                        focusedBorderColor = ElegantLavender,
                        unfocusedBorderColor = ElegantDarkBorder,
                        focusedTextColor = ElegantTextPrimary,
                        unfocusedTextColor = ElegantTextPrimary
                    ),
                    singleLine = true
                )
            }
        }

        // Main List or State
        if (isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = ElegantLavender, strokeWidth = 3.dp)
                    Text("Scanning device media...", style = MaterialTheme.typography.bodySmall, color = ElegantTextMuted)
                }
            }
        } else if (selectedTab == 2) {
            if (folders.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Folder,
                    title = "No Media Folders Found",
                    description = "Downloaded and device audio or video folders will appear here.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(folders) { folder ->
                        val tracksInFolder = (audioTracks + videoTracks).filter { it.folderName == folder }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedFolderFilter = folder
                                    selectedTab = if (tracksInFolder.any { it.mediaType == MediaType.AUDIO }) 0 else 1
                                },
                            color = ElegantDarkCard,
                            border = BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ElegantDeepPlum),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElegantTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${tracksInFolder.size} media files",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElegantTextSecondary
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(20.dp)) }
                }
            }
        } else if (currentList.isEmpty()) {
            EmptyStateView(
                icon = if (selectedTab == 0) Icons.Outlined.Audiotrack else Icons.Outlined.Videocam,
                title = "No ${if (selectedTab == 0) "Audio" else "Video"} Files Found",
                description = "Downloaded and device media files will appear here for offline playback.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = currentList,
                    key = { it.id }
                ) { track ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onPlayTrack(track, currentList)
                            },
                        color = ElegantDarkCard,
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElegantDeepPlum),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (track.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                                    contentDescription = null,
                                    tint = if (track.mediaType == MediaType.AUDIO) ElegantSuccess else ElegantLavender,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${track.artist} • ${track.folderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (track.durationMs > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatDurationMs(track.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "Media options",
                                        tint = ElegantTextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (track.mediaType == MediaType.VIDEO) "অডিও বের করুন / ট্রিম" else "অডিও ট্রিম করুন")
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.ContentCut, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            toolTargetTrack = track
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("প্রাইভেট ভল্টে লক করুন") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Lock, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            if (!hasVaultPin()) {
                                                showVaultDialog = true
                                            } else {
                                                onAddFileToVault(vaultKeyOf(track))
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "ফাইলটি প্রাইভেট ভল্টে লুকানো হয়েছে",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onPlayTrack(track, currentList) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ElegantLavender)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color(0xFF0B0D14),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showVaultDialog) {
        com.example.ui.components.PrivateVaultDialog(
            hasPin = hasVaultPin(),
            vaultTracks = vaultTracks,
            onSetPin = onSetVaultPin,
            onVerifyPin = onVerifyVaultPin,
            onPlayTrack = { t -> onPlayTrack(t, listOf(t)) },
            onRestoreTrack = { t ->
                onRemoveFileFromVault(vaultKeyOf(t))
                android.widget.Toast.makeText(
                    context,
                    "ফাইলটি ভল্ট থেকে ফেরত আনা হয়েছে",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showVaultDialog = false }
        )
    }

    toolTargetTrack?.let { target ->
        com.example.ui.components.MediaToolsDialog(
            track = target,
            onCompleted = {
                coroutineScope.launch { performScan() }
            },
            onDismiss = { toolTargetTrack = null }
        )
    }
}
