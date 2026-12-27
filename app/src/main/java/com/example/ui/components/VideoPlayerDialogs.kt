package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.media.MediaTrack
import com.example.service.SelectableMediaTrack
import com.example.service.StreamMetadata
import com.example.ui.theme.AccentCyan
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
import java.util.Locale

/**
 * Pro Playback Speed Sheet with fine-grained slider (0.25x - 3.0x) and quick preset chips.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = ElegantLavender)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Playback Speed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElegantDeepPlum,
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2fx", currentSpeed),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantLavender,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Fine-grained speed slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Slider(
                    value = currentSpeed.coerceIn(0.25f, 3.0f),
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.25f, 3.0f)
                        onSelectSpeed(snapped)
                    },
                    valueRange = 0.25f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElegantLavender,
                        activeTrackColor = ElegantLavender,
                        inactiveTrackColor = ElegantDarkBorder
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0.25x", style = MaterialTheme.typography.labelSmall, color = ElegantTextMuted)
                    Text("1.0x Normal", style = MaterialTheme.typography.labelSmall, color = ElegantTextSecondary)
                    Text("3.0x", style = MaterialTheme.typography.labelSmall, color = ElegantTextMuted)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speeds.forEach { speed ->
                    val isSelected = kotlin.math.abs(currentSpeed - speed) < 0.03f
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectSpeed(speed) },
                        label = {
                            Text(
                                text = if (speed == 1.0f) "1.0x" else "${speed}x",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElegantLavender,
                            selectedLabelColor = ElegantDeepPlum,
                            containerColor = ElegantDarkCard,
                            labelColor = ElegantTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = ElegantDarkBorder,
                            selectedBorderColor = ElegantLavender
                        )
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElegantLavender,
                    contentColor = ElegantDeepPlum
                )
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Subtitle Selection Bottom Sheet backed by real TrackSelectionOverride tracks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSelectionSheet(
    isSubtitlesEnabled: Boolean,
    subtitleTracks: List<SelectableMediaTrack>,
    onSelectTrack: (SelectableMediaTrack?) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null, tint = ElegantLavender)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Subtitles & Captions",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            // Off option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!isSubtitlesEnabled || subtitleTracks.none { it.isSelected }) ElegantDeepPlum else Color.Transparent)
                    .clickable {
                        onSelectTrack(null)
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SubtitlesOff, contentDescription = null, tint = ElegantTextMuted, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Off", color = ElegantTextPrimary, style = MaterialTheme.typography.bodyMedium)
                }
                if (!isSubtitlesEnabled || subtitleTracks.none { it.isSelected }) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(20.dp))
                }
            }

            if (subtitleTracks.isEmpty()) {
                Text(
                    text = "No embedded subtitles found in this file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElegantTextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else {
                subtitleTracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (track.isSelected) ElegantDeepPlum else Color.Transparent)
                            .clickable {
                                onSelectTrack(track)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Filled.Subtitles,
                                contentDescription = null,
                                tint = if (track.isSelected) ElegantLavender else ElegantTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = track.label,
                                    color = if (track.isSelected) ElegantLavender else ElegantTextPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.detail,
                                    color = ElegantTextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (track.isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    onPickExternalSubtitle()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDeepPlum),
                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Load Subtitle File (.srt, .vtt, .ass)", color = ElegantLavender, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Audio Track Selection Bottom Sheet backed by real TrackSelectionOverride tracks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTrackSelectionSheet(
    audioTracks: List<SelectableMediaTrack>,
    onSelectTrack: (SelectableMediaTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = ElegantLavender)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Audio Tracks",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            if (audioTracks.isEmpty()) {
                Text(
                    "Default Audio Track",
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                    color = ElegantTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                audioTracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (track.isSelected) ElegantDeepPlum else Color.Transparent)
                            .clickable {
                                onSelectTrack(track)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Filled.Audiotrack,
                                contentDescription = null,
                                tint = if (track.isSelected) ElegantLavender else ElegantTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = track.label,
                                    color = if (track.isSelected) ElegantLavender else ElegantTextPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.detail,
                                    color = ElegantTextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (track.isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A-B Repeat Loop control sheet for studying, music practice, or scene replay.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbLoopSheet(
    currentPositionMs: Long,
    loopStartMs: Long?,
    loopEndMs: Long?,
    onSetA: (Long) -> Unit,
    onSetB: (Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = AccentCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "A–B Repeat Loop",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElegantDarkCard,
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Point A", style = MaterialTheme.typography.labelSmall, color = ElegantTextMuted)
                        Text(
                            text = if (loopStartMs != null) formatDuration(loopStartMs) else "Not set",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (loopStartMs != null) ElegantLavender else ElegantTextSecondary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Point B", style = MaterialTheme.typography.labelSmall, color = ElegantTextMuted)
                        Text(
                            text = if (loopEndMs != null) formatDuration(loopEndMs) else "Not set",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (loopEndMs != null) AccentCyan else ElegantTextSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onSetA(currentPositionMs) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantDeepPlum,
                        contentColor = ElegantLavender
                    )
                ) {
                    Text("Set A (${formatDuration(currentPositionMs)})", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = { onSetB(currentPositionMs) },
                    enabled = loopStartMs != null && currentPositionMs > loopStartMs + 500L,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentCyan,
                        contentColor = ElegantDarkBgColor
                    )
                ) {
                    Text("Set B", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (loopStartMs != null || loopEndMs != null) {
                OutlinedButton(
                    onClick = {
                        onClear()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.5f))
                ) {
                    Text("Clear Loop", color = ElegantError, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private val ElegantDarkBgColor = Color(0xFF0B0D14)

/**
 * Video Playlist / Queue Bottom Sheet with thumbnails and active playback indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlaylistSheet(
    playlist: List<MediaTrack>,
    currentTrackId: String,
    onPlayTrack: (MediaTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Up Next Playlist",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                    Text(
                        "${playlist.size} items in queue",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElegantTextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(playlist, key = { it.id }) { track ->
                    val isCurrent = track.id == currentTrackId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onPlayTrack(track)
                                onDismiss()
                            },
                        color = if (isCurrent) ElegantDeepPlum else ElegantDarkCard,
                        border = if (isCurrent) BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 60.dp, height = 40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF232536)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (track.artworkUri != null) {
                                    AsyncImage(
                                        model = track.artworkUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isCurrent) Icons.Filled.GraphicEq else Icons.Filled.Movie,
                                        contentDescription = null,
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = "Now Playing",
                                            tint = ElegantLavender,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isCurrent) ElegantLavender else ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        track.folderName.takeIf { it.isNotBlank() },
                                        if (track.durationMs > 0) formatDuration(track.durationMs) else null,
                                        if (track.sizeBytes > 0) formatBytes(track.sizeBytes) else null
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Technical Media Information Details Sheet backed by live ExoPlayer stream telemetry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailsSheet(
    track: MediaTrack,
    durationMs: Long,
    streamMetadata: StreamMetadata = StreamMetadata(),
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = ElegantLavender)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Media Technical Info",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            // Quick Technical Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                streamMetadata.resolutionLabel.takeIf { it.isNotBlank() }?.let {
                    MetaBadge(label = it, color = ElegantLavender)
                }
                streamMetadata.videoCodec?.let {
                    MetaBadge(label = it, color = AccentCyan)
                }
                streamMetadata.fpsLabel?.let {
                    MetaBadge(label = it, color = ElegantSuccess)
                }
                streamMetadata.audioCodec?.let {
                    MetaBadge(label = it, color = ElegantTextSecondary)
                }
            }

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))

            InfoItem("Title", track.title)
            InfoItem("Duration", formatDuration(durationMs))
            InfoItem("File Size", formatBytes(track.sizeBytes))
            InfoItem("Folder", track.folderName)
            streamMetadata.bitrateLabel?.let { InfoItem("Stream Bitrate", it) }
            streamMetadata.sampleRateLabel?.let {
                val ch = when {
                    streamMetadata.audioChannels >= 6 -> "5.1 Surround"
                    streamMetadata.audioChannels == 2 -> "Stereo"
                    streamMetadata.audioChannels == 1 -> "Mono"
                    else -> ""
                }
                InfoItem("Audio Format", listOf(streamMetadata.audioCodec ?: "", it, ch).filter { s -> s.isNotBlank() }.joinToString(" • "))
            }
            InfoItem("Container", track.filePath?.substringAfterLast('.', "MP4")?.uppercase() ?: "MP4")
            track.filePath?.let { InfoItem("Path", it) }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun MetaBadge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun InfoItem(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ElegantTextMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = ElegantTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sleep Timer Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    currentRemainingMinutes: Int,
    onSetTimer: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = listOf(10, 15, 30, 45, 60, 90)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = ElegantLavender)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Sleep Timer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (currentRemainingMinutes <= 0) ElegantDeepPlum else Color.Transparent)
                    .clickable {
                        onSetTimer(0)
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TimerOff, contentDescription = null, tint = ElegantTextMuted, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Timer Off", color = ElegantTextPrimary, style = MaterialTheme.typography.bodyMedium)
                }
                if (currentRemainingMinutes <= 0) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(20.dp))
                }
            }

            options.forEach { minutes ->
                val isSelected = currentRemainingMinutes == minutes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) ElegantDeepPlum else Color.Transparent)
                        .clickable {
                            onSetTimer(minutes)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$minutes minutes",
                        color = if (isSelected) ElegantLavender else ElegantTextPrimary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    if (isSelected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}
