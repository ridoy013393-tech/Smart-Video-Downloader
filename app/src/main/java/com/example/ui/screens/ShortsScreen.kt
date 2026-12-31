package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.remote.FeedUiState
import com.example.data.remote.FeedVideoItem
import com.example.service.MediaPlaybackService
import com.example.service.YouTubeAudioKeepAliveService
import com.example.ui.MainViewModel
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantLavender
import kotlinx.coroutines.delay

private const val SHORTS_EMBED_ORIGIN = "https://www.youtube-nocookie.com"

/**
 * Full-bleed vertical swipe Shorts / Reels feed with inline auto-playing YouTube Shorts.
 * Plays directly inside each vertical page (never redirects to the main video player or audio mode).
 */
@Composable
fun ShortsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shortsState by viewModel.shortsFeedState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    var isMuted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Ensure background audio mode or main video overlay never interferes with Shorts playback
        YouTubeAudioKeepAliveService.stop(context)
        YouTubeAudioKeepAliveService.isAudioModePreferred = false
        MediaPlaybackService.instance?.pause()
        viewModel.closeYouTubeCleanPlayer()
        viewModel.ensureShortsFeedLoaded()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07080D))
            .testTag("shorts_screen")
    ) {
        when (val state = shortsState) {
            is FeedUiState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = ElegantLavender, strokeWidth = 3.dp)
                    Text(
                        text = "Shorts লোড হচ্ছে...",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is FeedUiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.message,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { viewModel.refreshShortsFeed() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantLavender,
                            contentColor = Color(0xFF090B12)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("আবার চেষ্টা করুন", fontWeight = FontWeight.Bold)
                    }
                }
            }
            is FeedUiState.Success -> {
                val videos = state.videos
                if (videos.isEmpty()) {
                    Text(
                        text = "কোনো Shorts পাওয়া যায়নি।",
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { videos.size })
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val item = videos[page]
                        val isFav = favorites.any { it.videoId == item.videoId }
                        val isActivePage = pagerState.settledPage == page
                        ShortCardPage(
                            item = item,
                            indexLabel = "${page + 1}/${videos.size}",
                            isActivePage = isActivePage,
                            isMuted = isMuted,
                            isFavorite = isFav,
                            onToggleSave = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.toggleFavoriteVideo(item)
                            },
                            onDownload = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openQuickDownloadSheet(
                                    url = item.watchUrl,
                                    titleHint = item.title,
                                    thumbnailHint = item.thumbnailUrl
                                )
                            },
                            onShare = {
                                runCatching {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${item.title}\n${item.watchUrl}")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Short"))
                                }
                            }
                        )
                    }
                }
            }
        }

        // Minimal floating Shorts top controls (Badge + Mute + Refresh)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = Color(0xFFFF3B30),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Shorts",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("shorts_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.refreshShortsFeed() },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("shorts_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Shorts",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortCardPage(
    item: FeedVideoItem,
    indexLabel: String,
    isActivePage: Boolean,
    isMuted: Boolean,
    isFavorite: Boolean,
    onToggleSave: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    var isPausedByUser by remember(item.videoId) { mutableStateOf(false) }
    var isPlaying by remember(item.videoId) { mutableStateOf(false) }
    var isBuffering by remember(item.videoId) { mutableStateOf(true) }
    var hasEmbedError by remember(item.videoId) { mutableStateOf(false) }
    var progressRatio by remember(item.videoId) { mutableFloatStateOf(0f) }
    var flashIcon by remember(item.videoId) { mutableStateOf<ImageVector?>(null) }

    LaunchedEffect(flashIcon) {
        if (flashIcon != null) {
            delay(550L)
            flashIcon = null
        }
    }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            isPlaying = false
            isBuffering = true
            isPausedByUser = false
            progressRatio = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080D))
            .testTag("short_page_${item.videoId}")
    ) {
        // Instant crisp thumbnail backdrop (stays visible until inline video starts playing)
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Dedicated inline vertical YouTube Shorts player ONLY for the currently settled page
        if (isActivePage && !hasEmbedError) {
            InlineShortWebViewPlayer(
                videoId = item.videoId,
                shouldPlay = !isPausedByUser,
                isMuted = isMuted,
                onPlayingChanged = { playing ->
                    isPlaying = playing
                    if (playing) isBuffering = false
                },
                onBufferingChanged = { buffering ->
                    isBuffering = buffering
                },
                onProgressChanged = { current, duration ->
                    if (duration > 0f) {
                        progressRatio = (current / duration).coerceIn(0f, 1f)
                    }
                },
                onError = {
                    hasEmbedError = true
                    isBuffering = false
                    isPlaying = false
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (isPlaying || isPausedByUser) 1f else 0f }
            )
        }

        // Transparent tap layer for clean Play / Pause toggle (never redirects to main player)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (hasEmbedError) {
                        hasEmbedError = false
                        isPausedByUser = false
                        isBuffering = true
                    } else {
                        isPausedByUser = !isPausedByUser
                        flashIcon = if (isPausedByUser) Icons.Filled.Pause else Icons.Filled.PlayArrow
                    }
                }
        )

        // Top & bottom cinematic gradient scrim for crisp text legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                    )
                )
        )

        // Subtle buffering spinner while loading the active Short
        if (isActivePage && isBuffering && !isPausedByUser && !hasEmbedError) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.9f),
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
            )
        }

        // Embed-error message with clean retry tap
        if (hasEmbedError) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "এই শর্ট ভিডিওটি এখানে প্লে করা যাচ্ছে না",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "ডাউনলোড করুন অথবা পরের ভিডিওতে সোয়াইপ করুন",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Crisp Play/Pause state indicator on tap or when paused
        AnimatedVisibility(
            visible = isPausedByUser || flashIcon != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = flashIcon ?: Icons.Filled.PlayArrow,
                        contentDescription = if (isPausedByUser) "Resume Short" else "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        // Right-side floating action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ShortRailButton(
                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                label = if (isFavorite) "Saved" else "Save",
                iconTint = if (isFavorite) Color(0xFFFF4D67) else Color.White,
                onClick = onToggleSave
            )
            ShortRailButton(
                icon = Icons.Filled.Download,
                label = "Save HD",
                iconTint = AccentCyan,
                onClick = onDownload
            )
            ShortRailButton(
                icon = Icons.Filled.Share,
                label = "Share",
                iconTint = Color.White,
                onClick = onShare
            )
        }

        // Bottom-left metadata overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 86.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ElegantLavender
                ) {
                    Text(
                        text = item.author.firstOrNull()?.uppercase() ?: "S",
                        color = Color(0xFF090B12),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = item.author.ifBlank { "Creator" },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = indexLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.viewCountText.isNotBlank()) {
                    Text(
                        text = item.viewCountText,
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (item.durationText.isNotBlank()) {
                    Text(
                        text = "• ${item.durationText}",
                        color = ElegantLavender,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Hairline bottom progress bar (GPU scaleX, zero layout thrash)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = progressRatio.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .background(Color(0xFFFF3B30))
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InlineShortWebViewPlayer(
    videoId: String,
    shouldPlay: Boolean,
    isMuted: Boolean,
    onPlayingChanged: (Boolean) -> Unit,
    onBufferingChanged: (Boolean) -> Unit,
    onProgressChanged: (Float, Float) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember(videoId) { mutableStateOf<WebView?>(null) }
    var isDisposed by remember(videoId) { mutableStateOf(false) }

    val html = remember(videoId) { buildShortIFrameHtml(videoId) }

    LaunchedEffect(shouldPlay, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        val js = if (shouldPlay) "if(window.__shortPlay)window.__shortPlay();" else "if(window.__shortPause)window.__shortPause();"
        wv.evaluateJavascript(js, null)
    }

    LaunchedEffect(isMuted, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        val js = if (isMuted) "if(window.__shortMute)window.__shortMute();" else "if(window.__shortUnmute)window.__shortUnmute();"
        wv.evaluateJavascript(js, null)
    }

    DisposableEffect(lifecycleOwner, videoId) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    wv.evaluateJavascript("if(window.__shortPause)window.__shortPause();", null)
                    wv.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    wv.onResume()
                    if (shouldPlay) {
                        wv.evaluateJavascript("if(window.__shortPlay)window.__shortPlay();", null)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isDisposed = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.let { wv ->
                try {
                    wv.evaluateJavascript("if(window.__shortPause)window.__shortPause();", null)
                    wv.loadUrl("about:blank")
                    wv.stopLoading()
                    wv.removeJavascriptInterface("ShortBridge")
                    wv.onPause()
                    wv.destroy()
                } catch (_: Exception) {
                }
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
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
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        return !url.startsWith(SHORTS_EMBED_ORIGIN)
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onState(state: Int) {
                            post {
                                if (isDisposed) return@post
                                when (state) {
                                    1 -> {
                                        onPlayingChanged(true)
                                        onBufferingChanged(false)
                                    }
                                    2, 5 -> {
                                        onPlayingChanged(false)
                                        onBufferingChanged(false)
                                    }
                                    3, -1 -> {
                                        onBufferingChanged(true)
                                    }
                                    0 -> {
                                        // Seamless Shorts loop
                                        evaluateJavascript("if(window.__shortReplay)window.__shortReplay();", null)
                                    }
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onProgress(current: Float, duration: Float) {
                            post {
                                if (isDisposed) return@post
                                onProgressChanged(current, duration)
                            }
                        }

                        @JavascriptInterface
                        fun onReady() {
                            post {
                                if (isDisposed) return@post
                                onBufferingChanged(false)
                                if (isMuted) {
                                    evaluateJavascript("if(window.__shortMute)window.__shortMute();", null)
                                } else {
                                    evaluateJavascript("if(window.__shortUnmute)window.__shortUnmute();", null)
                                }
                                if (shouldPlay) {
                                    evaluateJavascript("if(window.__shortPlay)window.__shortPlay();", null)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onError(code: Int) {
                            post {
                                if (isDisposed) return@post
                                onError()
                            }
                        }
                    },
                    "ShortBridge"
                )
                loadDataWithBaseURL(SHORTS_EMBED_ORIGIN, html, "text/html", "UTF-8", null)
                webViewRef = this
            }
        }
    )
}

private fun buildShortIFrameHtml(videoId: String): String {
    val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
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
              position: fixed;
              inset: 0;
              width: 100%;
              height: 100%;
            }
            iframe {
              width: 100% !important;
              height: 100% !important;
              border: 0;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var p = null;
            var timer = null;
            function onYouTubeIframeAPIReady() {
              p = new YT.Player('player', {
                videoId: '$safeId',
                host: 'https://www.youtube-nocookie.com',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  rel: 0,
                  modestbranding: 1,
                  playsinline: 1,
                  loop: 1,
                  playlist: '$safeId',
                  fs: 0,
                  iv_load_policy: 3,
                  disablekb: 1
                },
                events: {
                  onReady: function() {
                    try {
                      if (window.ShortBridge) window.ShortBridge.onReady();
                      if (p && p.playVideo) p.playVideo();
                      if (timer) clearInterval(timer);
                      timer = setInterval(function() {
                        try {
                          if (p && p.getCurrentTime && p.getDuration && window.ShortBridge) {
                            window.ShortBridge.onProgress(Number(p.getCurrentTime()) || 0, Number(p.getDuration()) || 0);
                          }
                        } catch(e) {}
                      }, 250);
                    } catch(e) {}
                  },
                  onStateChange: function(e) {
                    try {
                      if (window.ShortBridge) window.ShortBridge.onState(e.data);
                    } catch(err) {}
                  },
                  onError: function(e) {
                    try {
                      if (window.ShortBridge) window.ShortBridge.onError(e.data);
                    } catch(err) {}
                  }
                }
              });
            }
            window.__shortPlay = function() { try { if (p && p.playVideo) p.playVideo(); } catch(e) {} };
            window.__shortPause = function() { try { if (p && p.pauseVideo) p.pauseVideo(); } catch(e) {} };
            window.__shortReplay = function() { try { if (p) { p.seekTo(0, true); p.playVideo(); } } catch(e) {} };
            window.__shortMute = function() { try { if (p && p.mute) p.mute(); } catch(e) {} };
            window.__shortUnmute = function() { try { if (p && p.unMute) p.unMute(); } catch(e) {} };
          </script>
        </body>
        </html>
    """.trimIndent()
}

@Composable
private fun ShortRailButton(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.52f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
