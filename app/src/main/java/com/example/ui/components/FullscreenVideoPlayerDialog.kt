package com.example.ui.components

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Rational
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.media.AudioEffectsController
import com.example.media.MediaTrack
import com.example.service.MediaPlaybackService
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Flagship Full-Screen Video Player (MX Player Pro / VLC / YouTube Studio Experience)
 * - Edge-to-edge OLED canvas with display-cutout safe controls
 * - Gestures: Left swipe (Brightness), Right swipe (Volume + 200% Boost), Horizontal swipe (Frame-accurate seek),
 *   Double-tap left/right (Cumulative -10s/+10s seek ripple), Long-press hold (2.0x Fast Forward), Pinch-to-zoom & pan
 * - Real TrackSelectionOverride audio & subtitle track switching + external .srt/.vtt/.ass loader
 * - A-B Repeat Loop with live markers drawn right on the seek timeline
 * - Studio 5-band Equalizer & +200% Volume Boost FX dialog
 * - Video Aspect-Ratio-Aware Picture-in-Picture (supports both 16:9 landscape & 9:16 portrait videos)
 * - Live Codec/Resolution/FPS/Bitrate info sheet, Screenshot to Gallery, Resume chip, Sleep Timer, Screen Lock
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
    val service by MediaPlaybackService.serviceInstance.collectAsStateWithLifecycle()
    val livePlayer by MediaPlaybackService.playerInstance.collectAsStateWithLifecycle()
    val playbackError by MediaPlaybackService.playbackError.collectAsStateWithLifecycle()
    val userSettings = remember { UserSettings(context) }

    // Live Media3 Service State
    val isPlaying by MediaPlaybackService.isPlayingState.collectAsStateWithLifecycle()
    val isBuffering by MediaPlaybackService.isBufferingState.collectAsStateWithLifecycle()
    val currentPositionMs by MediaPlaybackService.currentPositionMs.collectAsStateWithLifecycle()
    val totalDurationMs by MediaPlaybackService.durationMs.collectAsStateWithLifecycle()
    val bufferedPositionMs by MediaPlaybackService.bufferedPositionMs.collectAsStateWithLifecycle()
    val playbackSpeed by MediaPlaybackService.playbackSpeed.collectAsStateWithLifecycle()
    val isMuted by MediaPlaybackService.isMuted.collectAsStateWithLifecycle()
    val playlist by MediaPlaybackService.playlistState.collectAsStateWithLifecycle()
    val sleepTimerMinutes by MediaPlaybackService.sleepTimerRemainingMinutes.collectAsStateWithLifecycle()
    val subtitlesEnabled by MediaPlaybackService.subtitlesEnabled.collectAsStateWithLifecycle()
    val availableAudioTracks by MediaPlaybackService.availableAudioTracks.collectAsStateWithLifecycle()
    val availableSubtitleTracks by MediaPlaybackService.availableSubtitleTracks.collectAsStateWithLifecycle()
    val videoAspectRatio by MediaPlaybackService.videoAspectRatio.collectAsStateWithLifecycle()
    val streamMetadata by MediaPlaybackService.streamMetadata.collectAsStateWithLifecycle()
    val abLoopStartMs by MediaPlaybackService.abLoopStartMs.collectAsStateWithLifecycle()
    val abLoopEndMs by MediaPlaybackService.abLoopEndMs.collectAsStateWithLifecycle()
    val bgAudioEnabled by userSettings.backgroundPlayback.collectAsStateWithLifecycle()

    // Updated refs for gesture handlers so callbacks never read stale values
    val latestPositionMs by rememberUpdatedState(currentPositionMs)
    val latestDurationMs by rememberUpdatedState(totalDurationMs)
    val latestSpeed by rememberUpdatedState(playbackSpeed)

    // UI Controls & Modes
    var isControlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var orientationMode by remember { mutableIntStateOf(0) } // 0: Auto, 1: Landscape, 2: Portrait
    var isFavorite by remember { mutableStateOf(false) }

    // Pinch-to-Zoom & Pan
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }

    // Long-press 2.0x Hold State
    var isSpeedHoldActive by remember { mutableStateOf(false) }
    var speedBeforeHold by remember { mutableFloatStateOf(1.0f) }

    // Cumulative Double-Tap Seek Ripples
    var doubleTapForwardActive by remember { mutableStateOf(false) }
    var doubleTapForwardSec by remember { mutableIntStateOf(0) }
    var doubleTapBackwardActive by remember { mutableStateOf(false) }
    var doubleTapBackwardSec by remember { mutableIntStateOf(0) }

    // Vertical Brightness / Volume Edge HUDs
    var brightnessHudVisible by remember { mutableStateOf(false) }
    var brightnessHudValue by remember { mutableFloatStateOf(0.5f) }
    var volumeHudVisible by remember { mutableStateOf(false) }
    var volumeHudPercent by remember { mutableIntStateOf(50) } // 0..200%

    // Center Status / Action HUD
    var centerHudText by remember { mutableStateOf<String?>(null) }
    var centerHudIcon by remember { mutableStateOf<ImageVector?>(null) }
    var centerHudProgress by remember { mutableFloatStateOf(-1f) }

    // Bottom Sheets & Dialogs
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioTrackSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showAbLoopSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    // Resume position prompt
    var resumePromptMs by remember { mutableStateOf<Long?>(null) }
    var resumeCheckedForKey by remember { mutableStateOf<String?>(null) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var draggedSliderFraction by remember { mutableFloatStateOf(0f) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

    fun showHud(icon: ImageVector, text: String, progress: Float = -1f) {
        centerHudIcon = icon
        centerHudText = text
        centerHudProgress = progress
    }

    // Back gesture handling
    BackHandler(enabled = true) {
        when {
            isScreenLocked -> isScreenLocked = false
            isSpeedHoldActive -> {
                isSpeedHoldActive = false
                service?.setPlaybackSpeed(speedBeforeHold)
            }
            else -> onDismiss()
        }
    }

    // External Subtitle File Picker (.srt, .vtt, .ass)
    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            service?.attachExternalSubtitle(uri)
            showHud(Icons.Filled.Subtitles, "Subtitle Loaded")
        }
    }

    // Load Favorite status from Room
    LaunchedEffect(track.id) {
        withContext(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(context)
            val downloadId = track.id.removePrefix("history_").toLongOrNull()
            isFavorite = if (downloadId != null) {
                db.downloadDao().getDownloadByIdOnce(downloadId)?.isFavorite == true
            } else false
        }
    }

    // Refresh track lists when dialog opens
    LaunchedEffect(track.id) {
        zoomScale = 1f
        panOffsetX = 0f
        panOffsetY = 0f
        service?.refreshTrackLists()
    }

    // Smart Resume detection once duration is known
    LaunchedEffect(track.filePath, track.id, totalDurationMs) {
        val key = track.filePath ?: track.id
        if (resumeCheckedForKey == key) return@LaunchedEffect
        val saved = userSettings.getVideoPlaybackPosition(key)
        if (saved > 5000L && totalDurationMs > 15000L && saved < totalDurationMs - 8000L) {
            resumePromptMs = saved
            resumeCheckedForKey = key
        } else if (totalDurationMs > 0L) {
            resumeCheckedForKey = key
        }
    }

    // Auto-save watch position every tick while playing
    LaunchedEffect(isPlaying, currentPositionMs) {
        if (isPlaying && currentPositionMs > 2000L) {
            val key = track.filePath ?: track.id
            userSettings.saveVideoPlaybackPosition(key, currentPositionMs)
        }
    }

    // Auto-dismiss timers
    LaunchedEffect(resumePromptMs) {
        if (resumePromptMs != null) {
            delay(7500)
            resumePromptMs = null
        }
    }
    LaunchedEffect(centerHudText) {
        if (centerHudText != null) {
            delay(1100)
            centerHudText = null
            centerHudIcon = null
            centerHudProgress = -1f
        }
    }
    LaunchedEffect(doubleTapForwardSec) {
        if (doubleTapForwardSec > 0) {
            delay(750)
            doubleTapForwardActive = false
            doubleTapForwardSec = 0
        }
    }
    LaunchedEffect(doubleTapBackwardSec) {
        if (doubleTapBackwardSec > 0) {
            delay(750)
            doubleTapBackwardActive = false
            doubleTapBackwardSec = 0
        }
    }
    LaunchedEffect(brightnessHudVisible, brightnessHudValue) {
        if (brightnessHudVisible) {
            delay(950)
            brightnessHudVisible = false
        }
    }
    LaunchedEffect(volumeHudVisible, volumeHudPercent) {
        if (volumeHudVisible) {
            delay(950)
            volumeHudVisible = false
        }
    }

    // Auto-hide controls after 4s while playing
    LaunchedEffect(isControlsVisible, isPlaying, isScreenLocked, isDraggingSlider, showMoreMenu) {
        if (isControlsVisible && isPlaying && !isScreenLocked && !isDraggingSlider && !showMoreMenu) {
            delay(4000)
            isControlsVisible = false
        }
    }

    // Immersive window & keep screen on
    DisposableEffect(activity) {
        val window = activity?.window
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        onDispose {
            if (isSpeedHoldActive) {
                service?.setPlaybackSpeed(speedBeforeHold)
            }
            val win = activity?.window
            if (win != null) {
                val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Pause video on app stop unless PiP or Background Play is active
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

    val isPipActive = activity?.isInPictureInPictureMode == true

    val aspectLabel = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Crop"
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
        else -> "Fit"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fullscreen_video_player_root")
    ) {
        // 1. Edge-to-Edge TextureView-backed Video Canvas (renders cleanly inside Compose zoom/pan layers)
        AndroidView(
            factory = { ctx ->
                val inflated = LayoutInflater.from(ctx).inflate(R.layout.view_player_texture, null, false) as PlayerView
                inflated.apply {
                    player = livePlayer ?: service?.getPlayer()
                    useController = false
                    this.resizeMode = resizeMode
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                val currentPlayer = livePlayer ?: service?.getPlayer()
                if (playerView.player !== currentPlayer) {
                    playerView.player = currentPlayer
                }
                if (playerView.resizeMode != resizeMode) {
                    playerView.resizeMode = resizeMode
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffsetX
                    translationY = panOffsetY
                }
        )

        if (!isPipActive) {
            // 2. Unified Pro Gesture Layer (Tap, Double-Tap Cumulative Seek, Long-Press 2x,
            //    Left Brightness Swipe, Right Volume/Boost Swipe, Horizontal Scrub, Pinch-to-Zoom)
            if (!isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    isControlsVisible = !isControlsVisible
                                },
                                onDoubleTap = { offset ->
                                    val isRightHalf = offset.x > size.width / 2f
                                    if (isRightHalf) {
                                        service?.seekForward(10_000L)
                                        doubleTapForwardSec += 10
                                        doubleTapForwardActive = true
                                    } else {
                                        service?.seekBackward(10_000L)
                                        doubleTapBackwardSec += 10
                                        doubleTapBackwardActive = true
                                    }
                                },
                                onLongPress = {
                                    speedBeforeHold = latestSpeed
                                    isSpeedHoldActive = true
                                    service?.setPlaybackSpeed(2.0f)
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val downEvent = awaitPointerEvent()
                                val firstChange = downEvent.changes.firstOrNull() ?: return@awaitEachGesture
                                val startX = firstChange.position.x
                                val startY = firstChange.position.y
                                val isLeftHalf = startX < size.width / 2f

                                val initialSysVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val initialBoostPct = ((service?.audioEffectsController?.loudnessGainMb?.value ?: 0).toFloat() /
                                    AudioEffectsController.MAX_LOUDNESS_GAIN_MB.toFloat() * 100f).toInt()
                                val initialCombinedVolPct = if (initialSysVol >= maxVolume) {
                                    100 + initialBoostPct
                                } else {
                                    (initialSysVol.toFloat() / maxVolume.toFloat() * 100f).toInt()
                                }
                                val initialBrightness = activity?.window?.attributes?.screenBrightness.let { b ->
                                    if (b == null || b < 0f) 0.5f else b
                                }
                                val basePositionMs = latestPositionMs
                                var dragAxis = 0 // 0: undetermined, 1: vertical, 2: horizontal, 3: pinch
                                var scrubTargetMs = basePositionMs

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.isEmpty()) break

                                    // Multi-touch Pinch-to-Zoom & Pan
                                    if (pressedChanges.size >= 2) {
                                        dragAxis = 3
                                        val zoomDelta = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val nextZoom = (zoomScale * zoomDelta).coerceIn(1f, 3f)
                                        zoomScale = nextZoom
                                        if (nextZoom > 1.05f) {
                                            val maxPanX = (size.width * (nextZoom - 1f)) / 2f
                                            val maxPanY = (size.height * (nextZoom - 1f)) / 2f
                                            panOffsetX = (panOffsetX + panDelta.x).coerceIn(-maxPanX, maxPanX)
                                            panOffsetY = (panOffsetY + panDelta.y).coerceIn(-maxPanY, maxPanY)
                                        } else {
                                            panOffsetX = 0f
                                            panOffsetY = 0f
                                        }
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }

                                    // If zoomed in and panning single finger
                                    val change = pressedChanges.first()
                                    if (zoomScale > 1.08f && dragAxis == 0) {
                                        val panDelta = event.calculatePan()
                                        if (abs(panDelta.x) > 4f || abs(panDelta.y) > 4f) {
                                            val maxPanX = (size.width * (zoomScale - 1f)) / 2f
                                            val maxPanY = (size.height * (zoomScale - 1f)) / 2f
                                            panOffsetX = (panOffsetX + panDelta.x).coerceIn(-maxPanX, maxPanX)
                                            panOffsetY = (panOffsetY + panDelta.y).coerceIn(-maxPanY, maxPanY)
                                            change.consume()
                                            continue
                                        }
                                    }

                                    if (isSpeedHoldActive) {
                                        continue
                                    }

                                    val diffX = change.position.x - startX
                                    val diffY = startY - change.position.y

                                    if (dragAxis == 0) {
                                        if (abs(diffX) > 28f && abs(diffX) > abs(diffY)) {
                                            dragAxis = 2
                                        } else if (abs(diffY) > 28f) {
                                            dragAxis = 1
                                        }
                                    }

                                    when (dragAxis) {
                                        1 -> {
                                            change.consume()
                                            val fracDelta = diffY / (size.height * 0.65f)
                                            if (isLeftHalf) {
                                                val newBrightness = (initialBrightness + fracDelta).coerceIn(0.01f, 1f)
                                                activity?.window?.attributes = activity.window.attributes.apply {
                                                    screenBrightness = newBrightness
                                                }
                                                brightnessHudValue = newBrightness
                                                brightnessHudVisible = true
                                            } else {
                                                val targetPct = (initialCombinedVolPct + (fracDelta * 200f).toInt()).coerceIn(0, 200)
                                                if (targetPct <= 100) {
                                                    val targetSys = kotlin.math.round((targetPct / 100f) * maxVolume).toInt().coerceIn(0, maxVolume)
                                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetSys, 0)
                                                    service?.audioEffectsController?.setLoudnessGainMb(0)
                                                } else {
                                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0)
                                                    val boostMb = (((targetPct - 100) / 100f) * AudioEffectsController.MAX_LOUDNESS_GAIN_MB).toInt()
                                                    service?.audioEffectsController?.setLoudnessGainMb(boostMb)
                                                }
                                                volumeHudPercent = targetPct
                                                volumeHudVisible = true
                                            }
                                        }
                                        2 -> {
                                            val dur = latestDurationMs
                                            if (dur > 0L) {
                                                change.consume()
                                                val scrubDeltaMs = (diffX / size.width.toFloat() * 120_000L).toLong()
                                                scrubTargetMs = (basePositionMs + scrubDeltaMs).coerceIn(0L, dur)
                                                val sign = if (scrubDeltaMs >= 0) "+" else "-"
                                                val deltaSec = abs(scrubDeltaMs / 1000L)
                                                showHud(
                                                    icon = if (scrubDeltaMs >= 0) Icons.Filled.Forward10 else Icons.Filled.Replay10,
                                                    text = "$sign${deltaSec}s  •  ${formatDurationMs(scrubTargetMs)}",
                                                    progress = scrubTargetMs.toFloat() / dur.toFloat()
                                                )
                                            }
                                        }
                                    }
                                }

                                // Release cleanup
                                if (isSpeedHoldActive) {
                                    isSpeedHoldActive = false
                                    service?.setPlaybackSpeed(speedBeforeHold)
                                }
                                if (dragAxis == 2 && latestDurationMs > 0L) {
                                    service?.seekTo(scrubTargetMs)
                                }
                            }
                        }
                )
            }

            // 3. Edge Vertical HUDs (Brightness on right, Volume/Boost on left — thumb never covers bar!)
            VerticalEdgeLevelHud(
                visible = brightnessHudVisible,
                icon = when {
                    brightnessHudValue < 0.3f -> Icons.Filled.BrightnessLow
                    brightnessHudValue < 0.7f -> Icons.Filled.BrightnessMedium
                    else -> Icons.Filled.BrightnessHigh
                },
                label = "${(brightnessHudValue * 100).toInt()}%",
                progress = brightnessHudValue,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
            )
            VerticalEdgeLevelHud(
                visible = volumeHudVisible,
                icon = if (volumeHudPercent == 0) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                label = "${volumeHudPercent}%",
                progress = (volumeHudPercent / 200f).coerceIn(0f, 1f),
                isBoosted = volumeHudPercent > 100,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
            )

            // 4. Double-Tap Ripple Seek Badges (Left / Right)
            DoubleTapSeekBadge(
                visible = doubleTapBackwardActive,
                isForward = false,
                seconds = doubleTapBackwardSec,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 42.dp)
            )
            DoubleTapSeekBadge(
                visible = doubleTapForwardActive,
                isForward = true,
                seconds = doubleTapForwardSec,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 42.dp)
            )

            // 5. Long-Press 2.0x Fast Forward Pill
            SpeedHoldIndicatorPill(
                visible = isSpeedHoldActive,
                speed = 2.0f,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
            )

            // 6. Pinch-to-Zoom Reset Pill
            ZoomResetPill(
                visible = zoomScale > 1.08f && !isScreenLocked,
                zoomScale = zoomScale,
                onReset = {
                    zoomScale = 1f
                    panOffsetX = 0f
                    panOffsetY = 0f
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
            )

            // 7. Center Status / Scrubbing HUD
            CenterPlayerHud(
                visible = centerHudText != null,
                icon = centerHudIcon,
                text = centerHudText,
                progress = centerHudProgress,
                modifier = Modifier.align(Alignment.Center)
            )

            // 8. Buffering Spinner
            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = ElegantLavender,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(54.dp),
                    strokeWidth = 3.5.dp
                )
            }

            // 8b. Playback Error Recovery Card (never leaves the user staring at a dead black screen!)
            val errorMessage = playbackError
            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = ElegantError,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "ভিডিও চালানো যায়নি",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ElegantLavender,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { service?.retryCurrentTrack() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "আবার চেষ্টা",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        FileUtils.openFile(context, track.filePath ?: track.mediaUri.toString(), MediaType.VIDEO)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "External Player",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 9. Smart Resume Prompt Chip
            AnimatedVisibility(
                visible = resumePromptMs != null && !isScreenLocked,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 160.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color.Black.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.65f)),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Resume at ${formatDurationMs(resumePromptMs ?: 0L)}?",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ElegantLavender,
                            modifier = Modifier.clickable {
                                resumePromptMs?.let { service?.seekTo(it) }
                                resumePromptMs = null
                            }
                        ) {
                            Text(
                                "Resume",
                                color = Color.Black,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(onClick = { resumePromptMs = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = ElegantTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 10. Floating Unlock Button (Screen Locked)
            if (isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(20.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ElegantLavender),
                        modifier = Modifier.clickable {
                            isScreenLocked = false
                            isControlsVisible = true
                            showHud(Icons.Filled.LockOpen, "Screen Unlocked")
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Unlock", tint = ElegantLavender, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            // 11. Cinematic Full Controls Overlay (Safe-Area Aware)
            AnimatedVisibility(
                visible = isControlsVisible && !isScreenLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {

                    // Top Gradient Bar (Clean 4-control layout — never overflows on portrait!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)
                                )
                            )
                            .displayCutoutPadding()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val metaLine = listOfNotNull(
                                streamMetadata.resolutionLabel.takeIf { it.isNotBlank() },
                                streamMetadata.videoCodec,
                                streamMetadata.fpsLabel,
                                track.folderName.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank {
                                if (totalDurationMs > 0) formatDurationMs(totalDurationMs) else "HD Video"
                            }
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElegantTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Picture-in-Picture (Aspect-Ratio-Aware for 16:9 & 9:16 videos!)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(
                                onClick = {
                                    try {
                                        val clampedRatio = videoAspectRatio.coerceIn(0.42f, 2.39f)
                                        val params = PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational((clampedRatio * 1000).toInt(), 1000))
                                            .apply {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                    setAutoEnterEnabled(true)
                                                }
                                            }
                                            .build()
                                        activity?.enterPictureInPictureMode(params)
                                    } catch (_: Exception) {
                                        try {
                                            activity?.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                                        } catch (_: Exception) {}
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.PictureInPicture, contentDescription = "PiP Mode", tint = Color.White)
                            }
                        }

                        // More Menu
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More Options", tint = Color.White)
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
                                    text = { Text("Equalizer & Volume Boost", color = Color.White) },
                                    leadingIcon = { Icon(Icons.Filled.Equalizer, contentDescription = null, tint = ElegantLavender) },
                                    onClick = {
                                        showMoreMenu = false
                                        showEqualizerDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("A–B Repeat Loop", color = Color.White) },
                                    leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null, tint = AccentCyan) },
                                    onClick = {
                                        showMoreMenu = false
                                        showAbLoopSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (sleepTimerMinutes > 0) "Sleep Timer (${sleepTimerMinutes}m)" else "Sleep Timer",
                                            color = Color.White
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = if (sleepTimerMinutes > 0) ElegantSuccess else ElegantLavender) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSleepTimerSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Media Technical Info", color = Color.White) },
                                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null, tint = ElegantLavender) },
                                    onClick = {
                                        showMoreMenu = false
                                        showInfoSheet = true
                                    }
                                )
                            }
                        }
                    }

                    // Center Primary Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { service?.skipToPrevious() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
                        }

                        IconButton(
                            onClick = {
                                service?.seekBackward(10_000L)
                                doubleTapBackwardSec += 10
                                doubleTapBackwardActive = true
                            },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        Surface(
                            shape = CircleShape,
                            color = ElegantLavender,
                            shadowElevation = 10.dp,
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

                        IconButton(
                            onClick = {
                                service?.seekForward(10_000L)
                                doubleTapForwardSec += 10
                                doubleTapForwardActive = true
                            },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        IconButton(
                            onClick = { service?.skipToNext() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }

                    // Bottom Gradient 3-Tier Pro Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))
                                )
                            )
                            .displayCutoutPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Tier 1: Custom Seekbar with Buffered Track & A-B Loop Highlight Markers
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
                            // Track base + buffered bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bufferedPos)
                                        .height(4.dp)
                                        .background(Color.White.copy(alpha = 0.35f))
                                )
                                // A-B Loop Range Highlight
                                if (totalDurationMs > 0 && abLoopStartMs != null && abLoopEndMs != null) {
                                    val startFrac = (abLoopStartMs!!.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val endFrac = (abLoopEndMs!!.toFloat() / totalDurationMs.toFloat()).coerceIn(startFrac, 1f)
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        if (startFrac > 0f) Spacer(modifier = Modifier.weight(startFrac))
                                        Box(
                                            modifier = Modifier
                                                .weight((endFrac - startFrac).coerceAtLeast(0.01f))
                                                .height(4.dp)
                                                .background(AccentCyan)
                                        )
                                        if (1f - endFrac > 0f) Spacer(modifier = Modifier.weight((1f - endFrac).coerceAtLeast(0.001f)))
                                    }
                                }
                            }

                            Slider(
                                value = effectiveFraction,
                                onValueChange = { frac ->
                                    isDraggingSlider = true
                                    draggedSliderFraction = frac
                                    val targetMs = (frac * totalDurationMs).toLong()
                                    showHud(
                                        icon = if (frac >= sliderPos) Icons.Filled.Forward10 else Icons.Filled.Replay10,
                                        text = "${formatDurationMs(targetMs)} / ${formatDurationMs(totalDurationMs)}",
                                        progress = frac
                                    )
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

                        // Tier 2: Timestamp & Live Status Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (sleepTimerMinutes > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ElegantSuccess.copy(alpha = 0.2f),
                                        modifier = Modifier.clickable { showSleepTimerSheet = true }
                                    ) {
                                        Text(
                                            text = "${sleepTimerMinutes}m",
                                            color = ElegantSuccess,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (abs(playbackSpeed - 1f) > 0.03f) ElegantLavender.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f),
                                    modifier = Modifier.clickable { showSpeedSheet = true }
                                ) {
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1.0x" else String.format(Locale.US, "%.2gx", playbackSpeed),
                                        color = if (abs(playbackSpeed - 1f) > 0.03f) ElegantLavender else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.1f),
                                    modifier = Modifier.clickable {
                                        resizeMode = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                        val modeName = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Crop & Zoom"
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch Fill"
                                            else -> "Fit to Screen"
                                        }
                                        showHud(Icons.Filled.AspectRatio, modeName)
                                    }
                                ) {
                                    Text(
                                        text = aspectLabel,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Tier 3: Scrollable Pro Quick-Controls Dock (never cramped on any phone!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerActionChip(
                                icon = Icons.Filled.LockOpen,
                                label = "Lock",
                                onClick = {
                                    isScreenLocked = true
                                    isControlsVisible = false
                                    showHud(Icons.Filled.Lock, "Screen Locked")
                                }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.ScreenRotation,
                                label = when (orientationMode) {
                                    1 -> "Landscape"
                                    2 -> "Portrait"
                                    else -> "Rotate"
                                },
                                isActive = orientationMode != 0,
                                onClick = {
                                    orientationMode = (orientationMode + 1) % 3
                                    when (orientationMode) {
                                        1 -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                            showHud(Icons.Filled.ScreenRotation, "Landscape Locked")
                                        }
                                        2 -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            showHud(Icons.Filled.ScreenRotation, "Portrait Locked")
                                        }
                                        else -> {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
                                            showHud(Icons.Filled.ScreenRotation, "Auto-Rotate")
                                        }
                                    }
                                }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.Subtitles,
                                label = "Subtitles",
                                isActive = subtitlesEnabled && availableSubtitleTracks.any { it.isSelected },
                                onClick = { showSubtitleSheet = true }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.Audiotrack,
                                label = "Audio",
                                isActive = availableAudioTracks.size > 1,
                                onClick = { showAudioTrackSheet = true }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.Equalizer,
                                label = "EQ / Boost",
                                onClick = { showEqualizerDialog = true }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.Repeat,
                                label = if (abLoopStartMs != null && abLoopEndMs != null) "A–B On" else "A–B",
                                isActive = abLoopStartMs != null,
                                activeColor = AccentCyan,
                                onClick = { showAbLoopSheet = true }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.Headphones,
                                label = "BG Play",
                                isActive = bgAudioEnabled,
                                activeColor = ElegantSuccess,
                                onClick = {
                                    val next = !bgAudioEnabled
                                    userSettings.setBackgroundPlayback(next)
                                    showHud(
                                        Icons.Filled.Headphones,
                                        if (next) "Background Audio ON" else "Background Audio OFF"
                                    )
                                }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.CameraAlt,
                                label = "Snap",
                                onClick = {
                                    scope.launch {
                                        val bmp = withContext(Dispatchers.IO) {
                                            captureVideoFrame(context, track, currentPositionMs)
                                        }
                                        if (bmp != null) {
                                            val uri = withContext(Dispatchers.IO) {
                                                saveBitmapToGallery(context, bmp, track.title)
                                            }
                                            showHud(
                                                Icons.Filled.CameraAlt,
                                                if (uri != null) "Snapshot Saved!" else "Save Failed"
                                            )
                                        } else {
                                            showHud(Icons.Filled.CameraAlt, "Snap Unavailable")
                                        }
                                    }
                                }
                            )
                            PlayerActionChip(
                                icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                label = if (isMuted) "Muted" else "Mute",
                                isActive = isMuted,
                                onClick = { service?.toggleMute() }
                            )
                            PlayerActionChip(
                                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                label = if (isFavorite) "Saved" else "Favorite",
                                isActive = isFavorite,
                                activeColor = Color(0xFFFB7185),
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val db = AppDatabase.getDatabase(context)
                                        val downloadId = track.id.removePrefix("history_").toLongOrNull()
                                        if (downloadId != null) {
                                            db.downloadDao().toggleFavorite(downloadId)
                                            isFavorite = !isFavorite
                                            withContext(Dispatchers.Main) {
                                                showHud(
                                                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                    if (isFavorite) "Added to Favorites" else "Removed"
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            PlayerActionChip(
                                icon = Icons.Filled.QueueMusic,
                                label = "Queue (${if (playlist.isNotEmpty()) playlist.size else 1})",
                                onClick = { showPlaylistSheet = true }
                            )
                            if (onShare != null) {
                                PlayerActionChip(
                                    icon = Icons.Filled.Share,
                                    label = "Share",
                                    onClick = onShare
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Sheets & Dialogs
    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playbackSpeed,
            onSelectSpeed = { service?.setPlaybackSpeed(it) },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showSubtitleSheet) {
        SubtitleSelectionSheet(
            isSubtitlesEnabled = subtitlesEnabled,
            subtitleTracks = availableSubtitleTracks,
            onSelectTrack = { service?.selectSubtitleTrack(it) },
            onPickExternalSubtitle = { subtitleFilePicker.launch(arrayOf("*/*")) },
            onDismiss = { showSubtitleSheet = false }
        )
    }

    if (showAudioTrackSheet) {
        AudioTrackSelectionSheet(
            audioTracks = availableAudioTracks,
            onSelectTrack = { service?.selectAudioTrack(it) },
            onDismiss = { showAudioTrackSheet = false }
        )
    }

    if (showPlaylistSheet) {
        val effectivePlaylist = if (playlist.isNotEmpty()) playlist else listOf(track)
        VideoPlaylistSheet(
            playlist = effectivePlaylist,
            currentTrackId = track.id,
            onPlayTrack = { selected -> service?.playTrack(selected, effectivePlaylist) },
            onDismiss = { showPlaylistSheet = false }
        )
    }

    if (showInfoSheet) {
        VideoDetailsSheet(
            track = track,
            durationMs = totalDurationMs,
            streamMetadata = streamMetadata,
            onDismiss = { showInfoSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            currentRemainingMinutes = sleepTimerMinutes,
            onSetTimer = { service?.setSleepTimer(it) },
            onDismiss = { showSleepTimerSheet = false }
        )
    }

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

    val activeService = service
    if (showEqualizerDialog && activeService != null) {
        SoundEqualizerDialog(
            audioEffects = activeService.audioEffectsController,
            onDismiss = { showEqualizerDialog = false }
        )
    }
}

private fun captureVideoFrame(context: Context, track: MediaTrack, positionMs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        val file = track.filePath?.let { File(it) }
        if (file != null && file.exists() && file.length() >= 32L) {
            java.io.FileInputStream(file).use { fis ->
                retriever.setDataSource(fis.fd, 0L, file.length())
            }
        } else {
            retriever.setDataSource(context, track.mediaUri)
        }
        val timeUs = positionMs.coerceAtLeast(0L) * 1000L
        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {}
    }
}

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
