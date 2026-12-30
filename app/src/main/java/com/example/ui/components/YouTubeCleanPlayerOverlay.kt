package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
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
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantLavender
import com.example.util.SmartInputRouter
import java.util.Locale

private const val YT_PLAYER_TAG = "YouTubeCleanPlayer"
private const val YT_EMBED_ORIGIN = "https://www.youtube-nocookie.com"
private val YT_STAGE_BG = Color(0xFF07090F)
private val YT_CARD_BG = Color(0xFF131722)
private val YT_TEXT_PRIMARY = Color(0xFFF4F6FA)
private val YT_TEXT_SECONDARY = Color(0xFF9EA7BD)
private val YT_BORDER = Color(0xFF262C3F)

/**
 * Distraction-free YouTube video player powered by the official YouTube IFrame Player API
 * (https://www.youtube.com/iframe_api). Shows only the video player and clean native controls —
 * no feeds, comments, Shorts, or website chrome.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeCleanPlayerOverlay(
    videoUrl: String,
    onClose: () -> Unit,
    onDownloadClick: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hostView = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val originalOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val videoId = remember(videoUrl) { SmartInputRouter.extractYouTubeVideoId(videoUrl) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var lastCrashAtMs by remember { mutableStateOf(0L) }
    var isDisposed by remember { mutableStateOf(false) }

    // Player states synced from YT.Player via YouTubeBridge
    var isReady by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var videoTitle by remember { mutableStateOf("") }
    var currentSeconds by remember { mutableFloatStateOf(0f) }
    var durationSeconds by remember { mutableFloatStateOf(0f) }
    var sliderDragSeconds by remember { mutableStateOf<Float?>(null) }
    var playbackRate by remember { mutableFloatStateOf(1f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var playerErrorText by remember { mutableStateOf<String?>(null) }

    fun execJs(script: String) {
        if (isDisposed) return
        try {
            webViewRef?.evaluateJavascript(script, null)
        } catch (_: Exception) {
        }
    }

    fun applyFullscreen(fullscreen: Boolean) {
        isFullscreen = fullscreen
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

    DisposableEffect(isPlaying) {
        val prev = hostView.keepScreenOn
        if (isPlaying) hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = prev }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (isDisposed) return@LifecycleEventObserver
            val wv = webViewRef ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        execJs("if (window.__ytPause) window.__ytPause();")
                        wv.onPause()
                    }
                    Lifecycle.Event.ON_RESUME -> wv.onResume()
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            isDisposed = true
            hostView.keepScreenOn = false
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
        if (isFullscreen) {
            applyFullscreen(false)
        } else {
            onClose()
        }
    }

    val htmlContent = remember(videoId) {
        if (videoId != null) buildYouTubeIFrameHtml(videoId) else ""
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(YT_STAGE_BG)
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
                            tint = YT_TEXT_PRIMARY
                        )
                    }

                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = videoTitle.ifBlank { "YouTube Video" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = YT_TEXT_PRIMARY,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                playerErrorText != null -> "Playback notice"
                                isBuffering -> "Buffering..."
                                isPlaying -> "Playing • Clean Mode"
                                isReady -> "Paused"
                                else -> "Loading player..."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) AccentCyan else YT_TEXT_SECONDARY,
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
                            tint = YT_TEXT_SECONDARY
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

            // Video Player Stage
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
                            color = YT_TEXT_PRIMARY,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    key(webViewKey, videoId) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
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
                                            fun onReady(title: String, duration: Float) {
                                                post {
                                                    if (isDisposed) return@post
                                                    isReady = true
                                                    isBuffering = false
                                                    playerErrorText = null
                                                    if (title.isNotBlank()) videoTitle = title
                                                    if (duration > 0f) durationSeconds = duration
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onStateChanged(state: Int, title: String) {
                                                // YT.PlayerState: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
                                                post {
                                                    if (isDisposed) return@post
                                                    if (title.isNotBlank()) videoTitle = title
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
                                            fun onProgress(current: Float, duration: Float) {
                                                post {
                                                    if (isDisposed) return@post
                                                    if (current >= 0f) currentSeconds = current
                                                    if (duration > 0f) durationSeconds = duration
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
                                            // Keep user inside the clean player; external clicks open in our browser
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
                            }
                        )
                    }

                    // Initial loading spinner overlay
                    if (isBuffering && playerErrorText == null && !isReady) {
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
                                .background(YT_STAGE_BG.copy(alpha = 0.94f))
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
                                    color = YT_TEXT_PRIMARY,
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
                                        border = BorderStroke(1.dp, YT_BORDER),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = YT_TEXT_PRIMARY),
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
                                            contentColor = YT_STAGE_BG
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

                    // Compact exit-fullscreen button when in landscape fullscreen
                    if (isFullscreen) {
                        Surface(
                            onClick = { applyFullscreen(false) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(48.dp)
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
                }
            }

            // Sleek Custom Native Control Deck (Only shown in portrait below video — zero clutter!)
            if (!isFullscreen && videoId != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = YT_CARD_BG,
                        border = BorderStroke(1.dp, YT_BORDER),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    inactiveTrackColor = YT_BORDER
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
                                    color = YT_TEXT_PRIMARY
                                )
                                Text(
                                    text = formatSeconds(durationSeconds),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = YT_TEXT_SECONDARY
                                )
                            }

                            // Primary Transport Row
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
                                        tint = YT_TEXT_PRIMARY,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                Surface(
                                    onClick = { execJs("if (window.__ytPlayPause) window.__ytPlayPause();") },
                                    shape = CircleShape,
                                    color = AccentCyan,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .testTag("yt_player_play_pause_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBuffering && isReady) {
                                            CircularProgressIndicator(
                                                color = YT_STAGE_BG,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = YT_STAGE_BG,
                                                modifier = Modifier.size(32.dp)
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
                                        tint = YT_TEXT_PRIMARY,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            // Secondary Utility Row (Mute, Speed, Fullscreen)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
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
                                        tint = if (isMuted) Color(0xFFFB7185) else YT_TEXT_SECONDARY
                                    )
                                }

                                Box {
                                    Surface(
                                        onClick = { showSpeedMenu = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = YT_STAGE_BG,
                                        border = BorderStroke(1.dp, YT_BORDER),
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                                color = YT_TEXT_PRIMARY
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
                                    onClick = { applyFullscreen(true) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("yt_player_fullscreen_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fullscreen,
                                        contentDescription = "Fullscreen landscape",
                                        tint = YT_TEXT_SECONDARY
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Clean Mode • Powered by YouTube IFrame Player API. Only the video plays here—without comments or feeds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = YT_TEXT_SECONDARY.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }
            }
        }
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

            function safeTitle() {
              try {
                var data = player && player.getVideoData ? player.getVideoData() : null;
                return (data && data.title) ? String(data.title) : '';
              } catch (e) { return ''; }
            }

            function startPolling() {
              if (pollTimer) clearInterval(pollTimer);
              pollTimer = setInterval(function() {
                try {
                  if (player && player.getCurrentTime && player.getDuration) {
                    var c = Number(player.getCurrentTime()) || 0;
                    var d = Number(player.getDuration()) || 0;
                    if (window.YouTubeBridge) window.YouTubeBridge.onProgress(c, d);
                  }
                } catch (e) {}
              }, 400);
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
                    if (window.YouTubeBridge) window.YouTubeBridge.onReady(safeTitle(), dur);
                    try { player.playVideo(); } catch (e) {}
                    startPolling();
                  },
                  onStateChange: function(ev) {
                    if (window.YouTubeBridge) window.YouTubeBridge.onStateChanged(ev.data, safeTitle());
                  },
                  onPlaybackRateChange: function(ev) {
                    if (window.YouTubeBridge) window.YouTubeBridge.onRateChanged(Number(ev.data) || 1);
                  },
                  onError: function(ev) {
                    if (window.YouTubeBridge) window.YouTubeBridge.onError(Number(ev.data) || -1);
                  }
                }
              });
            }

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
