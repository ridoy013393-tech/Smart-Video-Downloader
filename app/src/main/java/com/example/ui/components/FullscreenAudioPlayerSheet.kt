package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.data.local.AppDatabase
import com.example.media.MediaTrack
import com.example.service.MediaPlaybackService
import com.example.ui.theme.AccentCyan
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Studio-Grade Fullscreen Audio Player Modal.
 * Features: Spinning Vinyl Artwork with ambient radial glow, live animated equalizer bars,
 * Hi-Res codec/sample-rate telemetry, buffered seekbar, 10s skip, speed control, A-B Repeat loop,
 * Studio EQ & +200% Volume Boost, Favorite, Share, Sleep Timer, and Queue drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenAudioPlayerSheet(
    track: MediaTrack,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val service by MediaPlaybackService.serviceInstance.collectAsStateWithLifecycle()
    val playbackError by MediaPlaybackService.playbackError.collectAsStateWithLifecycle()

    val isPlaying by MediaPlaybackService.isPlayingState.collectAsStateWithLifecycle()
    val currentPositionMs by MediaPlaybackService.currentPositionMs.collectAsStateWithLifecycle()
    val totalDurationMs by MediaPlaybackService.durationMs.collectAsStateWithLifecycle()
    val bufferedPositionMs by MediaPlaybackService.bufferedPositionMs.collectAsStateWithLifecycle()
    val playlist by MediaPlaybackService.playlistState.collectAsStateWithLifecycle()
    val repeatMode by MediaPlaybackService.repeatMode.collectAsStateWithLifecycle()
    val shuffleMode by MediaPlaybackService.shuffleMode.collectAsStateWithLifecycle()
    val playbackSpeed by MediaPlaybackService.playbackSpeed.collectAsStateWithLifecycle()
    val sleepMinutes by MediaPlaybackService.sleepTimerRemainingMinutes.collectAsStateWithLifecycle()
    val streamMetadata by MediaPlaybackService.streamMetadata.collectAsStateWithLifecycle()
    val abLoopStartMs by MediaPlaybackService.abLoopStartMs.collectAsStateWithLifecycle()
    val abLoopEndMs by MediaPlaybackService.abLoopEndMs.collectAsStateWithLifecycle()

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showAbLoopSheet by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }

    // Smooth vinyl rotation state (preserves angle when paused)
    var vinylAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            vinylAngle = (vinylAngle + 0.6f) % 360f
            delay(16L)
        }
    }

    LaunchedEffect(track.id) {
        service?.refreshTrackLists()
        withContext(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(context)
            val downloadId = track.id.removePrefix("history_").toLongOrNull()
            isFavorite = if (downloadId != null) {
                db.downloadDao().getDownloadByIdOnce(downloadId)?.isFavorite == true
            } else false
        }
    }

    val audioSpecLine = remember(streamMetadata, track.filePath) {
        val ext = track.filePath?.substringAfterLast('.', "")?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        val ch = when {
            streamMetadata.audioChannels >= 6 -> "5.1"
            streamMetadata.audioChannels == 2 -> "Stereo"
            streamMetadata.audioChannels == 1 -> "Mono"
            else -> null
        }
        listOfNotNull(streamMetadata.audioCodec ?: ext, streamMetadata.sampleRateLabel, streamMetadata.bitrateLabel, ch)
            .joinToString(" • ")
            .ifBlank { "Hi-Res Audio" }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1A1433),
                            ElegantDarkBg,
                            Color(0xFF07090F)
                        )
                    )
                )
                .testTag("fullscreen_audio_player_root")
        ) {
            // Subtle ambient radial halo behind cover art
            Box(
                modifier = Modifier
                    .size(340.dp)
                    .align(Alignment.TopCenter)
                    .padding(top = 90.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ElegantLavender.copy(alpha = if (isPlaying) 0.22f else 0.1f),
                                AccentCyan.copy(alpha = if (isPlaying) 0.08f else 0.03f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = ElegantTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = ElegantTextSecondary,
                            fontSize = 10.sp
                        )
                        Text(
                            text = track.folderName.ifBlank { "Music Library" },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantLavender,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showSleepTimerSheet = true }) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepMinutes > 0) ElegantSuccess else ElegantTextPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val db = AppDatabase.getDatabase(context)
                                    val downloadId = track.id.removePrefix("history_").toLongOrNull()
                                    if (downloadId != null) {
                                        db.downloadDao().toggleFavorite(downloadId)
                                        isFavorite = !isFavorite
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) Color(0xFFFB7185) else ElegantTextPrimary
                            )
                        }
                    }
                }

                // Spinning Vinyl Cover Art
                Box(
                    modifier = Modifier
                        .size(254.dp)
                        .shadow(28.dp, shape = CircleShape, spotColor = ElegantLavender.copy(alpha = 0.7f))
                        .rotate(vinylAngle)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF161326),
                                    Color(0xFF2B234A),
                                    Color(0xFF161326),
                                    Color(0xFF221C3A),
                                    Color(0xFF161326)
                                )
                            )
                        )
                        .border(2.dp, ElegantLavender.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.artworkUri != null) {
                        AsyncImage(
                            model = track.artworkUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(ElegantDeepPlum, Color(0xFF111320))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Audiotrack,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }

                    // Turntable spindle center
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ElegantDarkBg)
                            .border(2.dp, ElegantLavender.copy(alpha = 0.55f), CircleShape)
                    )
                }

                // Title, Artist, Animated Visualizer & Audio Codec Badge
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElegantTextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        AnimatedAudioBars(isPlaying = isPlaying, barCount = 5, color = ElegantLavender)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDeepPlum.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = audioSpecLine,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                                color = ElegantLavender,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        AnimatedAudioBars(isPlaying = isPlaying, barCount = 5, color = AccentCyan)
                    }

                    val errorMessage = playbackError
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElegantError.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = ElegantError,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ElegantLavender,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { service?.retryCurrentTrack() }
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("আবার চেষ্টা", color = ElegantDeepPlum, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ElegantDarkSurface,
                                        border = BorderStroke(1.dp, ElegantDarkBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { FileUtils.openFile(context, track.filePath ?: track.mediaUri.toString(), track.mediaType) }
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("External Player", color = ElegantTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Buffered Seek Timeline
                Column(modifier = Modifier.fillMaxWidth()) {
                    var isDraggingSlider by remember { mutableStateOf(false) }
                    var draggedSliderFraction by remember { mutableFloatStateOf(0f) }

                    val sliderPos = if (totalDurationMs > 0) {
                        (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val bufferedPos = if (totalDurationMs > 0) {
                        (bufferedPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val effectiveFraction = if (isDraggingSlider) draggedSliderFraction else sliderPos
                    val effectivePositionMs = if (isDraggingSlider) (draggedSliderFraction * totalDurationMs).toLong() else currentPositionMs

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bufferedPos)
                                    .height(4.dp)
                                    .background(Color.White.copy(alpha = 0.32f))
                            )
                        }

                        Slider(
                            value = effectiveFraction,
                            onValueChange = { frac ->
                                isDraggingSlider = true
                                draggedSliderFraction = frac
                            },
                            onValueChangeFinished = {
                                service?.seekTo((draggedSliderFraction * totalDurationMs).toLong())
                                isDraggingSlider = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = ElegantLavender,
                                activeTrackColor = ElegantLavender,
                                inactiveTrackColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(effectivePositionMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantTextSecondary
                        )
                        Text(
                            text = if (showRemainingTime && totalDurationMs > 0) {
                                "-${formatDurationMs((totalDurationMs - effectivePositionMs).coerceAtLeast(0L))}"
                            } else {
                                formatDurationMs(totalDurationMs)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showRemainingTime) ElegantLavender else ElegantTextSecondary,
                            modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                        )
                    }
                }

                // Primary Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { service?.setShuffleMode(!shuffleMode) }) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleMode) ElegantLavender else ElegantTextMuted
                        )
                    }

                    IconButton(onClick = { service?.skipToPrevious() }) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = "Previous",
                            tint = ElegantTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(onClick = { service?.seekBackward(10_000L) }) {
                        Icon(
                            Icons.Filled.Replay10,
                            contentDescription = "Rewind 10s",
                            tint = ElegantTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = ElegantLavender,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .clickable { if (isPlaying) service?.pause() else service?.resume() }
                            .testTag("audio_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ElegantDeepPlum,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    IconButton(onClick = { service?.seekForward(10_000L) }) {
                        Icon(
                            Icons.Filled.Forward10,
                            contentDescription = "Forward 10s",
                            tint = ElegantTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    IconButton(onClick = { service?.skipToNext() }) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = "Next",
                            tint = ElegantTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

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

                // Bottom Pro Utilities Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showEqualizerDialog = true }) {
                        Icon(Icons.Filled.Equalizer, contentDescription = "Equalizer & Boost", tint = ElegantLavender)
                    }
                    IconButton(onClick = { showSpeedSheet = true }) {
                        Icon(
                            Icons.Filled.Speed,
                            contentDescription = "Speed",
                            tint = if (kotlin.math.abs(playbackSpeed - 1f) > 0.03f) AccentCyan else ElegantTextPrimary
                        )
                    }
                    IconButton(onClick = { showAbLoopSheet = true }) {
                        Icon(
                            Icons.Filled.Repeat,
                            contentDescription = "A-B Loop",
                            tint = if (abLoopStartMs != null) AccentCyan else ElegantTextPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            FileUtils.shareFile(context, track.filePath, track.title, track.mediaType)
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share", tint = ElegantTextPrimary)
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ElegantDarkSurface,
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showQueueSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                            Text(
                                "Queue (${if (playlist.isNotEmpty()) playlist.size else 1})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Studio Equalizer & +200% Boost
        val activeService = service
        if (showEqualizerDialog && activeService != null) {
            SoundEqualizerDialog(
                audioEffects = activeService.audioEffectsController,
                onDismiss = { showEqualizerDialog = false }
            )
        }

        // Playback Speed Sheet
        if (showSpeedSheet) {
            PlaybackSpeedSheet(
                currentSpeed = playbackSpeed,
                onSelectSpeed = { service?.setPlaybackSpeed(it) },
                onDismiss = { showSpeedSheet = false }
            )
        }

        // A-B Repeat Loop Sheet
        if (showAbLoopSheet) {
            AbLoopSheet(
                currentPositionMs = currentPositionMs,
                loopStartMs = abLoopStartMs,
                loopEndMs = abLoopEndMs,
                onSetA = { service?.setAbLoopStart(it) },
                onSetB = { service?.setAbLoopEnd(it) },
                onClear = { service?.clearAbLoop() },
                onDismiss = { showAbLoopSheet = false }
            )
        }

        // Sleep Timer Sheet
        if (showSleepTimerSheet) {
            SleepTimerSheet(
                currentRemainingMinutes = sleepMinutes,
                onSetTimer = { service?.setSleepTimer(it) },
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        // Playing Queue Sheet
        if (showQueueSheet) {
            val effectivePlaylist = if (playlist.isNotEmpty()) playlist else listOf(track)
            ModalBottomSheet(
                onDismissRequest = { showQueueSheet = false },
                containerColor = ElegantDarkCard,
                dragHandle = { BottomSheetDefaults.DragHandle(color = ElegantTextMuted) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Playing Queue (${effectivePlaylist.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary
                        )
                        IconButton(onClick = { showQueueSheet = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(effectivePlaylist, key = { it.id }) { item ->
                            val isCurrent = item.id == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) ElegantDeepPlum else ElegantDarkSurface)
                                    .clickable {
                                        service?.playTrack(item, effectivePlaylist)
                                        showQueueSheet = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrent) ElegantLavender.copy(alpha = 0.2f) else Color(0xFF232536)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isCurrent) Icons.Filled.GraphicEq else Icons.Filled.Audiotrack,
                                        contentDescription = null,
                                        tint = if (isCurrent) ElegantLavender else ElegantTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isCurrent) ElegantLavender else ElegantTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            item.artist.takeIf { it.isNotBlank() },
                                            if (item.durationMs > 0) formatDurationMs(item.durationMs) else null
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElegantTextSecondary,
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

@Composable
fun AnimatedAudioBars(
    isPlaying: Boolean,
    barCount: Int = 5,
    color: Color = ElegantLavender,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "audioBars")
    val barFractions = List(barCount) { index ->
        if (isPlaying) {
            val duration = 380 + (index * 95)
            val anim by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = if (index % 2 == 0) 1f else 0.78f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = duration, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$index"
            )
            anim
        } else 0.25f
    }

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        barFractions.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((16f * frac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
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
