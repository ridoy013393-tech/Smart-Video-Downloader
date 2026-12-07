package com.example.ui.components

import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.media.MediaTrack
import com.example.service.MediaPlaybackService
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantPlumContainer
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary

/**
 * Premium Fullscreen Audio Player Modal with Vinyl Cover art,
 * Sleep Timer, Equalizer, Shuffle, Repeat, and Live Queue Management.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenAudioPlayerSheet(
    track: MediaTrack,
    onDismiss: () -> Unit
) {
    val service = MediaPlaybackService.instance

    val isPlaying by MediaPlaybackService.isPlayingState.collectAsStateWithLifecycle()
    val currentPositionMs by MediaPlaybackService.currentPositionMs.collectAsStateWithLifecycle()
    val totalDurationMs by MediaPlaybackService.durationMs.collectAsStateWithLifecycle()
    val playlist by MediaPlaybackService.playlistState.collectAsStateWithLifecycle()
    val repeatMode by MediaPlaybackService.repeatMode.collectAsStateWithLifecycle()
    val shuffleMode by MediaPlaybackService.shuffleMode.collectAsStateWithLifecycle()
    val sleepMinutes by MediaPlaybackService.sleepTimerRemainingMinutes.collectAsStateWithLifecycle()

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(ElegantDarkBg)
                .testTag("fullscreen_audio_player_root"),
            color = ElegantDarkBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header (Close, Title, Equalizer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextPrimary)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PLAYING FROM PLAYLIST",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextMuted,
                            letterSpacing = 1.sp,
                            fontSize = 10.sp
                        )
                        Text(
                            text = track.folderName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantLavender
                        )
                    }

                    Row {
                        IconButton(onClick = { showEqualizerDialog = true }) {
                            Icon(Icons.Filled.Equalizer, contentDescription = "Equalizer", tint = ElegantLavender)
                        }
                        IconButton(onClick = { showSleepTimerDialog = true }) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepMinutes > 0) ElegantSuccess else ElegantTextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Vinyl / Artwork Album Cover
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .shadow(24.dp, shape = CircleShape, spotColor = ElegantLavender)
                        .clip(CircleShape)
                        .background(ElegantDeepPlum),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.artworkUri != null) {
                        AsyncImage(
                            model = track.artworkUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Audiotrack,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(90.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Hi-Res Audio",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Inner turntable hole
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ElegantDarkBg)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Song Title & Artist
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = ElegantTextPrimary,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElegantTextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Timeline Seek Bar
                Column(modifier = Modifier.fillMaxWidth()) {
                    var isDraggingSlider by remember { mutableStateOf(false) }
                    var draggedSliderFraction by remember { mutableFloatStateOf(0f) }

                    val sliderPos = if (totalDurationMs > 0) {
                        (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    val effectiveFraction = if (isDraggingSlider) draggedSliderFraction else sliderPos
                    val effectivePositionMs = if (isDraggingSlider) (draggedSliderFraction * totalDurationMs).toLong() else currentPositionMs

                    Slider(
                        value = effectiveFraction,
                        onValueChange = { frac ->
                            isDraggingSlider = true
                            draggedSliderFraction = frac
                        },
                        onValueChangeFinished = {
                            val targetMs = (draggedSliderFraction * totalDurationMs).toLong()
                            service?.seekTo(targetMs)
                            isDraggingSlider = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = ElegantLavender,
                            activeTrackColor = ElegantLavender,
                            inactiveTrackColor = ElegantDarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(effectivePositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextMuted
                        )
                        Text(
                            text = formatDurationMs(totalDurationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextMuted
                        )
                    }
                }

                // Playback Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Shuffle
                    IconButton(
                        onClick = {
                            service?.setShuffleMode(!shuffleMode)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleMode) ElegantLavender else ElegantTextMuted
                        )
                    }

                    // Skip Prev
                    IconButton(
                        onClick = { service?.skipToPrevious() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = ElegantTextPrimary, modifier = Modifier.size(32.dp))
                    }

                    // Play / Pause Main Button
                    IconButton(
                        onClick = {
                            if (isPlaying) service?.pause() else service?.resume()
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(ElegantLavender)
                            .testTag("audio_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ElegantDeepPlum,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    // Skip Next
                    IconButton(
                        onClick = { service?.skipToNext() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = ElegantTextPrimary, modifier = Modifier.size(32.dp))
                    }

                    // Repeat Mode
                    IconButton(
                        onClick = {
                            val nextMode = when (repeatMode) {
                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                else -> Player.REPEAT_MODE_OFF
                            }
                            service?.setRepeatMode(nextMode)
                        }
                    ) {
                        Icon(
                            imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) ElegantLavender else ElegantTextMuted
                        )
                    }
                }

                // Bottom bar: Queue View Trigger & Active Sleep Timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sleepMinutes > 0) {
                        Text(
                            text = "Sleep in: ${sleepMinutes}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantSuccess
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    // Queue List Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showQueueSheet = true }
                            .background(ElegantDarkSurface)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(16.dp))
                        Text("Queue (${playlist.size})", style = MaterialTheme.typography.labelMedium, color = ElegantTextPrimary)
                    }
                }
            }
        }

        // 1. Equalizer Dialog
        if (showEqualizerDialog && service != null) {
            SoundEqualizerDialog(
                audioEffects = service.audioEffectsController,
                onDismiss = { showEqualizerDialog = false }
            )
        }

        // 2. Sleep Timer Dialog
        if (showSleepTimerDialog) {
            Dialog(onDismissRequest = { showSleepTimerDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ElegantDarkCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = ElegantLavender)
                            Text("Set Sleep Timer", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ElegantTextPrimary)
                        }

                        listOf(10, 15, 30, 45, 60).forEach { mins ->
                            Button(
                                onClick = {
                                    service?.setSleepTimer(mins)
                                    showSleepTimerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (sleepMinutes == mins) ElegantLavender else ElegantDarkSurface,
                                    contentColor = if (sleepMinutes == mins) ElegantDeepPlum else ElegantTextPrimary
                                )
                            ) {
                                Text("$mins Minutes")
                            }
                        }

                        if (sleepMinutes > 0) {
                            Button(
                                onClick = {
                                    service?.cancelSleepTimer()
                                    showSleepTimerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF601410), contentColor = Color.White)
                            ) {
                                Text("Turn Off Timer")
                            }
                        }
                    }
                }
            }
        }

        // 3. Current Queue Sheet
        if (showQueueSheet) {
            ModalBottomSheet(
                onDismissRequest = { showQueueSheet = false },
                containerColor = ElegantDarkCard,
                dragHandle = { BottomSheetDefaults.DragHandle(color = ElegantTextMuted) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Playing Queue",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(playlist) { item ->
                            val isCurrent = item.id == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) ElegantDeepPlum.copy(alpha = 0.5f) else Color.Transparent)
                                    .clickable {
                                        service?.playTrack(item, playlist)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isCurrent) Icons.Filled.PlayArrow else Icons.Filled.Audiotrack,
                                    contentDescription = null,
                                    tint = if (isCurrent) ElegantLavender else ElegantTextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isCurrent) ElegantLavender else ElegantTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElegantTextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val hr = min / 60
    return if (hr > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hr, min % 60, sec)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", min, sec)
    }
}
