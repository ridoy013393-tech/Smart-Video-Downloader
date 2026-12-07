package com.example.ui.components

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.AppDatabase
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.media.MediaTrack
import com.example.service.MediaPlaybackService
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Professional Multimedia Full-Screen Video Player (VLC-Level Experience)
 * - 100% immersive edge-to-edge pure video canvas (Zero background UI leakage)
 * - Gesture Controls: Swipe left (Brightness), Swipe right (Volume), Horizontal swipe (Scrub seek), Double-tap (10s seek)
 * - Picture-in-Picture (PiP) mode
 * - Orientation Switcher (Auto-Rotate, Landscape Lock, Portrait Lock)
 * - Subtitle engine (embedded tracks + external .srt/.vtt file picker)
 * - Multi-audio track selector
 * - Playback speed control (0.25x to 2.0x)
 * - Video screenshot capture to Gallery
 * - Resume playback from last position with smart chip
 * - Video playlist drawer & Next/Previous navigation
 * - Screen lock toggle (prevents accidental touch interruptions)
 * - Sleep timer & Aspect ratio modes (Fit, Zoom/Crop, Stretch)
 */
@OptIn(UnstableApi::class)
@Composable
fun FullscreenVideoPlayerDialog(
    track: MediaTrack,
    onDismiss: () -> Unit,
    onShare: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val service = MediaPlaybackService.instance
    val userSettings = remember { UserSettings(context) }
    val configuration = LocalConfiguration.current

    // Media States
    val isPlaying by MediaPlaybackService.isPlayingState.collectAsStateWithLifecycle()
    val isBuffering by MediaPlaybackService.isBufferingState.collectAsStateWithLifecycle()
    val currentPositionMs by MediaPlaybackService.currentPositionMs.collectAsStateWithLifecycle()
    val totalDurationMs by MediaPlaybackService.durationMs.collectAsStateWithLifecycle()
    val bufferedPositionMs by MediaPlaybackService.bufferedPositionMs.collectAsStateWithLifecycle()
    val playbackSpeed by MediaPlaybackService.playbackSpeed.collectAsStateWithLifecycle()
    val isMuted by MediaPlaybackService.isMuted.collectAsStateWithLifecycle()
    val playlist by MediaPlaybackService.playlistState.collectAsStateWithLifecycle()
    val sleepTimerMinutes by MediaPlaybackService.sleepTimerRemainingMinutes.collectAsStateWithLifecycle()

    // Player UI States
    var isControlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var orientationMode by remember { mutableIntStateOf(0) } // 0: Auto, 1: Landscape, 2: Portrait
    var isFavorite by remember { mutableStateOf(false) }

    // Dialog & Sheet Visibility
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioTrackSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    // Gesture & HUD Overlays
    var gestureOverlayText by remember { mutableStateOf<String?>(null) }
    var gestureOverlayIcon by remember { mutableStateOf<ImageVector?>(null) }
    var gestureOverlayProgress by remember { mutableFloatStateOf(-1f) }

    // Resume position prompt
    var resumePromptMs by remember { mutableStateOf<Long?>(null) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var draggedSliderFraction by remember { mutableFloatStateOf(0f) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }

    // Handle Android System Back button/gesture
    BackHandler(enabled = true) {
        if (isScreenLocked) {
            isScreenLocked = false
        } else {
            onDismiss()
        }
    }

    // External Subtitle File Picker (.srt, .vtt)
    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            service?.attachExternalSubtitle(uri)
            gestureOverlayIcon = Icons.Filled.Subtitles
            gestureOverlayText = "External Subtitle Loaded"
            gestureOverlayProgress = -1f
        }
    }

    // Query and update Favorite status from Database
    LaunchedEffect(track.id) {
        withContext(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(context)
            val downloadId = track.id.removePrefix("history_").toLongOrNull()
            if (downloadId != null) {
                val entity = db.downloadDao().getDownloadByIdOnce(downloadId)
                isFavorite = entity?.isFavorite == true
            }
        }
    }

    // Smart Resume Position detection on initial launch
    LaunchedEffect(track.filePath, track.id) {
        val key = track.filePath ?: track.id
        val saved = userSettings.getVideoPlaybackPosition(key)
        if (saved > 5000L && (totalDurationMs <= 0 || saved < totalDurationMs - 10000L)) {
            resumePromptMs = saved
        }
    }

    // Auto-save watch position periodically
    LaunchedEffect(isPlaying, currentPositionMs) {
        if (isPlaying && currentPositionMs > 2000L) {
            val key = track.filePath ?: track.id
            userSettings.saveVideoPlaybackPosition(key, currentPositionMs)
        }
    }

    // Auto-dismiss resume prompt after 7 seconds
    LaunchedEffect(resumePromptMs) {
        if (resumePromptMs != null) {
            delay(7000)
            resumePromptMs = null
        }
    }

    // True Full-Screen Immersive Window & Screen-On configuration
    DisposableEffect(activity) {
        val window = activity?.window
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        onDispose {
            val win = activity?.window
            if (win != null) {
                val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Pause video playback on app lifecycle stop if background audio is not desired
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val isPip = activity?.isInPictureInPictureMode == true
                if (!isPip && !userSettings.backgroundPlayback.value) {
                    service?.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Auto-hide controls timer (4s) - pauses while user is interacting or dragging seekbar
    LaunchedEffect(isControlsVisible, isPlaying, isScreenLocked, isDraggingSlider) {
        if (isControlsVisible && isPlaying && !isScreenLocked && !isDraggingSlider) {
            delay(4000)
            isControlsVisible = false
        }
    }

    // Auto-dismiss gesture feedback HUD
    LaunchedEffect(gestureOverlayText) {
        if (gestureOverlayText != null) {
            delay(1200)
            gestureOverlayText = null
            gestureOverlayIcon = null
            gestureOverlayProgress = -1f
        }
    }

    val isPipActive = activity?.isInPictureInPictureMode == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fullscreen_video_player_root")
    ) {
        // 1. AndroidX Media3 Video Player Canvas
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = service?.getPlayer()
                    useController = false
                    this.resizeMode = resizeMode
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                val currentPlayer = service?.getPlayer()
                if (playerView.player != currentPlayer) {
                    playerView.player = currentPlayer
                }
                if (playerView.resizeMode != resizeMode) {
                    playerView.resizeMode = resizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // If in PiP mode, hide all controls for pure floating video
        if (!isPipActive) {

            // 2. Gesture Detector Layer (Left: Brightness, Right: Volume, Horizontal: Scrubbing, Double Tap: 10s Seek)
            if (!isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    val isRightHalf = offset.x > size.width / 2
                                    if (isRightHalf) {
                                        service?.seekForward(10000L)
                                        gestureOverlayIcon = Icons.Filled.Forward10
                                        gestureOverlayText = "+10s"
                                    } else {
                                        service?.seekBackward(10000L)
                                        gestureOverlayIcon = Icons.Filled.Replay10
                                        gestureOverlayText = "-10s"
                                    }
                                    gestureOverlayProgress = -1f
                                    isControlsVisible = true
                                },
                                onTap = {
                                    isControlsVisible = !isControlsVisible
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val startX = down.position.x
                                val startY = down.position.y
                                val isLeftHalf = startX < size.width / 2
                                val initialVolume = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val initialBrightness = activity?.window?.attributes?.screenBrightness.let { b ->
                                    if (b == null || b < 0f) 0.5f else b
                                }
                                var dragAxis: Int? = null // 1: Vertical, 2: Horizontal
                                var scrubTargetMs = currentPositionMs

                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    val diffX = change.position.x - startX
                                    val diffY = startY - change.position.y // Up is positive

                                    if (dragAxis == null) {
                                        if (kotlin.math.abs(diffX) > 24f && kotlin.math.abs(diffX) > kotlin.math.abs(diffY)) {
                                            dragAxis = 2 // Horizontal scrub
                                        } else if (kotlin.math.abs(diffY) > 24f) {
                                            dragAxis = 1 // Vertical volume / brightness
                                        }
                                    }

                                    if (dragAxis == 1) {
                                        change.consume()
                                        val fractionDelta = diffY / (size.height * 0.75f)
                                        if (isLeftHalf) {
                                            // Brightness Control
                                            val newBrightness = (initialBrightness + fractionDelta).coerceIn(0.01f, 1f)
                                            activity?.window?.attributes = activity?.window?.attributes?.apply {
                                                screenBrightness = newBrightness
                                            }
                                            gestureOverlayIcon = Icons.Filled.BrightnessMedium
                                            gestureOverlayText = "Brightness ${(newBrightness * 100).toInt()}%"
                                            gestureOverlayProgress = newBrightness
                                        } else {
                                            // Volume Control
                                            val volumeDelta = (fractionDelta * maxVolume).toInt()
                                            val targetVolume = (initialVolume + volumeDelta).coerceIn(0, maxVolume)
                                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0)
                                            val currentVolFrac = targetVolume.toFloat() / maxVolume.toFloat()
                                            gestureOverlayIcon = if (targetVolume == 0) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp
                                            gestureOverlayText = "Volume ${(currentVolFrac * 100).toInt()}%"
                                            gestureOverlayProgress = currentVolFrac
                                        }
                                    } else if (dragAxis == 2 && totalDurationMs > 0) {
                                        change.consume()
                                        val scrubDeltaMs = (diffX / size.width.toFloat() * 120_000L).toLong() // +/- 2 minutes range
                                        scrubTargetMs = (currentPositionMs + scrubDeltaMs).coerceIn(0L, totalDurationMs)
                                        val sign = if (scrubDeltaMs >= 0) "+" else ""
                                        val deltaSeconds = kotlin.math.abs(scrubDeltaMs / 1000)
                                        gestureOverlayIcon = if (scrubDeltaMs >= 0) Icons.Filled.Forward10 else Icons.Filled.Replay10
                                        gestureOverlayText = "$sign${deltaSeconds}s (${formatDurationMs(scrubTargetMs)})"
                                        gestureOverlayProgress = scrubTargetMs.toFloat() / totalDurationMs.toFloat()
                                    }
                                } while (event.changes.any { it.pressed })

                                if (dragAxis == 2 && totalDurationMs > 0) {
                                    service?.seekTo(scrubTargetMs)
                                }
                            }
                        }
                )
            }

            // 3. Central HUD Feedback Overlay (Volume, Brightness, Scrub Seek, Orientation)
            AnimatedVisibility(
                visible = gestureOverlayText != null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gestureOverlayIcon?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        gestureOverlayText?.let { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        if (gestureOverlayProgress >= 0f) {
                            LinearProgressIndicator(
                                progress = { gestureOverlayProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(130.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = ElegantLavender,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }

            // 4. Buffering Spinner
            if (isBuffering) {
                Box(
                    modifier = Modifier.align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = ElegantLavender,
                        modifier = Modifier.size(52.dp),
                        strokeWidth = 3.5.dp
                    )
                }
            }

            // 5. Smart Resume Position Prompt Chip
            AnimatedVisibility(
                visible = resumePromptMs != null && !isScreenLocked,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color.Black.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.6f)),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Resume from ${formatDurationMs(resumePromptMs ?: 0L)}?",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ElegantLavender,
                            modifier = Modifier.clickable {
                                resumePromptMs?.let { pos ->
                                    service?.seekTo(pos)
                                }
                                resumePromptMs = null
                            }
                        ) {
                            Text(
                                "Resume",
                                color = Color.Black,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { resumePromptMs = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = ElegantTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 6. Floating Unlock Button (When Screen is Locked)
            if (isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElegantLavender),
                        modifier = Modifier.clickable {
                            isScreenLocked = false
                            isControlsVisible = true
                            gestureOverlayIcon = Icons.Filled.LockOpen
                            gestureOverlayText = "Screen Unlocked"
                            gestureOverlayProgress = -1f
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Unlock", tint = ElegantLavender, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            // 7. Full Modern Controls Overlay (Top Bar, Center Play/Skip, Bottom Seekbar & Actions)
            AnimatedVisibility(
                visible = isControlsVisible && !isScreenLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {

                    // Top Scrim & Navigation Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Back / Close Button
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Video Title and Details
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.folderName} • ${if (totalDurationMs > 0) formatDurationMs(totalDurationMs) else "Playing"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextSecondary
                                )
                            }

                            // Subtitles Button
                            IconButton(onClick = { showSubtitleSheet = true }) {
                                Icon(Icons.Filled.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                            }

                            // Audio Tracks Button
                            IconButton(onClick = { showAudioTrackSheet = true }) {
                                Icon(Icons.Filled.Audiotrack, contentDescription = "Audio Tracks", tint = Color.White)
                            }

                            // Aspect Ratio Button
                            IconButton(
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                    val modeName = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Crop & Zoom"
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch (16:9)"
                                        else -> "Fit to Screen"
                                    }
                                    gestureOverlayIcon = Icons.Filled.AspectRatio
                                    gestureOverlayText = modeName
                                    gestureOverlayProgress = -1f
                                }
                            ) {
                                Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                            }

                            // Rotation Switcher (Auto, Landscape, Portrait)
                            IconButton(
                                onClick = {
                                    orientationMode = (orientationMode + 1) % 3
                                    when (orientationMode) {
                                        1 -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                            gestureOverlayText = "Landscape"
                                        }
                                        2 -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            gestureOverlayText = "Portrait"
                                        }
                                        else -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
                                            gestureOverlayText = "Auto-Rotate"
                                        }
                                    }
                                    gestureOverlayIcon = Icons.Filled.ScreenRotation
                                    gestureOverlayProgress = -1f
                                }
                            ) {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = "Rotate", tint = Color.White)
                            }

                            // Picture in Picture (PiP)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                IconButton(
                                    onClick = {
                                        try {
                                            val params = PictureInPictureParams.Builder()
                                                .setAspectRatio(Rational(16, 9))
                                                .build()
                                            activity?.enterPictureInPictureMode(params)
                                        } catch (_: Exception) {
                                            activity?.enterPictureInPictureMode()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.PictureInPicture, contentDescription = "PiP", tint = Color.White)
                                }
                            }

                            // More Menu
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = Color.White)
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    modifier = Modifier.background(ElegantDarkSurface)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Playback Speed (${playbackSpeed}x)", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null, tint = ElegantLavender) },
                                        onClick = {
                                            showMoreMenu = false
                                            showSpeedSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sleep Timer", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = ElegantLavender) },
                                        onClick = {
                                            showMoreMenu = false
                                            showSleepTimerSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Video Details", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null, tint = ElegantLavender) },
                                        onClick = {
                                            showMoreMenu = false
                                            showInfoSheet = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Center Primary Transport Controls (Rewind 10s, Play/Pause, Forward 10s)
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Skip Previous Video
                        IconButton(
                            onClick = { service?.skipToPrevious() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous Video", tint = Color.White, modifier = Modifier.size(32.dp))
                        }

                        // Rewind 10s
                        IconButton(
                            onClick = {
                                service?.seekBackward(10000L)
                                gestureOverlayIcon = Icons.Filled.Replay10
                                gestureOverlayText = "-10s"
                                gestureOverlayProgress = -1f
                            },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        // Giant Glowing Play / Pause
                        Surface(
                            shape = CircleShape,
                            color = ElegantLavender,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(70.dp)
                                .clickable {
                                    if (isPlaying) service?.pause() else service?.resume()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.Black,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        // Forward 10s
                        IconButton(
                            onClick = {
                                service?.seekForward(10000L)
                                gestureOverlayIcon = Icons.Filled.Forward10
                                gestureOverlayText = "+10s"
                                gestureOverlayProgress = -1f
                            },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        // Skip Next Video
                        IconButton(
                            onClick = { service?.skipToNext() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next Video", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }

                    // Bottom Scrim & Control Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        // Progress Slider with Live Finger Tracking and Buffer Indicator
                        val sliderPos = if (totalDurationMs > 0) {
                            (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        val bufferedPos = if (totalDurationMs > 0) {
                            (bufferedPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        val effectiveFraction = if (isDraggingSlider) draggedSliderFraction else sliderPos
                        val effectivePositionMs = if (isDraggingSlider) (draggedSliderFraction * totalDurationMs).toLong() else currentPositionMs

                        // Custom Progress Slider Stack (Buffered + Active) with comfortable 48dp touch target
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            // Secondary buffer indicator
                            LinearProgressIndicator(
                                progress = { bufferedPos },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color.White.copy(alpha = 0.35f),
                                trackColor = Color.White.copy(alpha = 0.15f)
                            )

                            Slider(
                                value = effectiveFraction,
                                onValueChange = { frac ->
                                    isDraggingSlider = true
                                    draggedSliderFraction = frac
                                    val targetMs = (frac * totalDurationMs).toLong()
                                    gestureOverlayIcon = if (frac >= sliderPos) Icons.Filled.Forward10 else Icons.Filled.Replay10
                                    gestureOverlayText = "${formatDurationMs(targetMs)} / ${formatDurationMs(totalDurationMs)}"
                                    gestureOverlayProgress = frac
                                },
                                onValueChangeFinished = {
                                    val targetMs = (draggedSliderFraction * totalDurationMs).toLong()
                                    service?.seekTo(targetMs)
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

                        // Time stamps & Secondary Actions Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Current Position & Duration (Toggleable Remaining Time)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                            ) {
                                Text(
                                    text = formatDurationMs(effectivePositionMs),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = " / ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextMuted,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = if (showRemainingTime && totalDurationMs > 0) {
                                        "-${formatDurationMs((totalDurationMs - effectivePositionMs).coerceAtLeast(0L))}"
                                    } else {
                                        formatDurationMs(totalDurationMs)
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (showRemainingTime) ElegantLavender else ElegantTextSecondary,
                                    fontSize = 13.sp
                                )
                            }

                            // Secondary Bottom Controls
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Mute / Unmute Quick Toggle
                                IconButton(onClick = { service?.toggleMute() }) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                        contentDescription = "Mute",
                                        tint = if (isMuted) ElegantLavender else Color.White
                                    )
                                }

                                 // Favorite Toggle
                                IconButton(
                                    onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            val db = AppDatabase.getDatabase(context)
                                            val downloadId = track.id.removePrefix("history_").toLongOrNull()
                                            if (downloadId != null) {
                                                db.downloadDao().toggleFavorite(downloadId)
                                                isFavorite = !isFavorite
                                                withContext(Dispatchers.Main) {
                                                    gestureOverlayIcon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                                                    gestureOverlayText = if (isFavorite) "Added to Favorites" else "Removed from Favorites"
                                                    gestureOverlayProgress = -1f
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFavorite) Color.Red else Color.White
                                    )
                                }

                                // Screenshot Capture
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val bmp = withContext(Dispatchers.IO) {
                                                captureVideoFrame(context, track, currentPositionMs)
                                            }
                                            if (bmp != null) {
                                                val uri = withContext(Dispatchers.IO) {
                                                    saveBitmapToGallery(context, bmp, track.title)
                                                }
                                                gestureOverlayIcon = Icons.Filled.CameraAlt
                                                gestureOverlayText = if (uri != null) "Screenshot Saved!" else "Capture Failed"
                                                gestureOverlayProgress = -1f
                                            } else {
                                                gestureOverlayIcon = Icons.Filled.CameraAlt
                                                gestureOverlayText = "Capture Unavailable"
                                                gestureOverlayProgress = -1f
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = "Screenshot", tint = Color.White)
                                }

                                // Playlist Drawer Toggle
                                IconButton(onClick = { showPlaylistSheet = true }) {
                                    Icon(Icons.Filled.QueueMusic, contentDescription = "Playlist", tint = Color.White)
                                }

                                // Share Video File
                                if (onShare != null) {
                                    IconButton(onClick = onShare) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share", tint = Color.White)
                                    }
                                }

                                // Screen Lock Button
                                IconButton(
                                    onClick = {
                                        isScreenLocked = true
                                        isControlsVisible = false
                                        gestureOverlayIcon = Icons.Filled.Lock
                                        gestureOverlayText = "Screen Locked"
                                        gestureOverlayProgress = -1f
                                    }
                                ) {
                                    Icon(Icons.Filled.LockOpen, contentDescription = "Lock Controls", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Sheets
    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playbackSpeed,
            onSelectSpeed = { speed -> service?.setPlaybackSpeed(speed) },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showSubtitleSheet) {
        val player = service?.getPlayer()
        val detectedLanguages = remember(player) {
            val list = mutableListOf<String>()
            val tracks = player?.currentTracks
            if (tracks != null) {
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            val format = group.getTrackFormat(i)
                            val lang = format.language ?: format.label ?: "Track ${i + 1}"
                            if (!list.contains(lang)) list.add(lang)
                        }
                    }
                }
            }
            list
        }

        SubtitleSelectionSheet(
            isSubtitlesEnabled = true,
            availableLanguages = detectedLanguages,
            currentLanguage = null,
            onToggleSubtitles = { enabled -> service?.setSubtitlesEnabled(enabled) },
            onSelectLanguage = { lang -> service?.selectSubtitleLanguage(lang) },
            onPickExternalSubtitle = {
                subtitleFilePicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showSubtitleSheet = false }
        )
    }

    if (showAudioTrackSheet) {
        val player = service?.getPlayer()
        val detectedAudioTracks = remember(player) {
            val list = mutableListOf<String>()
            val tracks = player?.currentTracks
            if (tracks != null) {
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val format = group.getTrackFormat(i)
                            val label = format.label ?: format.language ?: "Audio Track ${list.size + 1}"
                            val channels = if (format.channelCount > 2) "5.1 Surround" else "Stereo"
                            list.add("$label ($channels)")
                        }
                    }
                }
            }
            list
        }

        AudioTrackSelectionSheet(
            audioTracks = detectedAudioTracks,
            currentTrackIndex = 0,
            onSelectTrack = { index, name ->
                service?.selectAudioLanguage(name)
            },
            onDismiss = { showAudioTrackSheet = false }
        )
    }

    if (showPlaylistSheet) {
        val effectivePlaylist = if (playlist.isNotEmpty()) playlist else listOf(track)
        VideoPlaylistSheet(
            playlist = effectivePlaylist,
            currentTrackId = track.id,
            onPlayTrack = { selected ->
                service?.playTrack(selected, effectivePlaylist)
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }

    if (showInfoSheet) {
        VideoDetailsSheet(
            track = track,
            durationMs = totalDurationMs,
            onDismiss = { showInfoSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            currentRemainingMinutes = sleepTimerMinutes,
            onSetTimer = { mins -> service?.setSleepTimer(mins) },
            onDismiss = { showSleepTimerSheet = false }
        )
    }
}

/**
 * Capture video frame bitmap at positionMs using MediaMetadataRetriever
 */
private fun captureVideoFrame(context: Context, track: MediaTrack, positionMs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        val file = if (track.filePath != null) File(track.filePath) else null
        if (file != null && file.exists() && file.length() >= 32L) {
            java.io.FileInputStream(file).use { fis ->
                retriever.setDataSource(fis.fd, 0L, file.length())
            }
        } else {
            retriever.setDataSource(context, track.mediaUri)
        }
        val timeUs = positionMs.coerceAtLeast(0L) * 1000L
        val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        bitmap
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {}
    }
}

/**
 * Saves bitmap screenshot to device Gallery with Android scoped storage
 */
private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Uri? {
    return try {
        val cleanTitle = title.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val filename = "Snap_${cleanTitle}_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SmartDownloader")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    } catch (_: Exception) {
        null
    }
}
