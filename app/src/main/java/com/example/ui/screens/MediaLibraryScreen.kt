package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaType
import com.example.media.MediaScanner
import com.example.media.MediaTrack
import com.example.service.MediaPlaybackService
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
import java.io.File

/**
 * Full Media Library Screen automatically scanning storage for Audio and Video files,
 * with Folder groupings, Search, Shuffle Play, and direct launch into Professional Player.
 */
@Composable
fun MediaLibraryScreen(
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Audio, 1 = Video, 2 = Folders
    var audioTracks by remember { mutableStateOf<List<MediaTrack>>(emptyList()) }
    var videoTracks by remember { mutableStateOf<List<MediaTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(true) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var selectedFolderFilter by remember { mutableStateOf<String?>(null) }

    // Load & scan media on mount or manual refresh
    fun scanMedia() {
        isScanning = true
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).apply {
            MediaPlaybackService.instance // Ensure service is warm
        }
        // Launch in background
        kotlinx.coroutines.MainScope().run {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).run {
                kotlinx.coroutines.runBlocking {
                    val (audios, videos) = MediaScanner.scanDeviceMedia(context)
                    audioTracks = audios
                    videoTracks = videos
                    isScanning = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val (audios, videos) = MediaScanner.scanDeviceMedia(context)
        audioTracks = audios
        videoTracks = videos
        isScanning = false
    }

    val currentList = remember(selectedTab, audioTracks, videoTracks, searchQuery, selectedFolderFilter) {
        val baseList = when (selectedTab) {
            0 -> audioTracks
            1 -> videoTracks
            else -> audioTracks + videoTracks
        }
        baseList.filter { track ->
            val matchSearch = searchQuery.isBlank() ||
                    track.title.contains(searchQuery, ignoreCase = true) ||
                    track.artist.contains(searchQuery, ignoreCase = true)
            val matchFolder = selectedFolderFilter == null || track.folderName.equals(selectedFolderFilter, ignoreCase = true)
            matchSearch && matchFolder
        }
    }

    val folders = remember(audioTracks, videoTracks) {
        (audioTracks + videoTracks).map { it.folderName }.distinct().sorted()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("media_library_screen")
    ) {
        // Tab Row (Audio / Video / Folders)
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
                onClick = { selectedTab = 0; selectedFolderFilter = null },
                text = { Text("Audio (${audioTracks.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                icon = { Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1; selectedFolderFilter = null },
                text = { Text("Video (${videoTracks.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                icon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Folders (${folders.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                icon = { Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        // Subheader Controls: Search, Shuffle & Refresh
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Folder chips if tab != 2
                if (selectedTab != 2 && folders.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFolderFilter == null,
                                onClick = { selectedFolderFilter = null },
                                label = { Text("All", fontSize = 11.sp) },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                )
                            )
                        }
                        items(folders) { folder ->
                            FilterChip(
                                selected = selectedFolderFilter == folder,
                                onClick = {
                                    selectedFolderFilter = if (selectedFolderFilter == folder) null else folder
                                },
                                label = { Text(folder, fontSize = 11.sp) },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElegantDeepPlum,
                                    selectedLabelColor = ElegantLavender,
                                    containerColor = ElegantDarkSurface,
                                    labelColor = ElegantTextSecondary
                                )
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Shuffle Play
                    if (currentList.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val shuffled = currentList.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = ElegantLavender)
                        }
                    }

                    // Search Toggle
                    IconButton(onClick = { isSearchExpanded = !isSearchExpanded }) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Filled.Clear else Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = ElegantTextPrimary
                        )
                    }
                }
            }

            // Search Bar
            AnimatedVisibility(visible = isSearchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search media by title or artist...", color = ElegantTextMuted, fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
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
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = ElegantLavender)
                    Text("Scanning media files...", style = MaterialTheme.typography.bodySmall, color = ElegantTextMuted)
                }
            }
        } else if (selectedTab == 2) {
            // Folders Tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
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
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = ElegantTextPrimary)
                                Text("${tracksInFolder.size} files", style = MaterialTheme.typography.labelSmall, color = ElegantTextSecondary)
                            }
                        }
                    }
                }
            }
        } else if (currentList.isEmpty()) {
            EmptyStateView(
                icon = if (selectedTab == 0) Icons.Filled.Audiotrack else Icons.Filled.Videocam,
                title = "No ${if (selectedTab == 0) "audio" else "video"} files found",
                description = "Downloaded and device media will appear here for background audio playback and offline entertainment.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElegantDeepPlum),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (track.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                                    contentDescription = null,
                                    tint = if (track.mediaType == MediaType.AUDIO) ElegantSuccess else ElegantLavender,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${track.artist} • ${track.folderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (track.durationMs > 0) {
                                Text(
                                    text = formatDurationMs(track.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextMuted,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = { onPlayTrack(track, currentList) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ElegantLavender.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
