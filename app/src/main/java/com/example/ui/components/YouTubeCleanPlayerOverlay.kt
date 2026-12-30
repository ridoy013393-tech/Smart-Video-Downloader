package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    onFetchVideoDetails: (suspend (String) -> Result<VideoDetails>)? = null,
    onFetchComments: (suspend (String) -> Result<List<VideoComment>>)? = null,
    onClose: () -> Unit,
    onDownloadClick: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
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
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val videoId = remember(videoUrl) { SmartInputRouter.extractYouTubeVideoId(videoUrl) }

    var webViewRef by remember { mutableStateOf<BackgroundCapableWebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var lastCrashAtMs by remember { mutableStateOf(0L) }
    var isDisposed by remember { mutableStateOf(false) }

    // Playback state synced from YouTube IFrame API
    var isReady by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var playerTitle by remember(videoId) { mutableStateOf(initialItem?.title.orEmpty()) }
    var currentSeconds by remember { mutableFloatStateOf(0f) }
    var durationSeconds by remember { mutableFloatStateOf(0f) }
    var sliderDragSeconds by remember { mutableStateOf<Float?>(null) }
    var playbackRate by remember { mutableFloatStateOf(1f) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    // New features: Audio-only background mode, Resolution selector, Fullscreen chrome toggle
    var isAudioOnly by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showFullscreenControls by remember { mutableStateOf(true) }
    var selectedQuality by remember { mutableStateOf("auto") }
    var activeQuality by remember { mutableStateOf("") }
    var availableQualities by remember { mutableStateOf<List<String>>(emptyList()) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var playerErrorText by remember { mutableStateOf<String?>(null) }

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
        showFullscreenControls = true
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
        webViewRef?.keepPlayingInBackground = next
        if (next) {
            if (isFullscreen) applyFullscreen(false)
            YouTubeAudioKeepAliveService.startOrUpdate(
                context = context,
                title = displayTitle,
                author = displayAuthor,
                isPlaying = isPlaying || isBuffering
            )
            Toast.makeText(
                context,
                "Audio Mode চালু — স্ক্রিন বন্ধ করলেও অডিও চলবে",
                Toast.LENGTH_SHORT
            ).show()
            if (!isPlaying && isReady) {
                execJs("if (window.__ytPlay) window.__ytPlay();")
            }
        } else {
            YouTubeAudioKeepAliveService.stop(context)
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
                }
            }
        }
        // Silently pre-fetch top comments so the preview card feels instant
        loadCommentsIfNeeded(force = false)
    }

    // Sync Audio Mode keep-alive notification metadata & play/pause state
    LaunchedEffect(isAudioOnly, isPlaying, displayTitle, displayAuthor) {
        webViewRef?.keepPlayingInBackground = isAudioOnly
        if (isAudioOnly) {
            YouTubeAudioKeepAliveService.startOrUpdate(
                context = context,
                title = displayTitle,
                author = displayAuthor,
                isPlaying = isPlaying
            )
        }
    }

    // Hook notification Play/Pause & Close buttons to this active player
    DisposableEffect(Unit) {
        val listener = object : YouTubeAudioKeepAliveService.ControlListener {
            override fun onTogglePlayPause() {
                hostView.post {
                    execJs("if (window.__ytPlayPause) window.__ytPlayPause();")
                }
            }

            override fun onClose() {
                hostView.post {
                    isAudioOnly = false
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

    // Manage AudioFocus cleanly so calls pause playback gracefully
    DisposableEffect(isPlaying, isAudioOnly) {
        val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                execJs("if (window.__ytPause) window.__ytPause();")
            }
        }
        var focusRequest: AudioFocusRequest? = null
        if (isPlaying && audioManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(if (isAudioOnly) AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_MOVIE)
                                .build()
                        )
                        .setOnAudioFocusChangeListener(focusListener)
                        .build()
                    focusRequest = req
                    audioManager.requestAudioFocus(req)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.requestAudioFocus(
                        focusListener,
                        AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN
                    )
                }
            } catch (_: Exception) {
            }
        }
        onDispose {
            if (audioManager != null) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.abandonAudioFocus(focusListener)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    // Keep screen on ONLY in video mode (allow screen to lock cleanly in Audio Mode!)
    DisposableEffect(isPlaying, isAudioOnly) {
        val prev = hostView.keepScreenOn
        hostView.keepScreenOn = isPlaying && !isAudioOnly
        onDispose { hostView.keepScreenOn = prev }
    }

    // Auto-hide fullscreen overlay controls after 3.5 seconds while playing
    LaunchedEffect(isFullscreen, showFullscreenControls, isPlaying) {
        if (isFullscreen && showFullscreenControls && isPlaying) {
            delay(3500L)
            showFullscreenControls = false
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

    BackHandler {
        when {
            showQualityDialog -> showQualityDialog = false
            showCommentsSheet -> showCommentsSheet = false
            isFullscreen -> applyFullscreen(false)
            else -> onClose()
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
            .fillMaxSize()
            .background(YtStageBg)
            .testTag("youtube_clean_player_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isFullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
                )
        ) {
            // Minimal Top Header (hidden during landscape fullscreen)
            AnimatedVisibility(
                visible = !isFullscreen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("yt_player_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close player",
                            tint = YtTextPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = YtTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isAudioOnly && isPlaying -> "Audio Mode • Screen-Off Ready"
                                isAudioOnly -> "Audio Mode • Paused"
                                playerErrorText != null -> "Playback notice"
                                isBuffering -> "Buffering..."
                                isPlaying -> "Playing • $qualityChipLabel"
                                isReady -> "Paused"
                                else -> "Loading player..."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isAudioOnly && isPlaying -> Color(0xFF4ADE80)
                                isPlaying -> AccentCyan
                                else -> YtTextSecondary
                            },
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = { onOpenInBrowser(videoUrl) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("yt_player_browser_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInBrowser,
                            contentDescription = "Open in browser",
                            tint = YtTextSecondary
                        )
                    }

                    Surface(
                        onClick = { onDownloadClick(videoUrl) },
                        shape = RoundedCornerShape(14.dp),
                        color = ElegantLavender.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("yt_player_download_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Download video",
                                tint = ElegantLavender,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Video / Audio Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isFullscreen) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.aspectRatio(16f / 9f)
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
                                                        2, 0, 5 -> {
                                                            isPlaying = false
                                                            isBuffering = false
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
                                                    if (current >= 0f) currentSeconds = current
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
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                                    Text(
                                        text = "স্ক্রিন লক করলেও বা অন্য অ্যাপে গেলেও অডিও চলবে।",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = YtTextSecondary
                                    )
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

                    // Fullscreen edge-to-edge tap-to-toggle control overlay (Zero app bottom bar leak!)
                    if (isFullscreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    showFullscreenControls = !showFullscreenControls
                                }
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showFullscreenControls,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                ) {
                                    // Top Fullscreen Bar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.TopCenter)
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Surface(
                                            onClick = { showQualityDialog = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.Black.copy(alpha = 0.65f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.HighQuality,
                                                    contentDescription = "Quality",
                                                    tint = AccentCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = qualityChipLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            onClick = { toggleAudioOnlyMode() },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Headphones,
                                                    contentDescription = "Audio Mode",
                                                    tint = Color(0xFF4ADE80),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            onClick = { applyFullscreen(false) },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("yt_fullscreen_exit_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.FullscreenExit,
                                                    contentDescription = "Exit fullscreen",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Center Fullscreen Transport
                                    Row(
                                        modifier = Modifier.align(Alignment.Center),
                                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(-10);") },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier.size(52.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(26.dp))
                                            }
                                        }
                                        Surface(
                                            onClick = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                                            shape = CircleShape,
                                            color = AccentCyan,
                                            modifier = Modifier.size(64.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                                    tint = YtStageBg,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(10);") },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier.size(52.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(26.dp))
                                            }
                                        }
                                    }

                                    // Bottom Fullscreen Seek Bar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val displayPos = sliderDragSeconds ?: currentSeconds
                                        val safeMax = durationSeconds.coerceAtLeast(1f)
                                        Text(
                                            text = formatSeconds(displayPos),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = Color.White
                                        )
                                        Slider(
                                            value = displayPos.coerceIn(0f, safeMax),
                                            onValueChange = { sliderDragSeconds = it },
                                            onValueChangeFinished = {
                                                val target = sliderDragSeconds ?: currentSeconds
                                                sliderDragSeconds = null
                                                currentSeconds = target
                                                execJs("if (window.__ytSeekTo) window.__ytSeekTo($target);")
                                            },
                                            valueRange = 0f..safeMax,
                                            colors = SliderDefaults.colors(
                                                thumbColor = AccentCyan,
                                                activeTrackColor = AccentCyan,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatSeconds(durationSeconds),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Scrollable Portrait Control Deck + Stats + Action Chips + Comments Preview
            if (!isFullscreen && videoId != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Compact Control Deck
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = YtCardBg,
                        border = BorderStroke(1.dp, YtBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val displayPos = sliderDragSeconds ?: currentSeconds
                            val safeMax = durationSeconds.coerceAtLeast(1f)

                            Slider(
                                value = displayPos.coerceIn(0f, safeMax),
                                onValueChange = { sliderDragSeconds = it },
                                onValueChangeFinished = {
                                    val target = sliderDragSeconds ?: currentSeconds
                                    sliderDragSeconds = null
                                    currentSeconds = target
                                    execJs("if (window.__ytSeekTo) window.__ytSeekTo($target);")
                                },
                                valueRange = 0f..safeMax,
                                colors = SliderDefaults.colors(
                                    thumbColor = AccentCyan,
                                    activeTrackColor = AccentCyan,
                                    inactiveTrackColor = YtBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_player_seek_slider")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatSeconds(displayPos),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = YtTextPrimary
                                )
                                Text(
                                    text = formatSeconds(durationSeconds),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = YtTextSecondary
                                )
                            }

                            // Transport Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(-10);") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Replay10,
                                        contentDescription = "Back 10 seconds",
                                        tint = YtTextPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Surface(
                                    onClick = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                                    shape = CircleShape,
                                    color = if (isAudioOnly) Color(0xFF22C55E) else AccentCyan,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("yt_player_play_pause_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBuffering && isReady) {
                                            CircularProgressIndicator(
                                                color = YtStageBg,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = YtStageBg,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { execJs("if (window.__ytSeekBy) window.__ytSeekBy(10);") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forward10,
                                        contentDescription = "Forward 10 seconds",
                                        tint = YtTextPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            // Utility Row: Mute, Speed, Audio Toggle, Fullscreen
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val nextMute = !isMuted
                                        isMuted = nextMute
                                        execJs("if (window.__ytSetMute) window.__ytSetMute($nextMute);")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = if (isMuted) "Unmute" else "Mute",
                                        tint = if (isMuted) Color(0xFFFB7185) else YtTextSecondary
                                    )
                                }

                                Box {
                                    Surface(
                                        onClick = { showSpeedMenu = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = YtStageBg,
                                        border = BorderStroke(1.dp, YtBorder),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Speed,
                                                contentDescription = "Playback speed",
                                                tint = ElegantLavender,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = formatRate(playbackRate),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = YtTextPrimary
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false }
                                    ) {
                                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                                            DropdownMenuItem(
                                                text = { Text(formatRate(rate)) },
                                                onClick = {
                                                    showSpeedMenu = false
                                                    playbackRate = rate
                                                    execJs("if (window.__ytSetRate) window.__ytSetRate($rate);")
                                                }
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { toggleAudioOnlyMode() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("yt_player_audio_icon_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isAudioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                                        contentDescription = if (isAudioOnly) "Switch to video" else "Audio mode (screen off)",
                                        tint = if (isAudioOnly) Color(0xFF4ADE80) else YtTextSecondary
                                    )
                                }

                                IconButton(
                                    onClick = { applyFullscreen(true) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("yt_player_fullscreen_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fullscreen,
                                        contentDescription = "Fullscreen landscape",
                                        tint = YtTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Video Title, Channel, Views, Likes, Comment Count, Description & Action Chips
                    YouTubePlayerDetailsCard(
                        title = displayTitle,
                        author = displayAuthor,
                        viewCountText = detailsState?.viewCountText.orEmpty(),
                        likeCountText = detailsState?.likeCountText.orEmpty(),
                        commentCountText = detailsState?.commentCountText.orEmpty(),
                        publishedText = detailsState?.publishedText.orEmpty(),
                        description = detailsState?.description.orEmpty(),
                        isAudioOnly = isAudioOnly,
                        qualityLabel = qualityChipLabel,
                        onToggleAudioMode = { toggleAudioOnlyMode() },
                        onOpenQualityPicker = { showQualityDialog = true },
                        onOpenComments = {
                            showCommentsSheet = true
                            loadCommentsIfNeeded(force = false)
                        },
                        onDownload = { onDownloadClick(videoUrl) },
                        onShare = { shareVideo() },
                        onOpenInBrowser = { onOpenInBrowser(videoUrl) }
                    )

                    // Comments Preview Card (taps open full comments panel)
                    YouTubeCommentsPreviewCard(
                        commentCountText = detailsState?.commentCountText.orEmpty(),
                        commentsState = commentsState,
                        onOpenComments = {
                            showCommentsSheet = true
                            loadCommentsIfNeeded(force = false)
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }

        // Slide-up Real Comments Sheet Panel
        AnimatedVisibility(
            visible = showCommentsSheet && !isFullscreen,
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
              if (!player || !preferredQuality || preferredQuality === 'auto') return;
              try {
                if (player.setPlaybackQualityRange) {
                  player.setPlaybackQualityRange(preferredQuality, preferredQuality);
                }
                if (player.setPlaybackQuality) {
                  player.setPlaybackQuality(preferredQuality);
                }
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
