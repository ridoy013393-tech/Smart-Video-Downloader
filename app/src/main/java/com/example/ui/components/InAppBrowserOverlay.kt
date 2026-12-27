package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MediaType
import com.example.ui.AnalysisUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantErrorContainer
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantOnErrorContainer
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.SmartInputIntent
import com.example.util.SmartInputRouter
import kotlinx.coroutines.launch

private data class QuickSite(
    val label: String,
    val url: String
)

private val QUICK_SITES = listOf(
    QuickSite("YouTube", "https://m.youtube.com"),
    QuickSite("TikTok", "https://www.tiktok.com"),
    QuickSite("Facebook", "https://m.facebook.com"),
    QuickSite("Instagram", "https://www.instagram.com"),
    QuickSite("Google", "https://www.google.com")
)

private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private const val SPA_WATCHER_JS = """
(function() {
  if (window.__svdWatcherInstalled) return;
  window.__svdWatcherInstalled = true;
  var lastUrl = '';
  var lastMedia = '';
  function report() {
    try {
      var href = window.location.href || '';
      if (href && href !== lastUrl) {
        lastUrl = href;
        if (window.SvdBridge && window.SvdBridge.onUrlChanged) {
          window.SvdBridge.onUrlChanged(href);
        }
      }
      var vids = document.querySelectorAll('video');
      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        var src = v.currentSrc || v.src || '';
        if (!src) {
          var s = v.querySelector('source');
          if (s && s.src) src = s.src;
        }
        if (src && (src.indexOf('http://') === 0 || src.indexOf('https://') === 0) && src !== lastMedia) {
          lastMedia = src;
          if (window.SvdBridge && window.SvdBridge.onMediaFound) {
            window.SvdBridge.onMediaFound(src);
          }
        }
      }
    } catch (e) {}
  }
  window.addEventListener('popstate', report);
  window.addEventListener('hashchange', report);
  var origPush = history.pushState;
  history.pushState = function() {
    var r = origPush.apply(this, arguments);
    setTimeout(report, 150);
    return r;
  };
  var origReplace = history.replaceState;
  history.replaceState = function() {
    var r = origReplace.apply(this, arguments);
    setTimeout(report, 150);
    return r;
  };
  setInterval(report, 750);
  report();
})();
"""

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserOverlay(
    initialUrl: String,
    launchToken: Long,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val isAiTitleCleaning by viewModel.isAiTitleCleaning.collectAsStateWithLifecycle()

    var currentUrl by remember { mutableStateOf(SmartInputRouter.ensureHttpScheme(initialUrl)) }
    var addressText by remember { mutableStateOf(currentUrl) }
    var isAddressFocused by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    // Detected downloadable streams on the current page (for non-platform / generic video sites)
    val sniffedStreams = remember { mutableStateListOf<String>() }
    val sniffedSet = remember { linkedSetOf<String>() }

    // Bottom sheet for in-browser quality picking (keeps user inside browser!)
    var showDownloadSheet by remember { mutableStateOf(false) }
    var activeDownloadTargetUrl by remember { mutableStateOf("") }

    // Fullscreen HTML5 video custom view
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    // Detect if the current page is a downloadable video page OR has sniffed direct media
    val isCurrentPageDownloadable = remember(currentUrl) {
        SmartInputRouter.isDownloadableVideoPage(currentUrl)
    }
    val isKnownPlatform = remember(currentUrl) {
        SmartInputRouter.isKnownPlatformHost(currentUrl)
    }
    val hasDownloadableVideo = isCurrentPageDownloadable || (!isKnownPlatform && sniffedStreams.isNotEmpty())
    val detectedCount = when {
        isCurrentPageDownloadable -> 1
        !isKnownPlatform -> sniffedStreams.size
        else -> 0
    }

    fun updateSniffedForNewPage(newUrl: String) {
        if (!SmartInputRouter.isSafeWebUrl(newUrl)) return
        val oldDomain = SmartInputRouter.extractDisplayDomain(currentUrl)
        val newDomain = SmartInputRouter.extractDisplayDomain(newUrl)
        val urlChanged = newUrl != currentUrl
        if (urlChanged) {
            if (oldDomain != newDomain || newUrl.substringBefore("?") != currentUrl.substringBefore("?")) {
                sniffedSet.clear()
                sniffedStreams.clear()
            }
            currentUrl = newUrl
            if (!isAddressFocused) {
                addressText = newUrl
            }
        }
    }

    fun recordSniffedMedia(mediaUrl: String) {
        if (!SmartInputRouter.isSniffableMediaStream(mediaUrl)) return
        if (sniffedSet.add(mediaUrl)) {
            if (sniffedStreams.size < 8) {
                sniffedStreams.add(0, mediaUrl)
            }
        }
    }

    fun triggerAnalyzeInSheet(targetUrl: String) {
        activeDownloadTargetUrl = targetUrl
        showDownloadSheet = true
        viewModel.analyzeUrl(targetUrl)
    }

    fun navigateFromOmnibox(raw: String) {
        keyboardController?.hide()
        focusManager.clearFocus()
        when (val intent = SmartInputRouter.classify(raw)) {
            is SmartInputIntent.Empty -> Unit
            is SmartInputIntent.BatchDownload -> {
                onClose()
                viewModel.submitSmartInput(raw)
            }
            is SmartInputIntent.DirectDownload -> {
                triggerAnalyzeInSheet(intent.url)
            }
            is SmartInputIntent.OpenBrowser -> {
                if (SmartInputRouter.isSafeWebUrl(intent.url)) {
                    sniffedSet.clear()
                    sniffedStreams.clear()
                    currentUrl = intent.url
                    addressText = intent.url
                    webViewRef.value?.loadUrl(intent.url)
                }
            }
        }
    }

    // Load a new URL when re-launched from Home with a fresh token
    LaunchedEffect(launchToken) {
        val safeUrl = SmartInputRouter.ensureHttpScheme(initialUrl)
        if (SmartInputRouter.isSafeWebUrl(safeUrl)) {
            sniffedSet.clear()
            sniffedStreams.clear()
            currentUrl = safeUrl
            addressText = safeUrl
            webViewRef.value?.loadUrl(safeUrl)
        }
    }

    // Lifecycle pause/resume for WebView (stops video audio when app goes to background)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef.value ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Proper WebView cleanup on exit
    DisposableEffect(Unit) {
        onDispose {
            try {
                fullscreenCallback?.onCustomViewHidden()
            } catch (_: Exception) {
            }
            fullscreenView = null
            fullscreenCallback = null
            webViewRef.value?.apply {
                stopLoading()
                removeJavascriptInterface("SvdBridge")
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
            webViewRef.value = null
        }
    }

    // Handle Android Back button cleanly
    BackHandler {
        when {
            showDownloadSheet -> showDownloadSheet = false
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenView = null
                fullscreenCallback = null
            }
            webViewRef.value?.canGoBack() == true -> {
                webViewRef.value?.goBack()
            }
            else -> onClose()
        }
    }

    // Subtle pulse animation when a downloadable video is detected
    val infiniteTransition = rememberInfiniteTransition(label = "dl_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dl_pulse_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("in_app_browser_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Browser Address & Control Bar
            Surface(
                color = ElegantDarkSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Close Browser button (returns to Home)
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("browser_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close browser",
                                tint = ElegantTextPrimary
                            )
                        }

                        // Back button
                        IconButton(
                            onClick = {
                                if (webViewRef.value?.canGoBack() == true) {
                                    webViewRef.value?.goBack()
                                }
                            },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("browser_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                tint = if (canGoBack) ElegantTextPrimary else ElegantTextMuted.copy(alpha = 0.4f)
                            )
                        }

                        // Editable Smart Omnibox
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(
                                1.dp,
                                if (isAddressFocused) ElegantLavender else ElegantDarkBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (currentUrl.startsWith("https://", ignoreCase = true)) {
                                        Icons.Filled.Lock
                                    } else {
                                        Icons.Filled.Public
                                    },
                                    contentDescription = null,
                                    tint = if (isCurrentPageDownloadable) AccentCyan else ElegantTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (addressText.isEmpty()) {
                                        Text(
                                            text = "Search or paste link",
                                            color = ElegantTextMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = addressText,
                                        onValueChange = { addressText = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = ElegantTextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(ElegantLavender),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Go
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateFromOmnibox(addressText) }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { state ->
                                                isAddressFocused = state.isFocused
                                                if (!state.isFocused) {
                                                    addressText = currentUrl
                                                }
                                            }
                                            .testTag("browser_address_input")
                                    )
                                }
                                if (isAddressFocused && addressText.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .testTag("browser_clear_address_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        IconButton(
                                            onClick = { addressText = "" }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Clear,
                                                contentDescription = "Clear address",
                                                tint = ElegantTextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Forward button (only shown if forward history exists)
                        if (canGoForward) {
                            IconButton(
                                onClick = { webViewRef.value?.goForward() },
                                modifier = Modifier.testTag("browser_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Go forward",
                                    tint = ElegantTextPrimary
                                )
                            }
                        }

                        // Reload / Stop button
                        IconButton(
                            onClick = {
                                if (isLoading) {
                                    webViewRef.value?.stopLoading()
                                    isLoading = false
                                } else {
                                    webViewRef.value?.reload()
                                }
                            },
                            modifier = Modifier.testTag("browser_reload_button")
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                contentDescription = if (isLoading) "Stop loading" else "Reload",
                                tint = ElegantTextPrimary
                            )
                        }
                    }

                    // Quick Platform Shortcut Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeHost = SmartInputRouter.extractDisplayDomain(currentUrl)
                        QUICK_SITES.forEach { site ->
                            val siteHost = SmartInputRouter.extractDisplayDomain(site.url)
                            val isSelected = activeHost.contains(siteHost, ignoreCase = true)
                            Surface(
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    sniffedSet.clear()
                                    sniffedStreams.clear()
                                    currentUrl = site.url
                                    addressText = site.url
                                    webViewRef.value?.loadUrl(site.url)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) ElegantDeepPlum else ElegantDarkBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ElegantLavender.copy(alpha = 0.65f) else ElegantDarkBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .testTag("browser_quick_${site.label.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = site.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) ElegantLavender else ElegantTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Progress Bar
                    if (isLoading && pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            color = AccentCyan,
                            trackColor = ElegantDarkBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                        )
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = ElegantDarkBorder.copy(alpha = 0.6f))
                    }
                }
            }

            // Main WebView Container + Floating VidMate-Style Download Button
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.parseColor("#0B1221"))

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                mediaPlaybackRequiresUserGesture = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                userAgentString = MOBILE_CHROME_UA
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }

                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onUrlChanged(url: String) {
                                        if (SmartInputRouter.isSafeWebUrl(url)) {
                                            post { updateSniffedForNewPage(url) }
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onMediaFound(mediaUrl: String) {
                                        if (SmartInputRouter.isSniffableMediaStream(mediaUrl)) {
                                            post { recordSniffedMedia(mediaUrl) }
                                        }
                                    }
                                },
                                "SvdBridge"
                            )

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    // Keep HTTP/HTTPS strictly inside the in-app browser
                                    if (SmartInputRouter.isSafeWebUrl(url)) {
                                        return false
                                    }
                                    // Block intent://, youtube://, tiktok://, market:// redirects so users stay in browser
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isLoading = true
                                    url?.let { updateSniffedForNewPage(it) }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    url?.let { updateSniffedForNewPage(it) }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    pageProgress = 100
                                    url?.let { updateSniffedForNewPage(it) }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    // Inject SPA navigation & <video> watcher
                                    view?.evaluateJavascript(SPA_WATCHER_JS, null)
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): android.webkit.WebResourceResponse? {
                                    val url = request?.url?.toString()
                                    if (url != null && SmartInputRouter.isSniffableMediaStream(url)) {
                                        view?.post { recordSniffedMedia(url) }
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    pageProgress = newProgress
                                    isLoading = newProgress < 100
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (view == null) return
                                    fullscreenView = view
                                    fullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    fullscreenView = null
                                    fullscreenCallback = null
                                }
                            }

                            webViewRef.value = this
                            loadUrl(currentUrl)
                        }
                    }
                )

                // VidMate-Style Floating Download Button
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 22.dp)
                ) {
                    val activeScale = if (hasDownloadableVideo) pulseScale else 1f
                    Surface(
                        onClick = {
                            if (isCurrentPageDownloadable) {
                                triggerAnalyzeInSheet(currentUrl)
                            } else if (!isKnownPlatform && sniffedStreams.isNotEmpty()) {
                                if (sniffedStreams.size == 1) {
                                    triggerAnalyzeInSheet(sniffedStreams.first())
                                } else {
                                    activeDownloadTargetUrl = ""
                                    showDownloadSheet = true
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    "আগে যেকোনো একটি ভিডিও চালু করুন, তারপর ডাউনলোড বাটনে ট্যাপ করুন।",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = CircleShape,
                        shadowElevation = if (hasDownloadableVideo) 10.dp else 4.dp,
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = if (hasDownloadableVideo) 1.5.dp else 1.dp,
                            color = if (hasDownloadableVideo) Color.White.copy(alpha = 0.7f) else ElegantDarkBorder
                        ),
                        modifier = Modifier
                            .scale(activeScale)
                            .height(58.dp)
                            .testTag("browser_floating_download_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    if (hasDownloadableVideo) {
                                        Brush.linearGradient(
                                            listOf(AccentCyan, ElegantLavender)
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                ElegantDarkSurface.copy(alpha = 0.88f),
                                                ElegantDarkCard.copy(alpha = 0.88f)
                                            )
                                        )
                                    }
                                )
                                .padding(horizontal = if (hasDownloadableVideo) 18.dp else 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Download video",
                                    tint = if (hasDownloadableVideo) ElegantDarkBg else ElegantTextSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                                if (hasDownloadableVideo) {
                                    Text(
                                        text = if (detectedCount > 1) "Download ($detectedCount)" else "Download",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = ElegantDarkBg,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen HTML5 video view overlay (when user maximizes a video inside WebView)
        AnimatedVisibility(
            visible = fullscreenView != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150))
        ) {
            fullscreenView?.let { customView ->
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (customView.parent as? ViewGroup)?.removeView(customView)
                            addView(
                                customView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                )
            }
        }

        // In-Browser Quality Picker Bottom Sheet (so users pick HD/SD/MP3 without leaving the video!)
        if (showDownloadSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showDownloadSheet = false },
                sheetState = sheetState,
                containerColor = ElegantDarkSurface,
                contentColor = ElegantTextPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Case 1: Multiple sniffed direct streams on generic website
                    if (activeDownloadTargetUrl.isBlank() && sniffedStreams.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideoLibrary,
                                contentDescription = null,
                                tint = AccentCyan
                            )
                            Text(
                                text = "Detected Videos (${sniffedStreams.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                        }
                        sniffedStreams.forEachIndexed { index, streamUrl ->
                            Surface(
                                onClick = { triggerAnalyzeInSheet(streamUrl) },
                                shape = RoundedCornerShape(14.dp),
                                color = ElegantDarkCard,
                                border = BorderStroke(1.dp, ElegantDarkBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = null,
                                        tint = AccentCyan
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Detected Video #${index + 1}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = ElegantTextPrimary
                                        )
                                        Text(
                                            text = streamUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElegantTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Case 2: Analyzing or showing VideoResultCard for the active video URL
                        when (val state = analysisState) {
                            is AnalysisUiState.Loading, is AnalysisUiState.Idle -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = AccentCyan,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "ভিডিও কোয়ালিটি চেক করা হচ্ছে...",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ElegantTextPrimary
                                    )
                                    Text(
                                        text = SmartInputRouter.extractDisplayDomain(activeDownloadTargetUrl),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ElegantTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            is AnalysisUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ElegantErrorContainer,
                                    border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = ElegantError
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Could Not Extract Video",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ElegantOnErrorContainer
                                            )
                                        }
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElegantOnErrorContainer.copy(alpha = 0.9f)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.analyzeUrl(activeDownloadTargetUrl) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = ElegantError,
                                                    contentColor = ElegantErrorContainer
                                                ),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Try Again", fontWeight = FontWeight.Bold)
                                            }
                                            if (sniffedStreams.isNotEmpty() && isKnownPlatform) {
                                                Button(
                                                    onClick = { triggerAnalyzeInSheet(sniffedStreams.first()) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = ElegantDarkBg,
                                                        contentColor = ElegantTextPrimary
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text("Try Direct Stream")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is AnalysisUiState.Success -> {
                                VideoResultCard(
                                    metadata = state.metadata,
                                    initialFilter = MediaType.VIDEO,
                                    isCleaningTitle = isAiTitleCleaning,
                                    onAiCleanTitle = { rawTitle, onResult ->
                                        viewModel.cleanTitleWithAi(rawTitle, onResult)
                                    },
                                    onAiSummaryClick = { title, author, platform ->
                                        viewModel.summarizeVideoWithAi(title, author, platform)
                                    },
                                    onDownloadOptionClick = { updatedMetadata, option ->
                                        viewModel.startDownload(updatedMetadata, option)
                                        Toast.makeText(
                                            context,
                                            "ডাউনলোড শুরু হয়েছে! Downloads ট্যাবে প্রোগ্রেস দেখুন।",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        scope.launch {
                                            sheetState.hide()
                                            showDownloadSheet = false
                                        }
                                    }
                                )
                                Button(
                                    onClick = {
                                        showDownloadSheet = false
                                        onClose()
                                        onOpenDownloadsTab()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElegantDarkCard,
                                        contentColor = ElegantLavender
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "View Downloads Queue",
                                        fontWeight = FontWeight.SemiBold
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
