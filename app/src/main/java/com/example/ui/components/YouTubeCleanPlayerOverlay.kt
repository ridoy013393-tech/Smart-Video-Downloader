package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.remote.CommentsUiState
import com.example.data.remote.FeedVideoItem
import com.example.data.remote.VideoComment
import com.example.data.remote.VideoDetails
import com.example.service.YouTubeAudioKeepAliveService
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantLavender
import com.example.util.SmartInputRouter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Locale

private const val YT_PLAYER_TAG = "YouTubeCleanPlayer"
private const val YT_EMBED_ORIGIN = "https://www.youtube-nocookie.com"

private val QUALITY_OPTIONS = listOf(
    "auto" to "Auto",
    "hd1080" to "1080p Full HD",
    "hd720" to "720p HD",
    "large" to "480p SD",
    "medium" to "360p",
    "small" to "240p",
    "tiny" to "144p"
)

private fun qualityShortLabel(code: String): String = when (code.lowercase(Locale.US)) {
    "hd2160" -> "4K"
    "hd1440" -> "1440p"
    "hd1080" -> "1080p"
    "hd720" -> "720p"
    "large" -> "480p"
    "medium" -> "360p"
    "small" -> "240p"
    "tiny" -> "144p"
    else -> "Auto"
}

/**
 * Custom WebView that keeps HTML5/YouTube IFrame audio running when the screen turns off
 * or the Activity moves to background, provided [keepPlayingInBackground] is true.
 */
private class BackgroundCapableWebView(context: Context) : WebView(context) {
    @Volatile
    var keepPlayingInBackground: Boolean = false

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepPlayingInBackground) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }
}

/**
 * Full-featured distraction-free YouTube video & background audio player powered by the
 * official YouTube IFrame Player API + YouTube Data API v3 metadata & comments.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeCleanPlayerOverlay(
    videoUrl: String,
    initialItem: FeedVideoItem? = null,
    relatedVideos: List<FeedVideoItem> = emptyList(),
    autoPlayNext: Boolean = true,
    isFavorite: Boolean = false,
    initialPreferredQuality: String = "auto",
    onToggleAutoPlayNext: (Boolean) -> Unit = {},
    onToggleFavorite: (FeedVideoItem) -> Unit = {},
    onVideoPlayed: (FeedVideoItem) -> Unit = {},
    onSelectVideo: (FeedVideoItem) -> Unit = {},
    onDownloadRelated: ((FeedVideoItem) -> Unit)? = null,
    onFetchVideoDetails: (suspend (String) -> Result<VideoDetails>)? = null,
    onFetchComments: (suspend (String) -> Result<List<VideoComment>>)? = null,
    onClose: () -> Unit,
    onDownloadClick: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    isMinimized: Boolean = false,
    onMinimize: () -> Unit = onClose,
    onRestore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val originalOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val videoId = remember(videoUrl) { SmartInputRouter.extractYouTubeVideoId(videoUrl) }

    var webViewRef by remember { mutableStateOf<BackgroundCapableWebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var lastCrashAtMs by remember { mutableStateOf(0L) }
    var isDisposed by remember { mutableStateOf(false) }

    // Playback state synced from YouTube IFrame API
    var isReady by remember(videoId) { mutableStateOf(false) }
    var isPlaying by remember(videoId) { mutableStateOf(false) }
    var isBuffering by remember(videoId) { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var playerTitle by remember(videoId) { mutableStateOf(initialItem?.title.orEmpty()) }
    var currentSeconds by remember(videoId) { mutableFloatStateOf(0f) }
    var durationSeconds by remember(videoId) { mutableFloatStateOf(0f) }
    var sliderDragSeconds by remember(videoId) { mutableStateOf<Float?>(null) }
    var playbackRate by remember { mutableFloatStateOf(1f) }

    // Audio-only background mode persists across lock-screen Next/Previous track switches
    var isAudioOnly by remember { mutableStateOf(YouTubeAudioKeepAliveService.isAudioModePreferred) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showPlayerControls by remember(videoId) { mutableStateOf(true) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var captionsEnabled by remember(videoId) { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var doubleTapSeekBadge by remember { mutableStateOf<Int?>(null) }
    var doubleTapBadgeTick by remember { mutableIntStateOf(0) }
    var selectedQuality by remember(videoId, initialPreferredQuality) {
        mutableStateOf(initialPreferredQuality.ifBlank { "auto" })
    }
    var activeQuality by remember(videoId) { mutableStateOf("") }
    var availableQualities by remember(videoId) { mutableStateOf<List<String>>(emptyList()) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
    var hasAutoAdvancedForVideo by remember(videoId) { mutableStateOf(false) }
    var playerErrorText by remember(videoId) { mutableStateOf<String?>(null) }
    var scrubTrackWidthPx by remember { mutableIntStateOf(0) }
    var stageWidthPx by remember { mutableIntStateOf(0) }
    var stageHeightPx by remember { mutableIntStateOf(0) }
    var isScreenLocked by remember(videoId) { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var unlockPillTick by remember { mutableIntStateOf(0) }
    var isLoopEnabled by remember { mutableStateOf(false) }
    var gestureHudMode by remember { mutableStateOf<String?>(null) }
    var gestureHudPercent by remember { mutableIntStateOf(0) }
    var gestureHudTick by remember { mutableIntStateOf(0) }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val originalWindowBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness ?: -1f
    }
    val currentDurationState = rememberUpdatedState(durationSeconds)
    val currentAutoPlayNextState = rememberUpdatedState(autoPlayNext)
    val currentLoopEnabledState = rememberUpdatedState(isLoopEnabled)
    val currentRelatedVideosState = rememberUpdatedState(relatedVideos)
    val currentOnSelectVideoState = rememberUpdatedState(onSelectVideo)

    // Metadata & Comments state
    var detailsState by remember(videoId) {
        mutableStateOf(
            initialItem?.takeIf { it.videoId == videoId }?.let {
                VideoDetails(
                    videoId = it.videoId,
                    title = it.title,
                    author = it.author,
                    thumbnailUrl = it.thumbnailUrl,
                    viewCountText = it.viewCountText,
                    likeCountText = it.likeCountText,
                    commentCountText = it.commentCountText,
                    publishedText = it.publishedText,
                    durationText = it.durationText,
                    description = it.description
                )
            }
        )
    }
    var commentsState by remember(videoId) { mutableStateOf<CommentsUiState>(CommentsUiState.Idle) }
    var showCommentsSheet by remember { mutableStateOf(false) }

    val displayTitle = detailsState?.title?.takeIf { it.isNotBlank() }
        ?: playerTitle.ifBlank { "YouTube Video" }
    val displayAuthor = detailsState?.author?.takeIf { it.isNotBlank() } ?: "YouTube"
    val displayThumb = detailsState?.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }.orEmpty()

    fun execJs(script: String) {
        if (isDisposed) return
        try {
            webViewRef?.evaluateJavascript(script, null)
        } catch (_: Exception) {
        }
    }

    fun applyFullscreen(fullscreen: Boolean) {
        isFullscreen = fullscreen
        showPlayerControls = true
        controlsInteractionTick += 1
        if (fullscreen && isAudioOnly) {
            isAudioOnly = false
        }
        val act = activity ?: return
        try {
            act.requestedOrientation = if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                originalOrientation
            }
            val controller = WindowCompat.getInsetsController(act.window, hostView)
            if (fullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        } catch (_: Exception) {
        }
    }

    fun loadCommentsIfNeeded(force: Boolean = false) {
        val vid = videoId ?: return
        val fetcher = onFetchComments ?: return
        if (!force && (commentsState is CommentsUiState.Loading || commentsState is CommentsUiState.Success)) {
            return
        }
        commentsState = CommentsUiState.Loading
        scope.launch {
            val result = fetcher(vid)
            if (isDisposed) return@launch
            commentsState = result.fold(
                onSuccess = { list ->
                    CommentsUiState.Success(
                        comments = list,
                        totalCountText = detailsState?.commentCountText.orEmpty()
                    )
                },
                onFailure = { err ->
                    CommentsUiState.Error(err.message ?: "কমেন্ট লোড করা যায়নি।")
                }
            )
        }
    }

    fun toggleAudioOnlyMode() {
        val next = !isAudioOnly
        isAudioOnly = next
        YouTubeAudioKeepAliveService.isAudioModePreferred = next
        webViewRef?.keepPlayingInBackground = next
        if (next) {
            if (isFullscreen) applyFullscreen(false)
            YouTubeAudioKeepAliveService.startOrUpdate(
                context = context,
                title = displayTitle,
                author = displayAuthor,
                isPlaying = isPlaying || isBuffering,
                thumbnailUrl = displayThumb,
                durationMs = (durationSeconds * 1000f).toLong(),
                positionMs = (currentSeconds * 1000f).toLong()
            )
            Toast.makeText(
                context,
                "Audio Mode চালু — লক স্ক্রিন ও শাটার থেকে কন্ট্রোল করুন",
                Toast.LENGTH_SHORT
            ).show()
            if (!isPlaying && isReady) {
                execJs("if (window.__ytPlay) window.__ytPlay();")
            }
        } else {
            YouTubeAudioKeepAliveService.stop(context)
            showPlayerControls = true
            controlsInteractionTick += 1
        }
    }

    // Fetch live Video Details (views, likes, comments count, description) & preview comments
    LaunchedEffect(videoId) {
        val vid = videoId ?: return@LaunchedEffect
        onFetchVideoDetails?.let { fetchDetails ->
            fetchDetails(vid).onSuccess { fresh ->
                if (!isDisposed) {
                    detailsState = fresh
                    if (fresh.title.isNotBlank() && playerTitle.isBlank()) {
                        playerTitle = fresh.title
                    }
                    onVideoPlayed(
                        FeedVideoItem(
                            videoId = fresh.videoId,
                            title = fresh.title,
                            author = fresh.author,
                            durationText = fresh.durationText,
                            viewCountText = fresh.viewCountText,
                            publishedText = fresh.publishedText,
                            thumbnailUrl = fresh.thumbnailUrl,
                            likeCountText = fresh.likeCountText,
                            commentCountText = fresh.commentCountText,
                            description = fresh.description
                        )
                    )
                }
            }
        }
        // Silently pre-fetch top comments so the preview card feels instant
        loadCommentsIfNeeded(force = false)
    }

    // Live Sleep Timer countdown
    LaunchedEffect(sleepTimerRemainingSec != null) {
        while (sleepTimerRemainingSec != null && !isDisposed) {
            delay(1000L)
            val remaining = sleepTimerRemainingSec ?: break
            if (remaining <= 1) {
                sleepTimerRemainingSec = null
                execJs("if (window.__ytPause) window.__ytPause();")
                if (isAudioOnly) {
                    isAudioOnly = false
                    YouTubeAudioKeepAliveService.isAudioModePreferred = false
                    webViewRef?.keepPlayingInBackground = false
                    YouTubeAudioKeepAliveService.stop(context)
                }
                isPlaying = false
                Toast.makeText(context, "স্লিপ টাইমার শেষ — প্লেব্যাক বন্ধ হয়েছে", Toast.LENGTH_LONG).show()
                break
            } else {
                sleepTimerRemainingSec = remaining - 1
            }
        }
    }

    // Sync Audio Mode lock-screen & notification-shade MediaSession state, artwork, and position
    LaunchedEffect(isAudioOnly, isPlaying, displayTitle, displayAuthor, displayThumb, durationSeconds) {
        webViewRef?.keepPlayingInBackground = isAudioOnly
        if (isAudioOnly) {
            YouTubeAudioKeepAliveService.startOrUpdate(
                context = context,
                title = displayTitle,
                author = displayAuthor,
                isPlaying = isPlaying,
                thumbnailUrl = displayThumb,
                durationMs = (durationSeconds * 1000f).toLong(),
                positionMs = (currentSeconds * 1000f).toLong()
            )
        }
    }

    // Hook lock-screen & notification shade Previous / Play-Pause / Next / Close buttons
    DisposableEffect(videoId, relatedVideos) {
        val listener = object : YouTubeAudioKeepAliveService.ControlListener {
            override fun onTogglePlayPause() {
                hostView.post {
                    execJs("if (window.__ytPlayPause) window.__ytPlayPause();")
                }
            }

            override fun onNext() {
                hostView.post {
                    if (relatedVideos.isEmpty()) return@post
                    val currentIdx = relatedVideos.indexOfFirst { it.videoId == videoId }
                    val nextItem = if (currentIdx >= 0 && currentIdx + 1 < relatedVideos.size) {
                        relatedVideos[currentIdx + 1]
                    } else {
                        relatedVideos.firstOrNull { it.videoId != videoId } ?: return@post
                    }
                    onSelectVideo(nextItem)
                }
            }

            override fun onPrevious() {
                hostView.post {
                    if (relatedVideos.isEmpty()) return@post
                    val currentIdx = relatedVideos.indexOfFirst { it.videoId == videoId }
                    val prevItem = if (currentIdx > 0) {
                        relatedVideos[currentIdx - 1]
                    } else {
                        relatedVideos.lastOrNull { it.videoId != videoId } ?: return@post
                    }
                    onSelectVideo(prevItem)
                }
            }

            override fun onClose() {
                hostView.post {
                    isAudioOnly = false
                    YouTubeAudioKeepAliveService.isAudioModePreferred = false
                    webViewRef?.keepPlayingInBackground = false
                    onClose()
                }
            }
        }
        YouTubeAudioKeepAliveService.controlListener = listener
        onDispose {
            if (YouTubeAudioKeepAliveService.controlListener === listener) {
                YouTubeAudioKeepAliveService.controlListener = null
            }
        }
    }

    // Note: Chromium WebView manages Android AudioFocus natively for YouTube playback.
    // Requesting a separate AudioFocus from Compose fights WebView and triggers a 1-second auto-pause loop.

    // Keep screen on ONLY in video mode (allow screen to lock cleanly in Audio Mode!)
    DisposableEffect(isPlaying, isAudioOnly) {
        val prev = hostView.keepScreenOn
        hostView.keepScreenOn = isPlaying && !isAudioOnly
        onDispose { hostView.keepScreenOn = prev }
    }

    // Auto-hide in-video YouTube controls after 3.5 seconds while playing (both portrait & fullscreen)
    LaunchedEffect(
        showPlayerControls,
        isPlaying,
        sliderDragSeconds,
        showSettingsDialog,
        showQualityDialog,
        showSleepTimerDialog,
        controlsInteractionTick,
        isAudioOnly
    ) {
        if (showPlayerControls && isPlaying && sliderDragSeconds == null &&
            !showSettingsDialog && !showQualityDialog && !showSleepTimerDialog && !isAudioOnly
        ) {
            delay(3500L)
            showPlayerControls = false
        }
    }

    // Auto-clear double-tap -10s / +10s badge flash
    LaunchedEffect(doubleTapBadgeTick) {
        if (doubleTapSeekBadge != null) {
            delay(750L)
            doubleTapSeekBadge = null
        }
    }

    // Auto-clear brightness / volume vertical swipe HUD
    LaunchedEffect(gestureHudTick) {
        if (gestureHudMode != null) {
            delay(900L)
            gestureHudMode = null
        }
    }

    // Auto-hide Unlock pill when screen is locked
    LaunchedEffect(unlockPillTick, isScreenLocked) {
        if (isScreenLocked && showUnlockPill) {
            delay(2500L)
            showUnlockPill = false
        }
    }

    // Lifecycle handling: NEVER pause WebView when Audio Mode is active!
    DisposableEffect(lifecycleOwner, isAudioOnly) {
        val observer = LifecycleEventObserver { _, event ->
            if (isDisposed) return@LifecycleEventObserver
            val wv = webViewRef ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        if (isAudioOnly) {
                            wv.keepPlayingInBackground = true
                            // Remind HTML5/IFrame video element to keep playing after visibility shift
                            hostView.postDelayed({
                                if (!isDisposed && isAudioOnly && isPlaying) {
                                    execJs("if (window.__ytKeepAliveResume) window.__ytKeepAliveResume();")
                                }
                            }, 250L)
                        } else {
                            execJs("if (window.__ytPause) window.__ytPause();")
                            wv.onPause()
                        }
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        wv.onResume()
                    }
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Full cleanup on dismiss
    DisposableEffect(Unit) {
        onDispose {
            isDisposed = true
            hostView.keepScreenOn = false
            YouTubeAudioKeepAliveService.stop(context)
            activity?.let { act ->
                try {
                    act.requestedOrientation = originalOrientation
                    val lp = act.window.attributes
                    lp.screenBrightness = originalWindowBrightness
                    act.window.attributes = lp
                    WindowCompat.getInsetsController(act.window, hostView)
                        .show(WindowInsetsCompat.Type.systemBars())
                } catch (_: Exception) {
                }
            }
            val wv = webViewRef
            webViewRef = null
            destroyCleanPlayerWebView(wv, rendererAlreadyGone = false)
        }
    }

    BackHandler(enabled = !isMinimized) {
        when {
            showSettingsDialog -> showSettingsDialog = false
            showSleepTimerDialog -> showSleepTimerDialog = false
            showQualityDialog -> showQualityDialog = false
            showCommentsSheet -> showCommentsSheet = false
            isFullscreen -> applyFullscreen(false)
            else -> onMinimize()
        }
    }

    val htmlContent = remember(videoId) {
        if (videoId != null) buildYouTubeIFrameHtml(videoId) else ""
    }

    val qualityChipLabel = remember(selectedQuality, activeQuality) {
        when {
            selectedQuality != "auto" -> qualityShortLabel(selectedQuality)
            activeQuality.isNotBlank() && activeQuality != "unknown" -> "Auto (${qualityShortLabel(activeQuality)})"
            else -> "Auto"
        }
    }

    fun shareVideo() {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "$displayTitle\n$videoUrl")
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share Video"))
        } catch (_: Exception) {
            Toast.makeText(context, "শেয়ার করা যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = modifier
            .then(
                if (isMinimized) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                        .fillMaxSize()
                        .background(YtStageBg)
                }
            )
            .testTag("youtube_clean_player_overlay")
    ) {
        Column(
            modifier = Modifier
                .then(
                    when {
                        isMinimized -> Modifier.size(1.dp).alpha(0f)
                        isFullscreen -> Modifier.fillMaxSize()
                        else -> Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .statusBarsPadding()
                            .background(YtStageBg)
                    }
                )
        ) {
            // Edge-to-Edge 16:9 Full-Bleed Video / Audio Stage (exact YouTube watch-page top stage)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isFullscreen) {
                            Modifier.weight(1f)
                        } else {
                            Modifier
                                .aspectRatio(16f / 9f)
                                .zIndex(2f)
                        }
                    )
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (videoId == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "সঠিক YouTube ভিডিও লিংক পাওয়া যায়নি।",
                            color = YtTextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    // WebView always stays mounted (just visually hidden in Audio Mode) so audio never stops!
                    key(webViewKey, videoId) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isAudioOnly) 0f else 1f),
                            factory = { ctx ->
                                BackgroundCapableWebView(ctx).apply {
                                    keepPlayingInBackground = isAudioOnly
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    if (useSoftwareLayer) {
                                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        try {
                                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                                        } catch (_: Exception) {
                                        }
                                    }
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        mediaPlaybackRequiresUserGesture = false
                                        allowFileAccess = false
                                        allowContentAccess = false
                                        setSupportZoom(false)
                                        builtInZoomControls = false
                                        displayZoomControls = false
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        cacheMode = WebSettings.LOAD_DEFAULT
                                    }
                                    addJavascriptInterface(
                                        object {
                                            @JavascriptInterface
                                            fun onReady(title: String, duration: Float, levelsJson: String, curQuality: String) {
                                                post {
                                                    if (isDisposed) return@post
                                                    isReady = true
                                                    isBuffering = false
                                                    playerErrorText = null
                                                    if (title.isNotBlank()) playerTitle = title
                                                    if (duration > 0f) durationSeconds = duration
                                                    val parsedLevels = parseQualityLevelsJson(levelsJson)
                                                    if (parsedLevels.isNotEmpty()) availableQualities = parsedLevels
                                                    if (curQuality.isNotBlank()) activeQuality = curQuality
                                                    if (selectedQuality != "auto") {
                                                        execJs("if (window.__ytSetQuality) window.__ytSetQuality('$selectedQuality');")
                                                    }
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onStateChanged(state: Int, title: String, levelsJson: String, curQuality: String) {
                                                post {
                                                    if (isDisposed) return@post
                                                    if (title.isNotBlank()) playerTitle = title
                                                    val parsedLevels = parseQualityLevelsJson(levelsJson)
                                                    if (parsedLevels.isNotEmpty()) availableQualities = parsedLevels
                                                    if (curQuality.isNotBlank()) activeQuality = curQuality
                                                    when (state) {
                                                        1 -> {
                                                            isPlaying = true
                                                            isBuffering = false
                                                            playerErrorText = null
                                                        }
                                                        2, 5 -> {
                                                            isPlaying = false
                                                            isBuffering = false
                                                        }
                                                        0 -> {
                                                            isPlaying = false
                                                            isBuffering = false
                                                            if (currentLoopEnabledState.value) {
                                                                currentSeconds = 0f
                                                                execJs("if (window.__ytSeekTo) window.__ytSeekTo(0); if (window.__ytPlay) window.__ytPlay();")
                                                            } else if (currentAutoPlayNextState.value && !hasAutoAdvancedForVideo) {
                                                                val list = currentRelatedVideosState.value
                                                                val currentIdx = list.indexOfFirst { it.videoId == videoId }
                                                                val nextItem = if (currentIdx >= 0 && currentIdx + 1 < list.size) {
                                                                    list[currentIdx + 1]
                                                                } else {
                                                                    list.firstOrNull { it.videoId != videoId }
                                                                }
                                                                if (nextItem != null) {
                                                                    hasAutoAdvancedForVideo = true
                                                                    currentOnSelectVideoState.value(nextItem)
                                                                }
                                                            }
                                                        }
                                                        3, -1 -> {
                                                            isBuffering = true
                                                        }
                                                    }
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onProgress(current: Float, duration: Float, curQuality: String) {
                                                post {
                                                    if (isDisposed) return@post
                                                    if (sliderDragSeconds == null && current >= 0f) currentSeconds = current
                                                    if (duration > 0f) durationSeconds = duration
                                                    if (curQuality.isNotBlank() && curQuality != "unknown") {
                                                        activeQuality = curQuality
                                                    }
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onQualityChanged(newQuality: String) {
                                                post {
                                                    if (isDisposed) return@post
                                                    if (newQuality.isNotBlank()) activeQuality = newQuality
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onRateChanged(rate: Float) {
                                                post {
                                                    if (isDisposed) return@post
                                                    if (rate > 0f) playbackRate = rate
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onError(code: Int) {
                                                post {
                                                    if (isDisposed) return@post
                                                    isPlaying = false
                                                    isBuffering = false
                                                    playerErrorText = when (code) {
                                                        101, 150 -> "এই ভিডিওটির মালিক অ্যাপের ভেতরে এমবেড প্লেব্যাক বন্ধ করে রেখেছেন।"
                                                        100 -> "ভিডিওটি পাওয়া যায়নি বা এটি প্রাইভেট।"
                                                        2 -> "সঠিক YouTube ভিডিও ID পাওয়া যায়নি।"
                                                        153 -> "YouTube এমবেড প্লেয়ারটি এই মুহূর্তে লোড হতে পারেনি।"
                                                        else -> "ভিডিওটি এই প্লেয়ারে চালানো যাচ্ছে না (Error $code)।"
                                                    }
                                                }
                                            }
                                        },
                                        "YouTubeBridge"
                                    )

                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val target = request?.url?.toString() ?: return false
                                            if (target.startsWith("https://www.youtube-nocookie.com/embed/") ||
                                                target.startsWith("https://www.youtube.com/embed/")
                                            ) {
                                                return false
                                            }
                                            return true
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                detail?.didCrash() == true
                                            } else {
                                                false
                                            }
                                            Log.w(YT_PLAYER_TAG, "YT WebView renderer gone (didCrash=$didCrash).")
                                            if (view == webViewRef) {
                                                webViewRef = null
                                            }
                                            destroyCleanPlayerWebView(view, rendererAlreadyGone = true)
                                            if (!isDisposed) {
                                                val now = System.currentTimeMillis()
                                                if (now - lastCrashAtMs > 12_000L) {
                                                    lastCrashAtMs = now
                                                    useSoftwareLayer = true
                                                    isBuffering = true
                                                    playerErrorText = null
                                                    webViewKey += 1
                                                } else {
                                                    isBuffering = false
                                                    isPlaying = false
                                                    playerErrorText = "প্লেয়ারটি সাময়িকভাবে বন্ধ হয়ে গিয়েছিল। আবার চেষ্টা করুন।"
                                                }
                                            }
                                            return true
                                        }
                                    }

                                    webViewRef = this
                                    try {
                                        loadDataWithBaseURL(
                                            YT_EMBED_ORIGIN,
                                            htmlContent,
                                            "text/html",
                                            "utf-8",
                                            null
                                        )
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            update = { wv ->
                                wv.keepPlayingInBackground = isAudioOnly
                            }
                        )
                    }

                    // Audio-Only Album Art Stage (shown cleanly while WebView plays in background!)
                    if (isAudioOnly) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0E1B1A), Color(0xFF07090F))
                                    )
                                )
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(YtCardBg)
                                ) {
                                    if (displayThumb.isNotBlank()) {
                                        AsyncImage(
                                            model = displayThumb,
                                            contentDescription = displayTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Headphones,
                                            contentDescription = null,
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF22C55E).copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "AUDIO MODE • SCREEN-OFF READY",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = Color(0xFF4ADE80),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = YtTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    // Direct audio transport controls on the Audio Mode stage
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(-10);") },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Replay10,
                                                contentDescription = "Back 10 seconds",
                                                tint = YtTextPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                                            shape = CircleShape,
                                            color = Color(0xFF22C55E),
                                            modifier = Modifier
                                                .size(42.dp)
                                                .testTag("yt_player_play_pause_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                                    tint = Color(0xFF07090F),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(10);") },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Forward10,
                                                contentDescription = "Forward 10 seconds",
                                                tint = YtTextPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Text(
                                            text = "${formatSeconds(currentSeconds)} / ${formatSeconds(durationSeconds)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp
                                            ),
                                            color = YtTextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Initial loading spinner overlay
                    if (isBuffering && playerErrorText == null && !isReady && !isAudioOnly) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = AccentCyan,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Error overlay with Browser fallback
                    if (playerErrorText != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(YtStageBg.copy(alpha = 0.94f))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFFB7185),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = playerErrorText.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = YtTextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            playerErrorText = null
                                            isReady = false
                                            isBuffering = true
                                            webViewKey += 1
                                        },
                                        border = BorderStroke(1.dp, YtBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = YtTextPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry")
                                    }
                                    Button(
                                        onClick = { onOpenInBrowser(videoUrl) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AccentCyan,
                                            contentColor = YtStageBg
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open in Browser", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Unified Authentic YouTube-Style Tap-to-Show / Auto-Hide In-Video Controls Overlay
                    if (!isAudioOnly && playerErrorText == null) {
                        val activePlayNextItem = remember(relatedVideos, videoId) {
                            val idx = relatedVideos.indexOfFirst { it.videoId == videoId }
                            if (idx >= 0 && idx + 1 < relatedVideos.size) relatedVideos[idx + 1]
                            else relatedVideos.firstOrNull { it.videoId != videoId }
                        }
                        val activePrevItem = remember(relatedVideos, videoId) {
                            val idx = relatedVideos.indexOfFirst { it.videoId == videoId }
                            if (idx > 0) relatedVideos[idx - 1]
                            else relatedVideos.lastOrNull { it.videoId != videoId }
                        }
                        val sleepLabel = sleepTimerRemainingSec?.let { formatTimerBadge(it) }

                        // Transparent single-tap / double-tap / vertical swipe (brightness & volume) gesture canvas
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged {
                                    stageWidthPx = it.width
                                    stageHeightPx = it.height
                                }
                                .pointerInput(videoId, isScreenLocked) {
                                    detectTapGestures(
                                        onTap = {
                                            if (isScreenLocked) {
                                                showUnlockPill = !showUnlockPill
                                                if (showUnlockPill) unlockPillTick += 1
                                            } else {
                                                showPlayerControls = !showPlayerControls
                                                if (showPlayerControls) {
                                                    controlsInteractionTick += 1
                                                }
                                            }
                                        },
                                        onDoubleTap = { offset ->
                                            if (isScreenLocked) {
                                                showUnlockPill = true
                                                unlockPillTick += 1
                                                return@detectTapGestures
                                            }
                                            val w = stageWidthPx.toFloat().coerceAtLeast(1f)
                                            val frac = offset.x / w
                                            when {
                                                frac < 0.36f -> {
                                                    execJs("if (window.__ytSeekBy) window.__ytSeekBy(-10);")
                                                    doubleTapSeekBadge = -10
                                                    doubleTapBadgeTick += 1
                                                }
                                                frac > 0.64f -> {
                                                    execJs("if (window.__ytSeekBy) window.__ytSeekBy(10);")
                                                    doubleTapSeekBadge = 10
                                                    doubleTapBadgeTick += 1
                                                }
                                                else -> {
                                                    execJs("if (window.__ytPlayPause) window.__ytPlayPause();")
                                                    showPlayerControls = true
                                                    controlsInteractionTick += 1
                                                }
                                            }
                                        }
                                    )
                                }
                                .pointerInput(videoId, isScreenLocked) {
                                    if (isScreenLocked) return@pointerInput
                                    var isLeftSide = false
                                    var isRightSide = false
                                    var startBrightness = 0.5f
                                    var startVolume = 0
                                    var totalDragY = 0f
                                    var maxVolume = 15
                                    detectVerticalDragGestures(
                                        onDragStart = { startOffset ->
                                            val w = stageWidthPx.toFloat().coerceAtLeast(1f)
                                            val fracX = startOffset.x / w
                                            isLeftSide = fracX < 0.45f
                                            isRightSide = fracX > 0.55f
                                            totalDragY = 0f
                                            if (isLeftSide) {
                                                val currentLp = activity?.window?.attributes?.screenBrightness ?: -1f
                                                startBrightness = if (currentLp in 0f..1f) {
                                                    currentLp
                                                } else {
                                                    try {
                                                        val sysB = Settings.System.getInt(
                                                            context.contentResolver,
                                                            Settings.System.SCREEN_BRIGHTNESS
                                                        )
                                                        (sysB / 255f).coerceIn(0.05f, 1f)
                                                    } catch (_: Exception) {
                                                        0.5f
                                                    }
                                                }
                                            } else if (isRightSide) {
                                                maxVolume = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                                                startVolume = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                            }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            if (!isLeftSide && !isRightSide) return@detectVerticalDragGestures
                                            change.consume()
                                            totalDragY -= dragAmount
                                            val rangePx = stageHeightPx.toFloat().coerceAtLeast(180f) * 0.72f
                                            val deltaFrac = totalDragY / rangePx
                                            if (isLeftSide) {
                                                val act = activity ?: return@detectVerticalDragGestures
                                                val newBrightness = (startBrightness + deltaFrac).coerceIn(0.05f, 1f)
                                                try {
                                                    val lp = act.window.attributes
                                                    lp.screenBrightness = newBrightness
                                                    act.window.attributes = lp
                                                } catch (_: Exception) {
                                                }
                                                gestureHudMode = "brightness"
                                                gestureHudPercent = (newBrightness * 100f).toInt().coerceIn(0, 100)
                                                gestureHudTick += 1
                                            } else if (isRightSide) {
                                                val am = audioManager ?: return@detectVerticalDragGestures
                                                val newVol = kotlin.math.round(startVolume + deltaFrac * maxVolume)
                                                    .toInt()
                                                    .coerceIn(0, maxVolume)
                                                try {
                                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                                } catch (_: Exception) {
                                                }
                                                gestureHudMode = "volume"
                                                gestureHudPercent = ((newVol.toFloat() / maxVolume.toFloat()) * 100f).toInt().coerceIn(0, 100)
                                                gestureHudTick += 1
                                            }
                                        }
                                    )
                                }
                                .testTag("yt_video_tap_surface")
                        ) {
                            // Double-tap seek visual badge flash (left -10s / right +10s)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = doubleTapSeekBadge != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(
                                        if ((doubleTapSeekBadge ?: 0) < 0) Alignment.CenterStart else Alignment.CenterEnd
                                    )
                                    .padding(horizontal = 32.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.62f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if ((doubleTapSeekBadge ?: 0) < 0) Icons.Filled.Replay10 else Icons.Filled.Forward10,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if ((doubleTapSeekBadge ?: 0) < 0) "-10s" else "+10s",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            // Brightness / Volume Swipe HUD Pill
                            androidx.compose.animation.AnimatedVisibility(
                                visible = gestureHudMode != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                val isBrightness = gestureHudMode == "brightness"
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Black.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isBrightness) Icons.Filled.BrightnessHigh else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isBrightness) "Brightness" else "Volume",
                                            tint = if (isBrightness) Color(0xFFFBBF24) else Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "${gestureHudPercent}%",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            // Screen Lock floating Unlock pill
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isScreenLocked && showUnlockPill,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 22.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        isScreenLocked = false
                                        showUnlockPill = false
                                        showPlayerControls = true
                                        controlsInteractionTick += 1
                                    },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.78f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier.testTag("yt_unlock_screen_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LockOpen,
                                            contentDescription = "Unlock screen",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "আনলক করুন",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Screenshot-style fading controls overlay (Top Chevron/Lock/Audio/CC/Gear, Center Prev/Play/Next, Bottom Time/Mute/Fullscreen)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showPlayerControls && !isScreenLocked,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.58f),
                                                Color.Black.copy(alpha = 0.24f),
                                                Color.Black.copy(alpha = 0.62f)
                                            )
                                        )
                                    )
                            ) {
                                // 1. Top Row: Chevron Down (left) | Audio Mode, CC, Settings Gear (right)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .padding(horizontal = 6.dp, vertical = if (isFullscreen) 10.dp else 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            if (isFullscreen) applyFullscreen(false) else onMinimize()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_player_close_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Minimize player",
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }

                                    if (isFullscreen) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 6.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    // Screen Lock toggle (prevents accidental touch/pause)
                                    IconButton(
                                        onClick = {
                                            isScreenLocked = true
                                            showPlayerControls = false
                                            showUnlockPill = true
                                            unlockPillTick += 1
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_lock_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Lock screen controls",
                                            tint = Color.White,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }

                                    // Audio Mode toggle (screen-off ready)
                                    IconButton(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            toggleAudioOnlyMode()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_audio_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Headphones,
                                            contentDescription = "Audio Mode",
                                            tint = Color.White,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }

                                    // Captions (CC) toggle
                                    IconButton(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            val nextCc = !captionsEnabled
                                            captionsEnabled = nextCc
                                            execJs("if (window.__ytSetCaptions) window.__ytSetCaptions($nextCc);")
                                            Toast.makeText(
                                                context,
                                                if (nextCc) "সাবটাইটেল (CC) চালু" else "সাবটাইটেল (CC) বন্ধ",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_cc_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (captionsEnabled) Icons.Filled.ClosedCaption else Icons.Filled.ClosedCaptionOff,
                                            contentDescription = "Toggle captions",
                                            tint = if (captionsEnabled) Color.White else Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(25.dp)
                                        )
                                    }

                                    // Settings Gear (Quality, Speed, CC, Sleep Timer, Auto-Play)
                                    IconButton(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            showSettingsDialog = true
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_settings_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "Player settings",
                                            tint = Color.White,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                // 2. Center Row: Prev | Big Play-Pause | Next (matches screenshot geometry exactly)
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 40.dp else 26.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Previous Video / Restart
                                    val canPrev = currentSeconds > 4f || activePrevItem != null
                                    Surface(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            if (currentSeconds > 4f || activePrevItem == null) {
                                                currentSeconds = 0f
                                                execJs("if (window.__ytSeekTo) window.__ytSeekTo(0);")
                                            } else {
                                                onSelectVideo(activePrevItem)
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_prev_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.SkipPrevious,
                                                contentDescription = "Previous video",
                                                tint = if (canPrev) Color.White else Color.White.copy(alpha = 0.45f),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }

                                    // Main Play / Pause circle (bigger center focus)
                                    Surface(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            execJs("if (window.__ytPlayPause) window.__ytPlayPause();")
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.52f),
                                        modifier = Modifier
                                            .size(if (isFullscreen) 72.dp else 66.dp)
                                            .testTag("yt_overlay_play_pause_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isBuffering && isReady) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 3.dp,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(if (isFullscreen) 42.dp else 38.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Next Video
                                    Surface(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            if (activePlayNextItem != null) {
                                                onSelectVideo(activePlayNextItem)
                                            }
                                        },
                                        enabled = activePlayNextItem != null,
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_next_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.SkipNext,
                                                contentDescription = "Next video",
                                                tint = if (activePlayNextItem != null) Color.White else Color.White.copy(alpha = 0.4f),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }

                                // 3. Bottom Control Row (above red progress bar): Timestamp pill (left) | Mute + Fullscreen circles (right)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                            start = if (isFullscreen) 18.dp else 10.dp,
                                            end = if (isFullscreen) 12.dp else 4.dp,
                                            bottom = if (isFullscreen) 18.dp else 10.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Timestamp dark pill (e.g., 0:02 / 3:26)
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.56f)
                                    ) {
                                        Text(
                                            text = "${formatSeconds(sliderDragSeconds ?: currentSeconds)} / ${formatSeconds(durationSeconds)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            maxLines = 1
                                        )
                                    }

                                    // Show compact green countdown pill ONLY while sleep timer is active
                                    if (sleepLabel != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            onClick = {
                                                controlsInteractionTick += 1
                                                showSleepTimerDialog = true
                                            },
                                            shape = CircleShape,
                                            color = Color(0xCC113322),
                                            border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.55f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Timer,
                                                    contentDescription = "Sleep timer active",
                                                    tint = Color(0xFF4ADE80),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = sleepLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    ),
                                                    color = Color(0xFF4ADE80),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.weight(1f))

                                    // Mute / Unmute circle button
                                    IconButton(
                                        onClick = {
                                            controlsInteractionTick += 1
                                            val nextMute = !isMuted
                                            isMuted = nextMute
                                            execJs("if (window.__ytSetMute) window.__ytSetMute($nextMute);")
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("yt_overlay_mute_btn")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.52f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // Fullscreen / Exit Fullscreen circle button
                                    IconButton(
                                        onClick = { applyFullscreen(!isFullscreen) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag(if (isFullscreen) "yt_fullscreen_exit_btn" else "yt_player_fullscreen_btn")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.52f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen landscape",
                                                tint = Color.White,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Always-accessible interactive YouTube-Red seek bar along the bottom edge (portrait & fullscreen)
                    if (durationSeconds > 0f && (!isAudioOnly || isFullscreen)) {
                        val isDragging = sliderDragSeconds != null
                        val activePos = (sliderDragSeconds ?: currentSeconds).coerceIn(0f, durationSeconds.coerceAtLeast(1f))
                        val progressFraction = (activePos / durationSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val density = LocalDensity.current
                        val showThumb = showPlayerControls || isDragging

                        // Floating live timestamp tooltip above thumb while scrubbing
                        if (isDragging) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = if (isFullscreen) 38.dp else 26.dp, start = 12.dp, end = 12.dp)
                            ) {
                                val maxOffsetPx = with(density) { (maxWidth - 96.dp).toPx().coerceAtLeast(0f) }
                                val xPx = (maxOffsetPx * progressFraction).roundToInt()
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xEE181818),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.offset { IntOffset(xPx, 0) }
                                ) {
                                    Text(
                                        text = "${formatSeconds(activePos)} / ${formatSeconds(durationSeconds)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isFullscreen) 34.dp else 26.dp)
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = if (isFullscreen) 12.dp else 0.dp, vertical = if (isFullscreen) 6.dp else 0.dp)
                                .onSizeChanged { scrubTrackWidthPx = it.width }
                                .pointerInput(videoId) {
                                    detectTapGestures { offset ->
                                        val w = scrubTrackWidthPx.toFloat().coerceAtLeast(1f)
                                        val dur = currentDurationState.value
                                        if (dur > 0f) {
                                            val target = ((offset.x / w).coerceIn(0f, 1f)) * dur
                                            currentSeconds = target
                                            sliderDragSeconds = null
                                            controlsInteractionTick += 1
                                            execJs("if (window.__ytSeekTo) window.__ytSeekTo($target);")
                                        }
                                    }
                                }
                                .pointerInput(videoId) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            val w = scrubTrackWidthPx.toFloat().coerceAtLeast(1f)
                                            val dur = currentDurationState.value
                                            if (dur > 0f) {
                                                showPlayerControls = true
                                                sliderDragSeconds = ((offset.x / w).coerceIn(0f, 1f)) * dur
                                            }
                                        },
                                        onDragCancel = {
                                            sliderDragSeconds = null
                                            controlsInteractionTick += 1
                                        },
                                        onDragEnd = {
                                            val target = sliderDragSeconds ?: currentSeconds
                                            sliderDragSeconds = null
                                            currentSeconds = target
                                            controlsInteractionTick += 1
                                            execJs("if (window.__ytSeekTo) window.__ytSeekTo($target);")
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            val w = scrubTrackWidthPx.toFloat().coerceAtLeast(1f)
                                            val dur = currentDurationState.value
                                            if (dur > 0f) {
                                                sliderDragSeconds = ((change.position.x / w).coerceIn(0f, 1f)) * dur
                                            }
                                        }
                                    )
                                }
                                .testTag("yt_player_scrub_bar"),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            val barHeight = when {
                                isDragging -> 5.dp
                                showPlayerControls -> 3.5.dp
                                else -> 2.5.dp
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .background(Color.White.copy(alpha = if (showPlayerControls) 0.34f else 0.2f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .height(barHeight)
                                        .background(YtRed)
                                )
                            }
                            if (showThumb && scrubTrackWidthPx > 0) {
                                val thumbSizeDp = if (isDragging) 15.dp else 12.dp
                                val thumbOffsetPx = remember(scrubTrackWidthPx, progressFraction, isDragging, density) {
                                    val thumbPx = with(density) { thumbSizeDp.toPx() }
                                    val raw = (scrubTrackWidthPx * progressFraction) - (thumbPx / 2f)
                                    raw.coerceIn(0f, (scrubTrackWidthPx - thumbPx).coerceAtLeast(0f)).roundToInt()
                                }
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = thumbOffsetPx,
                                                y = with(density) { ((thumbSizeDp - barHeight) / 2f).toPx().roundToInt() }
                                            )
                                        }
                                        .size(thumbSizeDp)
                                        .clip(CircleShape)
                                        .background(YtRed)
                                )
                            }
                        }
                    }

                    // Minimal floating controls when Audio Mode is active (video overlay hidden)
                    if (isAudioOnly && !isFullscreen) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Minimize player",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            // Scrollable Screenshot-Style Watch Page: Title -> Handle/Stats -> Avatar/Pill/Icons -> Comments -> Up Next Feed
            if (!isFullscreen && !isMinimized && videoId != null) {
                val upNextVideos = remember(relatedVideos, videoId) {
                    relatedVideos.filter { it.videoId != videoId }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(YtStageBg)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val currentFeedItem = remember(videoId, displayTitle, displayAuthor, displayThumb, detailsState, initialItem) {
                        videoId?.let { vid ->
                            FeedVideoItem(
                                videoId = vid,
                                title = displayTitle,
                                author = displayAuthor,
                                durationText = detailsState?.durationText ?: initialItem?.durationText.orEmpty(),
                                viewCountText = detailsState?.viewCountText ?: initialItem?.viewCountText.orEmpty(),
                                publishedText = detailsState?.publishedText ?: initialItem?.publishedText.orEmpty(),
                                thumbnailUrl = displayThumb,
                                likeCountText = detailsState?.likeCountText ?: initialItem?.likeCountText.orEmpty(),
                                commentCountText = detailsState?.commentCountText ?: initialItem?.commentCountText.orEmpty(),
                                description = detailsState?.description ?: initialItem?.description.orEmpty()
                            )
                        }
                    }

                    YouTubePlayerDetailsCard(
                        title = displayTitle,
                        author = displayAuthor,
                        viewCountText = detailsState?.viewCountText.orEmpty(),
                        likeCountText = detailsState?.likeCountText.orEmpty(),
                        commentCountText = detailsState?.commentCountText.orEmpty(),
                        publishedText = detailsState?.publishedText.orEmpty(),
                        description = detailsState?.description.orEmpty(),
                        isAudioOnly = isAudioOnly,
                        isPlaying = isPlaying,
                        isMuted = isMuted,
                        playbackRate = playbackRate,
                        qualityLabel = qualityChipLabel,
                        isFavorite = isFavorite,
                        autoPlayNext = autoPlayNext,
                        sleepTimerLabel = sleepTimerRemainingSec?.let { formatTimerBadge(it) },
                        onTogglePlayPause = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                        onToggleMute = {
                            val nextMute = !isMuted
                            isMuted = nextMute
                            execJs("if (window.__ytSetMute) window.__ytSetMute($nextMute);")
                        },
                        onToggleFavorite = {
                            currentFeedItem?.let { onToggleFavorite(it) }
                        },
                        onToggleAutoPlayNext = {
                            onToggleAutoPlayNext(!autoPlayNext)
                        },
                        onOpenSleepTimer = { showSleepTimerDialog = true },
                        onChangePlaybackRate = { rate ->
                            playbackRate = rate
                            execJs("if (window.__ytSetRate) window.__ytSetRate($rate);")
                        },
                        onToggleAudioMode = { toggleAudioOnlyMode() },
                        onOpenQualityPicker = { showQualityDialog = true },
                        onEnterFullscreen = { applyFullscreen(true) },
                        onCopyLink = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("video_url", videoUrl))
                            Toast.makeText(context, "লিংক কপি হয়েছে", Toast.LENGTH_SHORT).show()
                        },
                        onOpenComments = {
                            showCommentsSheet = true
                            loadCommentsIfNeeded(force = false)
                        },
                        onDownload = { onDownloadClick(videoUrl) },
                        onShare = { shareVideo() },
                        onOpenInBrowser = { onOpenInBrowser(videoUrl) }
                    )

                    // Rounded YouTube Comments Carousel Preview Card
                    YouTubeCommentsPreviewCard(
                        commentCountText = detailsState?.commentCountText.orEmpty(),
                        commentsState = commentsState,
                        onOpenComments = {
                            showCommentsSheet = true
                            loadCommentsIfNeeded(force = false)
                        }
                    )

                    // Real Up Next / Recommended Videos Feed right below the Comments card
                    if (upNextVideos.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        upNextVideos.forEach { related ->
                            FeedVideoCard(
                                item = related,
                                onPlay = { selected -> onSelectVideo(selected) },
                                onDownload = { selected ->
                                    if (onDownloadRelated != null) {
                                        onDownloadRelated(selected)
                                    } else {
                                        onDownloadClick(selected.watchUrl)
                                    }
                                },
                                onShare = { selected ->
                                    runCatching {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, selected.title)
                                            putExtra(Intent.EXTRA_TEXT, "${selected.title}\n${selected.watchUrl}")
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "ভিডিও শেয়ার করুন"))
                                    }
                                },
                                onCopyLink = { selected ->
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("video_url", selected.watchUrl))
                                    Toast.makeText(context, "লিংক কপি হয়েছে", Toast.LENGTH_SHORT).show()
                                },
                                onOpenInBrowser = { selected -> onOpenInBrowser(selected.watchUrl) },
                                backgroundColor = YtStageBg,
                                primaryTextColor = YtTextPrimary,
                                secondaryTextColor = YtTextSecondary,
                                dividerColor = YtBorder.copy(alpha = 0.35f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(84.dp))
                }
            }
        }

        // Sleek floating bottom-right circular Audio Mode button (exact screenshot silhouette)
        if (!isFullscreen && !isMinimized && !showCommentsSheet && videoId != null) {
            Surface(
                onClick = { toggleAudioOnlyMode() },
                shape = CircleShape,
                color = if (isAudioOnly) Color(0xFF1F3B2C) else Color(0xE61F1F1F),
                shadowElevation = 6.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAudioOnly) Color(0xFF4ADE80).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 18.dp)
                    .size(52.dp)
                    .testTag("yt_player_floating_audio_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isAudioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                        contentDescription = if (isAudioOnly) "Switch to video" else "Play audio with screen off",
                        tint = if (isAudioOnly) Color(0xFF4ADE80) else Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Slide-up Real Comments Sheet Panel
        AnimatedVisibility(
            visible = showCommentsSheet && !isFullscreen && !isMinimized,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 64.dp)
        ) {
            YouTubeCommentsOverlayPanel(
                commentCountText = detailsState?.commentCountText.orEmpty(),
                commentsState = commentsState,
                onRetry = { loadCommentsIfNeeded(force = true) },
                onClose = { showCommentsSheet = false }
            )
        }

        // Sleek Floating Mini Player Bar (when minimized — WebView keeps playing seamlessly!)
        if (isMinimized) {
            val miniFraction = if (durationSeconds > 0f) {
                (currentSeconds / durationSeconds).coerceIn(0f, 1f)
            } else 0f
            Surface(
                onClick = onRestore,
                shape = RoundedCornerShape(18.dp),
                color = Color(0xF2151722),
                shadowElevation = 14.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("yt_mini_player_bar")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 78.dp, height = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                        ) {
                            if (displayThumb.isNotBlank()) {
                                AsyncImage(
                                    model = displayThumb,
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isAudioOnly) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Headphones,
                                        contentDescription = null,
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isAudioOnly) "Audio Mode • $displayAuthor" else displayAuthor,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAudioOnly) Color(0xFF4ADE80) else YtTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("yt_mini_play_pause_btn")
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("yt_mini_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close mini player",
                                tint = YtTextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Hairline YouTube-red playback progress bar along bottom edge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(miniFraction)
                                .height(2.5.dp)
                                .background(Color(0xFFFF0033))
                        )
                    }
                }
            }
        }
    }

    // Resolution / Quality Selection Dialog
    if (showQualityDialog) {
        val options = remember(availableQualities) {
            if (availableQualities.isEmpty()) {
                QUALITY_OPTIONS
            } else {
                val filtered = QUALITY_OPTIONS.filter { (code, _) ->
                    code == "auto" || code in availableQualities
                }
                if (filtered.size > 1) filtered else QUALITY_OPTIONS
            }
        }
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = YtCardBg,
            titleContentColor = YtTextPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = null,
                        tint = AccentCyan
                    )
                    Text("ভিডিও রেজোলিউশন", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (activeQuality.isNotBlank() && activeQuality != "unknown") {
                        Text(
                            text = "বর্তমানে চলছে: ${qualityShortLabel(activeQuality)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    options.forEach { (code, label) ->
                        val selected = selectedQuality == code
                        Surface(
                            onClick = {
                                selectedQuality = code
                                showQualityDialog = false
                                execJs("if (window.__ytSetQuality) window.__ytSetQuality('$code');")
                                Toast.makeText(
                                    context,
                                    if (code == "auto") "Quality: Auto" else "Quality সেট করা হয়েছে: $label",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) AccentCyan.copy(alpha = 0.16f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (selected) AccentCyan else YtTextPrimary
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = AccentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text("বন্ধ করুন", color = YtTextSecondary)
                }
            }
        )
    }

    // Sleep Timer Dialog
    if (showSleepTimerDialog) {
        val timerOptions = listOf(0 to "বন্ধ (Off)", 10 to "১০ মিনিট", 15 to "১৫ মিনিট", 30 to "৩০ মিনিট", 45 to "৪৫ মিনিট", 60 to "৬০ মিনিট")
        val currentMinutes = sleepTimerRemainingSec?.let { (it + 59) / 60 } ?: 0
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = YtCardBg,
            titleContentColor = YtTextPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80)
                    )
                    Text("স্লিপ টাইমার", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sleepTimerRemainingSec?.let { remaining ->
                        Text(
                            text = "বাকি আছে: ${formatTimerBadge(remaining)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color(0xFF4ADE80),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    timerOptions.forEach { (mins, label) ->
                        val selected = (mins == 0 && sleepTimerRemainingSec == null) || (mins > 0 && currentMinutes == mins)
                        Surface(
                            onClick = {
                                sleepTimerRemainingSec = if (mins > 0) mins * 60 else null
                                showSleepTimerDialog = false
                                Toast.makeText(
                                    context,
                                    if (mins > 0) "স্লিপ টাইমার সেট: $label" else "স্লিপ টাইমার বন্ধ",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(0xFF4ADE80).copy(alpha = 0.16f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (selected) Color(0xFF4ADE80) else YtTextPrimary
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("বন্ধ করুন", color = YtTextSecondary)
                }
            }
        )
    }

    // In-Video Gear Settings Dialog (Quality, Speed, CC, Sleep Timer, Auto-Play)
    if (showSettingsDialog) {
        val sleepText = sleepTimerRemainingSec?.let { formatTimerBadge(it) } ?: "বন্ধ"
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = YtCardBg,
            titleContentColor = YtTextPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = YtTextPrimary
                    )
                    Text("প্লেয়ার সেটিংস", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Quality row
                    SettingsQuickRow(
                        icon = Icons.Filled.HighQuality,
                        title = "কোয়ালিটি",
                        value = qualityChipLabel,
                        onClick = {
                            showSettingsDialog = false
                            showQualityDialog = true
                        }
                    )
                    // Speed row (cycles smoothly through common speeds)
                    val speedList = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    SettingsQuickRow(
                        icon = Icons.Filled.Speed,
                        title = "প্লেব্যাক স্পিড",
                        value = if (playbackRate == 1.0f) "Normal" else "${playbackRate}x",
                        onClick = {
                            val idx = speedList.indexOfFirst { kotlin.math.abs(it - playbackRate) < 0.05f }
                            val nextRate = speedList[(idx + 1) % speedList.size]
                            playbackRate = nextRate
                            execJs("if (window.__ytSetRate) window.__ytSetRate($nextRate);")
                        }
                    )
                    // Captions (CC) row
                    SettingsQuickRow(
                        icon = if (captionsEnabled) Icons.Filled.ClosedCaption else Icons.Filled.ClosedCaptionOff,
                        title = "সাবটাইটেল (CC)",
                        value = if (captionsEnabled) "চালু" else "বন্ধ",
                        valueColor = if (captionsEnabled) AccentCyan else YtTextSecondary,
                        onClick = {
                            val nextCc = !captionsEnabled
                            captionsEnabled = nextCc
                            execJs("if (window.__ytSetCaptions) window.__ytSetCaptions($nextCc);")
                        }
                    )
                    // Sleep Timer row
                    SettingsQuickRow(
                        icon = Icons.Filled.Timer,
                        title = "স্লিপ টাইমার",
                        value = sleepText,
                        valueColor = if (sleepTimerRemainingSec != null) Color(0xFF4ADE80) else YtTextSecondary,
                        onClick = {
                            showSettingsDialog = false
                            showSleepTimerDialog = true
                        }
                    )
                    // Loop / Repeat current video row
                    SettingsQuickRow(
                        icon = if (isLoopEnabled) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        title = "রিপিট / লুপ ভিডিও",
                        value = if (isLoopEnabled) "চালু" else "বন্ধ",
                        valueColor = if (isLoopEnabled) Color(0xFF4ADE80) else YtTextSecondary,
                        onClick = {
                            isLoopEnabled = !isLoopEnabled
                        }
                    )
                    // Auto-Play Next row
                    SettingsQuickRow(
                        icon = Icons.Filled.SkipNext,
                        title = "অটো-প্লে পরের ভিডিও",
                        value = if (autoPlayNext) "চালু" else "বন্ধ",
                        valueColor = if (autoPlayNext) AccentCyan else YtTextSecondary,
                        onClick = {
                            onToggleAutoPlayNext(!autoPlayNext)
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("সম্পন্ন", color = AccentCyan, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsQuickRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    valueColor: Color = YtTextSecondary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = YtElevatedBg,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = YtTextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = YtTextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor
            )
        }
    }
}

private fun formatTimerBadge(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

private fun parseQualityLevelsJson(json: String): List<String> {
    if (json.isBlank() || json == "[]") return emptyList()
    return try {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank() && item != "auto") add(item)
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun buildYouTubeIFrameHtml(videoId: String): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background: #000000;
              overflow: hidden;
            }
            #player {
              width: 100%;
              height: 100%;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var player = null;
            var pollTimer = null;
            var preferredQuality = 'auto';
            var qualityApplied = false;

            function safeTitle() {
              try {
                var data = player && player.getVideoData ? player.getVideoData() : null;
                return (data && data.title) ? String(data.title) : '';
              } catch (e) { return ''; }
            }

            function safeLevelsJson() {
              try {
                var levels = player && player.getAvailableQualityLevels ? player.getAvailableQualityLevels() : [];
                return JSON.stringify(Array.isArray(levels) ? levels : []);
              } catch (e) { return '[]'; }
            }

            function safeQuality() {
              try {
                return (player && player.getPlaybackQuality) ? String(player.getPlaybackQuality() || '') : '';
              } catch (e) { return ''; }
            }

            function applyPreferredQuality() {
              if (!player || !preferredQuality || preferredQuality === 'auto' || qualityApplied) return;
              try {
                if (player.setPlaybackQualityRange) {
                  player.setPlaybackQualityRange(preferredQuality, preferredQuality);
                }
                if (player.setPlaybackQuality) {
                  player.setPlaybackQuality(preferredQuality);
                }
                qualityApplied = true;
              } catch (e) {}
            }

            function startPolling() {
              if (pollTimer) clearInterval(pollTimer);
              pollTimer = setInterval(function() {
                try {
                  if (player && player.getCurrentTime && player.getDuration) {
                    var c = Number(player.getCurrentTime()) || 0;
                    var d = Number(player.getDuration()) || 0;
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onProgress(c, d, safeQuality());
                    }
                  }
                } catch (e) {}
              }, 450);
            }

            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                videoId: '$videoId',
                host: '$YT_EMBED_ORIGIN',
                width: '100%',
                height: '100%',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  rel: 0,
                  modestbranding: 1,
                  playsinline: 1,
                  fs: 0,
                  iv_load_policy: 3,
                  enablejsapi: 1,
                  origin: '$YT_EMBED_ORIGIN'
                },
                events: {
                  onReady: function() {
                    var dur = 0;
                    try { dur = Number(player.getDuration()) || 0; } catch (e) {}
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onReady(safeTitle(), dur, safeLevelsJson(), safeQuality());
                    }
                    try { player.playVideo(); } catch (e) {}
                    startPolling();
                  },
                  onStateChange: function(ev) {
                    if (ev.data === 1 || ev.data === 3) {
                      applyPreferredQuality();
                    }
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onStateChanged(ev.data, safeTitle(), safeLevelsJson(), safeQuality());
                    }
                  },
                  onPlaybackQualityChange: function(ev) {
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onQualityChanged(String(ev.data || ''));
                    }
                  },
                  onPlaybackRateChange: function(ev) {
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onRateChanged(Number(ev.data) || 1);
                    }
                  },
                  onError: function(ev) {
                    if (window.YouTubeBridge) {
                      window.YouTubeBridge.onError(Number(ev.data) || -1);
                    }
                  }
                }
              });
            }

            window.__ytPlay = function() {
              try { if (player && player.playVideo) player.playVideo(); } catch (e) {}
            };

            window.__ytKeepAliveResume = function() {
              try {
                if (!player) return;
                var st = player.getPlayerState ? player.getPlayerState() : -1;
                if (st !== 1 && st !== 3) {
                  player.playVideo();
                }
              } catch (e) {}
            };

            window.__ytPlayPause = function() {
              try {
                if (!player) return;
                var st = player.getPlayerState();
                if (st === 1) player.pauseVideo();
                else player.playVideo();
              } catch (e) {}
            };

            window.__ytPause = function() {
              try { if (player && player.pauseVideo) player.pauseVideo(); } catch (e) {}
            };

            window.__ytSeekTo = function(sec) {
              try { if (player && player.seekTo) player.seekTo(Number(sec) || 0, true); } catch (e) {}
            };

            window.__ytSeekBy = function(delta) {
              try {
                if (!player || !player.getCurrentTime || !player.seekTo) return;
                var next = Math.max(0, (Number(player.getCurrentTime()) || 0) + (Number(delta) || 0));
                player.seekTo(next, true);
              } catch (e) {}
            };

            window.__ytSetMute = function(mute) {
              try {
                if (!player) return;
                if (mute) player.mute();
                else player.unMute();
              } catch (e) {}
            };

            window.__ytSetRate = function(rate) {
              try { if (player && player.setPlaybackRate) player.setPlaybackRate(Number(rate) || 1); } catch (e) {}
            };

            window.__ytSetQuality = function(q) {
              preferredQuality = q || 'auto';
              qualityApplied = false;
              if (!player) return;
              try {
                if (preferredQuality === 'auto') {
                  if (player.setPlaybackQualityRange) player.setPlaybackQualityRange('tiny', 'hd2160');
                  if (player.setPlaybackQuality) player.setPlaybackQuality('default');
                } else {
                  applyPreferredQuality();
                }
              } catch (e) {}
            };

            window.__ytSetCaptions = function(enabled) {
              if (!player) return;
              try {
                if (enabled) {
                  if (player.loadModule) player.loadModule('captions');
                  if (player.loadModule) player.loadModule('cc');
                } else {
                  if (player.unloadModule) player.unloadModule('captions');
                  if (player.unloadModule) player.unloadModule('cc');
                }
              } catch (e) {}
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}

private fun destroyCleanPlayerWebView(webView: WebView?, rendererAlreadyGone: Boolean) {
    if (webView == null) return
    try {
        if (!rendererAlreadyGone) webView.stopLoading()
    } catch (_: Exception) {
    }
    try {
        webView.removeJavascriptInterface("YouTubeBridge")
        webView.webChromeClient = null
        webView.webViewClient = object : WebViewClient() {}
    } catch (_: Exception) {
    }
    if (!rendererAlreadyGone) {
        try {
            webView.loadUrl("about:blank")
            webView.onPause()
        } catch (_: Exception) {
        }
    }
    try {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeAllViews()
        webView.destroy()
    } catch (_: Exception) {
    }
}

private fun formatSeconds(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private fun formatRate(rate: Float): String {
    return if (rate % 1f == 0f) "${rate.toInt()}x" else "${rate}x"
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
