package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.os.Message
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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

private const val UNIVERSAL_VIDEO_WATCHER_JS = """
(function() {
  if (window.__svdWatcherInstalled) {
    if (window.__svdReportNow) window.__svdReportNow();
    return;
  }
  window.__svdWatcherInstalled = true;
  var lastUrl = '';
  var lastPermalink = '';
  var lastActiveVideoUrl = '';
  var lastActiveIframe = '';
  var lastHasVideo = false;
  var lastIsPlaying = false;
  var lastPlayedEl = null;
  var lastPlayedAt = 0;
  var scrollTimer = null;

  function toAbs(u) {
    try {
      if (!u) return '';
      if (u.indexOf('blob:') === 0 || u.indexOf('data:') === 0) return '';
      if (u.indexOf('//') === 0) return window.location.protocol + u;
      if (u.indexOf('http://') === 0 || u.indexOf('https://') === 0) return u;
      return new URL(u, window.location.href).href;
    } catch (e) { return ''; }
  }

  function looksLikePrimaryVideoUrl(u) {
    if (!u) return false;
    var l = u.toLowerCase();
    if (l.indexOf('googlevideo.com') !== -1 || l.indexOf('doubleclick') !== -1 || l.indexOf('googlesyndication') !== -1) return false;
    if (l.indexOf('preroll') !== -1 || l.indexOf('midroll') !== -1 || l.indexOf('/ads/') !== -1 || l.indexOf('preview') !== -1 || l.indexOf('hover') !== -1 || l.indexOf('sprite') !== -1 || l.indexOf('thumb') !== -1) return false;
    if (l.indexOf('.jpg') !== -1 || l.indexOf('.png') !== -1 || l.indexOf('.webp') !== -1 || l.indexOf('.gif') !== -1 || l.indexOf('.svg') !== -1) return false;
    if (l.indexOf('.mp3') !== -1 || l.indexOf('.m4a') !== -1 || l.indexOf('.aac') !== -1 || l.indexOf('.wav') !== -1 || l.indexOf('.ogg') !== -1) return false;
    if (l.indexOf('.m4s') !== -1 || l.indexOf('init.mp4') !== -1 || l.indexOf('blank.mp4') !== -1 || l.indexOf('.ts?') !== -1 || l.indexOf('.vtt') !== -1 || l.indexOf('.key') !== -1) return false;
    if (l.indexOf('audio.m3u8') !== -1 || l.indexOf('subtitle') !== -1) return false;
    return l.indexOf('.m3u8') !== -1 ||
           l.indexOf('.mp4') !== -1 ||
           l.indexOf('.webm') !== -1 ||
           l.indexOf('.mov') !== -1 ||
           l.indexOf('.mkv') !== -1 ||
           l.indexOf('.flv') !== -1 ||
           l.indexOf('.3gp') !== -1 ||
           l.indexOf('mime=video/') !== -1;
  }

  function scoreVideoResource(u) {
    var l = u.toLowerCase();
    var s = 0;
    if (l.indexOf('master.m3u8') !== -1 || l.indexOf('playlist.m3u8') !== -1 || l.indexOf('manifest.m3u8') !== -1) s += 120;
    else if (l.indexOf('.m3u8') !== -1) {
      if (l.indexOf('chunklist') !== -1 || l.indexOf('index-v') !== -1 || l.indexOf('prog_index') !== -1) s += 45;
      else s += 95;
    } else if (l.indexOf('.mp4') !== -1) s += 80;
    else s += 60;
    return s;
  }

  function isVideoPermalink(u) {
    if (!u) return false;
    var l = u.toLowerCase();
    return l.indexOf('/watch?v=') !== -1 ||
           l.indexOf('/shorts/') !== -1 ||
           l.indexOf('/reel/') !== -1 ||
           l.indexOf('/reels/') !== -1 ||
           l.indexOf('/video/') !== -1 ||
           l.indexOf('/videos/') !== -1 ||
           l.indexOf('/p/') !== -1 ||
           l.indexOf('/status/') !== -1 ||
           l.indexOf('fb.watch/') !== -1 ||
           l.indexOf('youtu.be/') !== -1 ||
           l.indexOf('story.php') !== -1;
  }

  function findVisibleVideoPermalink(videoEl) {
    var cur = videoEl;
    var depth = 0;
    while (cur && depth < 10) {
      if (cur.querySelectorAll) {
        var links = cur.querySelectorAll('a[href]');
        for (var i = 0; i < links.length; i++) {
          var abs = toAbs(links[i].getAttribute('href'));
          if (isVideoPermalink(abs)) return abs;
        }
      }
      cur = cur.parentElement;
      depth++;
    }
    return '';
  }

  function findBestRecentHlsResource() {
    try {
      if (!window.performance || !window.performance.getEntriesByType) return '';
      var res = window.performance.getEntriesByType('resource');
      var bestUrl = '';
      var bestScore = -1;
      // Search newest first so the currently playing video wins over older ones!
      for (var r = res.length - 1; r >= Math.max(0, res.length - 60); r--) {
        var candidate = toAbs(res[r].name);
        if (!looksLikePrimaryVideoUrl(candidate)) continue;
        var s = scoreVideoResource(candidate);
        // Strongly prefer the most recent master playlist / video request
        if (s > bestScore) {
          bestScore = s;
          bestUrl = candidate;
          if (s >= 120) break;
        }
      }
      return bestUrl;
    } catch (e) {
      return '';
    }
  }

  function bindVideoListeners(v) {
    if (v.__svdBound) return;
    v.__svdBound = true;
    var markPlayed = function() {
      lastPlayedEl = v;
      lastPlayedAt = Date.now();
      setTimeout(report, 120);
    };
    v.addEventListener('play', markPlayed);
    v.addEventListener('playing', markPlayed);
    v.addEventListener('loadedmetadata', function() { setTimeout(report, 120); });
    v.addEventListener('pause', function() { setTimeout(report, 150); });
    v.addEventListener('volumechange', function() { setTimeout(report, 120); });
  }

  function report() {
    try {
      var href = window.location.href || '';
      if (href && href !== lastUrl) {
        lastUrl = href;
        lastPermalink = '';
        lastActiveVideoUrl = '';
        lastActiveIframe = '';
        lastIsPlaying = false;
        lastPlayedEl = null;
        lastPlayedAt = 0;
        if (window.SvdBridge && window.SvdBridge.onUrlChanged) {
          window.SvdBridge.onUrlChanged(href);
        }
      }

      // 1. Inspect <video> elements and select ONLY the single currently playing / centered active video
      var vids = document.querySelectorAll('video');
      var activeVideo = null;
      var bestScore = -1;
      var anyPlaying = false;
      var vh = window.innerHeight || 800;
      var vCenterY = vh / 2;

      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        bindVideoListeners(v);
        var rect = v.getBoundingClientRect();
        var visible = rect.width >= 100 && rect.height >= 70 && rect.bottom > 0 && rect.top < vh;
        if (!visible) continue;

        var isPlayingNow = !v.paused && !v.ended && v.readyState >= 2;
        if (isPlayingNow) anyPlaying = true;
        var isUnmuted = !v.muted && v.volume > 0;
        var areaScore = Math.min(200, (rect.width * rect.height) / 2500);
        var centerDist = Math.abs((rect.top + rect.bottom) / 2 - vCenterY);
        var centerBonus = Math.max(0, 100 - centerDist / 5);
        var score = (isPlayingNow ? 2000 : 0) +
                    (isPlayingNow && isUnmuted ? 600 : 0) +
                    (v === lastPlayedEl && (Date.now() - lastPlayedAt < 120000) ? 500 : 0) +
                    areaScore +
                    centerBonus;

        if (score > bestScore) {
          bestScore = score;
          activeVideo = v;
        }
      }

      var hasVisible = activeVideo !== null;
      var resolvedActiveUrl = '';
      var isDirectSrc = false;

      if (activeVideo) {
        var rawSrc = toAbs(activeVideo.currentSrc || activeVideo.src || '');
        if (!rawSrc) rawSrc = toAbs(activeVideo.getAttribute('data-src') || '');
        if (!rawSrc) {
          var sources = activeVideo.querySelectorAll('source');
          for (var j = 0; j < sources.length; j++) {
            var sUrl = toAbs(sources[j].getAttribute('src') || sources[j].getAttribute('data-src') || '');
            if (looksLikePrimaryVideoUrl(sUrl)) { rawSrc = sUrl; break; }
          }
        }
        if (rawSrc && looksLikePrimaryVideoUrl(rawSrc)) {
          resolvedActiveUrl = rawSrc;
          isDirectSrc = true;
        } else {
          // MSE / blob: player (JWPlayer, Video.js, Plyr, HLS.js) -> pick single newest master playlist!
          var bestRes = findBestRecentHlsResource();
          if (bestRes) {
            resolvedActiveUrl = bestRes;
            isDirectSrc = false;
          }
        }

        // Update permalink strictly for the ACTIVE video on feed pages
        if (!isVideoPermalink(href)) {
          var foundLink = findVisibleVideoPermalink(activeVideo);
          if (foundLink && foundLink !== lastPermalink) {
            lastPermalink = foundLink;
            if (window.SvdBridge && window.SvdBridge.onDetectedVideoPage) {
              window.SvdBridge.onDetectedVideoPage(foundLink);
            }
          }
        }
      } else {
        // 2. Fallback: canonical permalink if on a single-video page
        var canonical = document.querySelector('link[rel="canonical"], meta[property="og:url"]');
        if (canonical) {
          var cUrl = toAbs(canonical.getAttribute('href') || canonical.getAttribute('content'));
          if (isVideoPermalink(cUrl) && cUrl !== lastPermalink) {
            lastPermalink = cUrl;
            if (window.SvdBridge && window.SvdBridge.onDetectedVideoPage) {
              window.SvdBridge.onDetectedVideoPage(cUrl);
            }
          }
        }

        // 3. Fallback: single most centered visible <iframe> video player
        var iframes = document.querySelectorAll('iframe[src]');
        var bestIframe = '';
        var bestIframeDist = 99999;
        for (var f = 0; f < iframes.length; f++) {
          var ifrSrc = toAbs(iframes[f].getAttribute('src'));
          if (!ifrSrc) continue;
          var il = ifrSrc.toLowerCase();
          if ((il.indexOf('embed') !== -1 || il.indexOf('player') !== -1 || il.indexOf('video') !== -1) &&
              il.indexOf('doubleclick') === -1 && il.indexOf('ads') === -1 && il.indexOf('recaptcha') === -1 && il.indexOf('facebook.com/plugins/like') === -1) {
            var ir = iframes[f].getBoundingClientRect();
            if (ir.width >= 180 && ir.height >= 120 && ir.bottom > 0 && ir.top < vh) {
              var dist = Math.abs((ir.top + ir.bottom) / 2 - vCenterY);
              if (dist < bestIframeDist) {
                bestIframeDist = dist;
                bestIframe = ifrSrc;
              }
            }
          }
        }
        if (bestIframe) {
          hasVisible = true;
          if (bestIframe !== lastActiveIframe) {
            lastActiveIframe = bestIframe;
            if (window.SvdBridge && window.SvdBridge.onActiveIframe) {
              window.SvdBridge.onActiveIframe(bestIframe);
            }
          }
        }
      }

      if (resolvedActiveUrl && (resolvedActiveUrl !== lastActiveVideoUrl || anyPlaying !== lastIsPlaying)) {
        lastActiveVideoUrl = resolvedActiveUrl;
        lastIsPlaying = anyPlaying;
        if (window.SvdBridge && window.SvdBridge.onActivePlayingVideo) {
          window.SvdBridge.onActivePlayingVideo(resolvedActiveUrl, isDirectSrc, anyPlaying);
        }
      }

      if (hasVisible !== lastHasVideo) {
        lastHasVideo = hasVisible;
        if (window.SvdBridge && window.SvdBridge.onHasVideoElement) {
          window.SvdBridge.onHasVideoElement(hasVisible);
        }
      }
    } catch (e) {}
  }

  window.__svdReportNow = report;
  window.addEventListener('popstate', report);
  window.addEventListener('hashchange', report);
  window.addEventListener('scroll', function() {
    clearTimeout(scrollTimer);
    scrollTimer = setTimeout(report, 260);
  }, { passive: true });
  var origPush = history.pushState;
  history.pushState = function() { var r = origPush.apply(this, arguments); setTimeout(report, 150); return r; };
  var origReplace = history.replaceState;
  history.replaceState = function() { var r = origReplace.apply(this, arguments); setTimeout(report, 150); return r; };
  try {
    var obs = new MutationObserver(function() {
      clearTimeout(window.__svdMutT);
      window.__svdMutT = setTimeout(report, 320);
    });
    if (document.body) obs.observe(document.body, { childList: true, subtree: true });
  } catch (e) {}
  setInterval(report, 750);
  report();
})();
"""

private class BrowserPageState {
    @Volatile var generation: Long = 0L
}

private const val BROWSER_LOG_TAG = "InAppBrowser"

private fun destroyWebViewSafely(webView: WebView?, rendererAlreadyGone: Boolean = false) {
    if (webView == null) return
    try {
        if (!rendererAlreadyGone) {
            webView.stopLoading()
        }
    } catch (_: Exception) {
    }
    try {
        webView.removeJavascriptInterface("SvdBridge")
    } catch (_: Exception) {
    }
    try {
        webView.setDownloadListener(null)
        webView.webChromeClient = null
        webView.webViewClient = object : WebViewClient() {}
    } catch (_: Exception) {
    }
    if (!rendererAlreadyGone) {
        try {
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.onPause()
        } catch (_: Exception) {
        }
    }
    try {
        (webView.parent as? ViewGroup)?.removeView(webView)
    } catch (_: Exception) {
    }
    try {
        webView.removeAllViews()
        webView.destroy()
    } catch (_: Exception) {
    }
}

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
    var pageTitle by remember { mutableStateOf("") }
    var addressText by remember { mutableStateOf(currentUrl) }
    var isAddressFocused by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    // Thread-safe page generation to prevent stale background intercepts leaking across pages
    val pageState = remember { BrowserPageState() }

    // Strictly SINGLE active playing video state (no multi-file dump!)
    var domDetectedVideoUrl by remember { mutableStateOf<String?>(null) }
    var activeDirectVideoUrl by remember { mutableStateOf<String?>(null) }
    var activeIsPlaying by remember { mutableStateOf(false) }
    var activeSniffedUrl by remember { mutableStateOf<String?>(null) }
    var activeSniffedScore by remember { mutableIntStateOf(-1) }
    var activeSniffedAtMs by remember { mutableStateOf(0L) }
    var activeIframeUrl by remember { mutableStateOf<String?>(null) }
    var hasVisibleVideoOnPage by remember { mutableStateOf(false) }

    // In-browser Video Quality Picker Sheet
    var showDownloadSheet by remember { mutableStateOf(false) }
    var activeDownloadTargetUrl by remember { mutableStateOf("") }

    // Fullscreen HTML5 video custom view
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var lastRendererCrashAtMs by remember { mutableStateOf(0L) }
    var isDisposed by remember { mutableStateOf(false) }
    var lastHandledLaunchToken by remember { mutableStateOf(launchToken) }

    val isCurrentPageDownloadable = remember(currentUrl) {
        SmartInputRouter.isDownloadableVideoPage(currentUrl)
    }
    val isDomPermalinkDownloadable = remember(domDetectedVideoUrl) {
        val u = domDetectedVideoUrl
        !u.isNullOrBlank() && SmartInputRouter.isDownloadableVideoPage(u)
    }
    val isKnownPlatform = remember(currentUrl) {
        SmartInputRouter.isKnownPlatformHost(currentUrl)
    }

    val primaryPageVideoUrl = when {
        isCurrentPageDownloadable -> currentUrl
        isDomPermalinkDownloadable -> domDetectedVideoUrl
        else -> null
    }

    // Strictly pick the ONE exact video currently playing
    val singlePlayingVideoUrl: String? = when {
        isKnownPlatform && primaryPageVideoUrl != null -> primaryPageVideoUrl
        !activeDirectVideoUrl.isNullOrBlank() -> activeDirectVideoUrl
        !activeSniffedUrl.isNullOrBlank() -> activeSniffedUrl
        !primaryPageVideoUrl.isNullOrBlank() -> primaryPageVideoUrl
        else -> null
    }

    val hasDownloadableVideo = singlePlayingVideoUrl != null ||
        hasVisibleVideoOnPage ||
        !activeIframeUrl.isNullOrBlank()

    fun clearPageDetections() {
        pageState.generation += 1L
        domDetectedVideoUrl = null
        activeDirectVideoUrl = null
        activeIsPlaying = false
        activeSniffedUrl = null
        activeSniffedScore = -1
        activeSniffedAtMs = 0L
        activeIframeUrl = null
        hasVisibleVideoOnPage = false
    }

    fun updateUrlState(newUrl: String) {
        if (!SmartInputRouter.isSafeWebUrl(newUrl)) return
        if (newUrl != currentUrl) {
            // Clear detections on ANY URL change including query params (e.g. ?v=1 -> ?v=2)!
            val oldClean = currentUrl.substringBefore("#")
            val newClean = newUrl.substringBefore("#")
            if (oldClean != newClean) {
                clearPageDetections()
            }
            currentUrl = newUrl
            if (!isAddressFocused) {
                addressText = newUrl
            }
        }
    }

    fun recordSniffedCandidate(mediaUrl: String, fromActiveJs: Boolean = false) {
        if (!SmartInputRouter.isSniffableMediaStream(mediaUrl)) return
        val score = SmartInputRouter.scoreSniffedVideoCandidate(mediaUrl)
        if (score <= 0) return
        val now = System.currentTimeMillis()

        val shouldReplace = when {
            activeSniffedUrl == null -> true
            activeSniffedUrl == mediaUrl -> false
            fromActiveJs -> true
            // Prefer master HLS playlist over sub-variant or direct clip
            score > activeSniffedScore + 10 -> true
            // If user scrolled/switched to a new video of similar type (master playlist or MP4), replace with the newest playing stream!
            score >= activeSniffedScore - 5 && (now - activeSniffedAtMs > 1800L) -> true
            else -> false
        }

        if (shouldReplace) {
            activeSniffedUrl = mediaUrl
            activeSniffedScore = score
            activeSniffedAtMs = now
        }
    }

    fun getCookiesFor(targetUrl: String): String? {
        return try {
            CookieManager.getInstance()?.getCookie(targetUrl)
                ?: CookieManager.getInstance()?.getCookie(currentUrl)
        } catch (_: Exception) {
            null
        }
    }

    fun loadInBrowser(url: String) {
        val safeUrl = SmartInputRouter.ensureHttpScheme(url)
        if (!SmartInputRouter.isSafeWebUrl(safeUrl)) return
        loadErrorMessage = null
        clearPageDetections()
        currentUrl = safeUrl
        addressText = safeUrl
        webViewRef.value?.let { wv ->
            try {
                if (!isDisposed) wv.loadUrl(safeUrl)
            } catch (_: Exception) {
            }
        }
    }

    fun triggerAnalyzeVideoInSheet(targetUrl: String) {
        activeDownloadTargetUrl = targetUrl
        showDownloadSheet = true
        viewModel.analyzeUrl(
            url = targetUrl,
            refererUrl = currentUrl,
            cookieHeader = getCookiesFor(targetUrl)
        )
    }

    fun openSmartVideoDownloadSheet() {
        // Refresh the currently playing video right now before analyzing
        try {
            if (!isDisposed) {
                webViewRef.value?.evaluateJavascript("if (window.__svdReportNow) window.__svdReportNow();", null)
            }
        } catch (_: Exception) {
        }

        val exactTarget: String = (if (isKnownPlatform) primaryPageVideoUrl else null)
            ?.takeIf { it.isNotBlank() }
            ?: activeDirectVideoUrl?.takeIf { it.isNotBlank() }
            ?: activeSniffedUrl?.takeIf { it.isNotBlank() }
            ?: primaryPageVideoUrl?.takeIf { it.isNotBlank() }
            ?: activeIframeUrl?.takeIf { it.isNotBlank() }
            ?: currentUrl
        triggerAnalyzeVideoInSheet(exactTarget)
    }

    fun handleVideoOnlyDownloadListener(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        if (!SmartInputRouter.isSafeWebUrl(url)) return
        if (!SmartInputRouter.isVideoOnlyUrlOrMime(url, mimeType)) {
            Toast.makeText(
                context,
                "এই ডাউনলোড অপশনটি শুধুমাত্র ভিডিওর জন্য।",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val (title, ext) = SmartInputRouter.extractSuggestedFileInfo(
            url = url,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            fallbackTitle = pageTitle
        )
        if (url.contains(".m3u8", ignoreCase = true) || mimeType?.contains("mpegurl", true) == true) {
            triggerAnalyzeVideoInSheet(url)
            return
        }
        viewModel.startDirectBrowserDownload(
            downloadUrl = url,
            title = title,
            format = ext.ifBlank { "mp4" },
            mediaType = MediaType.VIDEO,
            sourcePageUrl = currentUrl
        )
        Toast.makeText(context, "ভিডিও ডাউনলোড শুরু হয়েছে: $title.$ext", Toast.LENGTH_SHORT).show()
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
                triggerAnalyzeVideoInSheet(intent.url)
            }
            is SmartInputIntent.OpenBrowser -> {
                loadInBrowser(intent.url)
            }
        }
    }

    LaunchedEffect(launchToken) {
        // Avoid double-loading the initial URL on first composition (factory loads currentUrl once)
        if (launchToken != lastHandledLaunchToken) {
            lastHandledLaunchToken = launchToken
            loadInBrowser(initialUrl)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (isDisposed) return@LifecycleEventObserver
            val wv = webViewRef.value ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> wv.onPause()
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
            try {
                fullscreenCallback?.onCustomViewHidden()
            } catch (_: Exception) {
            }
            fullscreenView = null
            fullscreenCallback = null
            val existingWebView = webViewRef.value
            webViewRef.value = null
            destroyWebViewSafely(existingWebView, rendererAlreadyGone = false)
        }
    }

    BackHandler {
        when {
            showDownloadSheet -> showDownloadSheet = false
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenView = null
                fullscreenCallback = null
            }
            webViewRef.value?.canGoBack() == true -> webViewRef.value?.goBack()
            else -> onClose()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "dl_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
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
            // Top Browser Address Bar
            Surface(color = ElegantDarkSurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("browser_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close browser", tint = ElegantTextPrimary)
                        }

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isAddressFocused -> ElegantLavender
                                    hasDownloadableVideo -> AccentCyan.copy(alpha = 0.7f)
                                    else -> ElegantDarkBorder
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (currentUrl.startsWith("https://", true)) Icons.Filled.Lock else Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = if (hasDownloadableVideo) AccentCyan else ElegantTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (addressText.isEmpty()) {
                                        Text(
                                            text = "Search site or paste video link...",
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
                                                if (!state.isFocused) addressText = currentUrl
                                            }
                                            .testTag("browser_address_input")
                                    )
                                }
                                if (isAddressFocused && addressText.isNotEmpty()) {
                                    IconButton(
                                        onClick = { addressText = "" },
                                        modifier = Modifier.testTag("browser_clear_address_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.Clear,
                                            contentDescription = "Clear address",
                                            tint = ElegantTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (isLoading) {
                                    webViewRef.value?.stopLoading()
                                    isLoading = false
                                } else {
                                    loadErrorMessage = null
                                    webViewRef.value?.reload()
                                }
                            },
                            modifier = Modifier.testTag("browser_reload_button")
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                contentDescription = if (isLoading) "Stop" else "Reload",
                                tint = ElegantTextPrimary
                            )
                        }
                    }

                    // Quick Site Shortcuts
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 2.dp),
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
                                    loadInBrowser(site.url)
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
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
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

                    if (isLoading && pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            color = AccentCyan,
                            trackColor = ElegantDarkBorder,
                            modifier = Modifier.fillMaxWidth().height(2.5.dp)
                        )
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = ElegantDarkBorder.copy(alpha = 0.6f))
                    }
                }
            }

            // Main WebView Container + Video-Only Floating Download Pill
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                key(webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(
                                    android.graphics.Color.parseColor(
                                        if (com.example.ui.theme.isAppDarkTheme) "#0B1221" else "#FFFFFF"
                                    )
                                )
                                // Fallback to software layer only after a renderer crash (e.g. emulator missing GPU rendernode)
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
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = true
                                    userAgentString = MOBILE_CHROME_UA
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                }

                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                // Video-only DownloadListener
                                setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                                    if (!isDisposed) {
                                        post {
                                            if (!isDisposed) {
                                                handleVideoOnlyDownloadListener(url, contentDisposition, mimeType)
                                            }
                                        }
                                    }
                                }

                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onUrlChanged(url: String) {
                                            if (!isDisposed && SmartInputRouter.isSafeWebUrl(url)) {
                                                post { if (!isDisposed) updateUrlState(url) }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onDetectedVideoPage(videoPageUrl: String) {
                                            if (!isDisposed &&
                                                SmartInputRouter.isSafeWebUrl(videoPageUrl) &&
                                                SmartInputRouter.isDownloadableVideoPage(videoPageUrl)
                                            ) {
                                                post { if (!isDisposed) domDetectedVideoUrl = videoPageUrl }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onActivePlayingVideo(videoUrl: String, isDirectSrc: Boolean, isPlaying: Boolean) {
                                            if (!isDisposed && SmartInputRouter.isSniffableMediaStream(videoUrl)) {
                                                val gen = pageState.generation
                                                post {
                                                    if (isDisposed || gen != pageState.generation) return@post
                                                    activeIsPlaying = isPlaying
                                                    if (isDirectSrc) {
                                                        activeDirectVideoUrl = videoUrl
                                                    } else {
                                                        activeDirectVideoUrl = null
                                                        recordSniffedCandidate(videoUrl, fromActiveJs = true)
                                                    }
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onActiveIframe(iframeUrl: String) {
                                            if (!isDisposed && SmartInputRouter.isSafeWebUrl(iframeUrl)) {
                                                val gen = pageState.generation
                                                post {
                                                    if (isDisposed || gen != pageState.generation) return@post
                                                    activeIframeUrl = iframeUrl
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onHasVideoElement(hasVideo: Boolean) {
                                            if (!isDisposed) {
                                                val gen = pageState.generation
                                                post {
                                                    if (isDisposed || gen != pageState.generation) return@post
                                                    hasVisibleVideoOnPage = hasVideo
                                                }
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
                                        // Let WebView navigate/play HTTP(S) URLs normally (including direct .mp4 playback);
                                        // attachment downloads go through setDownloadListener.
                                        return !SmartInputRouter.isSafeWebUrl(url)
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        if (isDisposed) return
                                        isLoading = true
                                        loadErrorMessage = null
                                        url?.let { updateUrlState(it) }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (isDisposed) return
                                        url?.let { updateUrlState(it) }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (isDisposed) return
                                        isLoading = false
                                        pageProgress = 100
                                        url?.let { updateUrlState(it) }
                                        pageTitle = view?.title.orEmpty()
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                        try {
                                            view?.evaluateJavascript(UNIVERSAL_VIDEO_WATCHER_JS, null)
                                        } catch (_: Exception) {
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        if (!isDisposed && request?.isForMainFrame == true) {
                                            isLoading = false
                                            loadErrorMessage = error?.description?.toString()
                                                ?: "পেজটি লোড করা যায়নি। ইন্টারনেট সংযোগ চেক করুন।"
                                        }
                                    }

                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): android.webkit.WebResourceResponse? {
                                        val url = request?.url?.toString()
                                        if (!isDisposed && url != null && SmartInputRouter.isSniffableMediaStream(url)) {
                                            val gen = pageState.generation
                                            view?.post {
                                                if (!isDisposed && gen == pageState.generation) {
                                                    recordSniffedCandidate(url, fromActiveJs = false)
                                                }
                                            }
                                        }
                                        return super.shouldInterceptRequest(view, request)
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
                                        Log.w(BROWSER_LOG_TAG, "WebView renderer gone (didCrash=$didCrash). Recovering safely.")
                                        if (view != null && view == webViewRef.value) {
                                            webViewRef.value = null
                                            destroyWebViewSafely(view, rendererAlreadyGone = true)
                                        } else {
                                            destroyWebViewSafely(view, rendererAlreadyGone = true)
                                        }
                                        if (!isDisposed) {
                                            val now = System.currentTimeMillis()
                                            if (now - lastRendererCrashAtMs > 12_000L) {
                                                // Auto-recover seamlessly once using software rendering fallback
                                                lastRendererCrashAtMs = now
                                                useSoftwareLayer = true
                                                loadErrorMessage = null
                                                isLoading = true
                                                webViewInstanceKey += 1
                                            } else {
                                                // Avoid crash loop if renderer repeatedly dies
                                                isLoading = false
                                                loadErrorMessage = "ব্রাউজারটি সাময়িকভাবে বন্ধ হয়ে গিয়েছিল। আবার চেষ্টা করুন।"
                                            }
                                        }
                                        // Return true so Chromium does NOT terminate the host app process
                                        return true
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        super.onProgressChanged(view, newProgress)
                                        if (isDisposed) return
                                        pageProgress = newProgress
                                        isLoading = newProgress < 100
                                    }

                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        super.onReceivedTitle(view, title)
                                        if (!isDisposed && !title.isNullOrBlank()) pageTitle = title
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        val mainWebView = view ?: return false
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        val tempWebView = WebView(mainWebView.context).apply {
                                            settings.javaScriptEnabled = false
                                            settings.loadsImagesAutomatically = false
                                            settings.blockNetworkImage = true
                                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                        }
                                        var tempCleanedUp = false
                                        fun cleanupTemp(v: WebView?, rendererGone: Boolean = false) {
                                            if (tempCleanedUp) return
                                            tempCleanedUp = true
                                            mainWebView.post {
                                                destroyWebViewSafely(v ?: tempWebView, rendererAlreadyGone = rendererGone)
                                            }
                                        }
                                        tempWebView.webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                v: WebView?,
                                                req: WebResourceRequest?
                                            ): Boolean {
                                                val target = req?.url?.toString()
                                                if (!isDisposed && target != null && SmartInputRouter.isSafeWebUrl(target)) {
                                                    mainWebView.post {
                                                        if (!isDisposed) mainWebView.loadUrl(target)
                                                    }
                                                }
                                                cleanupTemp(v)
                                                return true
                                            }

                                            override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) {
                                                if (!isDisposed && u != null && SmartInputRouter.isSafeWebUrl(u)) {
                                                    mainWebView.post {
                                                        if (!isDisposed) mainWebView.loadUrl(u)
                                                    }
                                                }
                                                cleanupTemp(v)
                                            }

                                            override fun onRenderProcessGone(
                                                v: WebView?,
                                                detail: RenderProcessGoneDetail?
                                            ): Boolean {
                                                Log.w(BROWSER_LOG_TAG, "Popup WebView renderer gone; cleaning up safely.")
                                                cleanupTemp(v, rendererGone = true)
                                                return true
                                            }
                                        }
                                        // Safety timeout so abandoned popup windows never leak a renderer process
                                        mainWebView.postDelayed({ cleanupTemp(tempWebView) }, 5_000L)
                                        transport.webView = tempWebView
                                        resultMsg.sendToTarget()
                                        return true
                                    }

                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        if (isDisposed || view == null) return
                                        fullscreenView = view
                                        fullscreenCallback = callback
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenView = null
                                        fullscreenCallback = null
                                    }
                                }

                                webViewRef.value = this
                                try {
                                    loadUrl(currentUrl)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                }

                // Error Screen
                if (!loadErrorMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(ElegantDarkBg).padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ElegantError, modifier = Modifier.size(48.dp))
                            Text(
                                text = "পেজ লোড হয়নি",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = loadErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    loadErrorMessage = null
                                    val wv = webViewRef.value
                                    if (wv == null) {
                                        isLoading = true
                                        webViewInstanceKey += 1
                                    } else {
                                        wv.reload()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = ElegantDarkBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("আবার চেষ্টা করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Floating Action Stack (Clean YouTube Player chip + Video-Only Download Pill)
                val currentYtVideoId = remember(currentUrl) {
                    SmartInputRouter.extractYouTubeVideoId(currentUrl)
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = loadErrorMessage.isNullOrBlank() && currentYtVideoId != null,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        Surface(
                            onClick = { viewModel.openYouTubeCleanPlayer(currentUrl) },
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 8.dp,
                            color = ElegantDarkSurface,
                            border = BorderStroke(1.2.dp, AccentCyan.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("browser_clean_yt_player_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Open clean YouTube player",
                                    tint = AccentCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Clean Player",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = loadErrorMessage.isNullOrBlank(),
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        val activeScale = if (hasDownloadableVideo) pulseScale else 1f
                    Surface(
                        onClick = { openSmartVideoDownloadSheet() },
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = if (hasDownloadableVideo) 10.dp else 4.dp,
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (hasDownloadableVideo) Color.White.copy(alpha = 0.8f) else ElegantDarkBorder
                        ),
                        modifier = Modifier
                            .scale(activeScale)
                            .height(52.dp)
                            .testTag("browser_floating_download_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    if (hasDownloadableVideo) {
                                        Brush.linearGradient(listOf(AccentCyan, ElegantLavender))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                ElegantDarkSurface.copy(alpha = 0.92f),
                                                ElegantDarkCard.copy(alpha = 0.92f)
                                            )
                                        )
                                    }
                                )
                                .padding(horizontal = 16.dp),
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
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (hasDownloadableVideo) "Download Video" else "Scan Video",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (hasDownloadableVideo) ElegantDarkBg else ElegantTextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    }
                }
            }

            // Bottom Browser Action Bar
            HorizontalDivider(thickness = 1.dp, color = ElegantDarkBorder.copy(alpha = 0.8f))
            Surface(color = ElegantDarkSurface, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrowserBottomNavButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "Back",
                        enabled = canGoBack,
                        highlighted = false,
                        onClick = { webViewRef.value?.goBack() },
                        testTag = "browser_back_button"
                    )
                    BrowserBottomNavButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "Forward",
                        enabled = canGoForward,
                        highlighted = false,
                        onClick = { webViewRef.value?.goForward() },
                        testTag = "browser_forward_button"
                    )
                    BrowserBottomNavButton(
                        icon = Icons.Filled.Home,
                        label = "Home",
                        enabled = true,
                        highlighted = false,
                        onClick = onClose,
                        testTag = "browser_home_button"
                    )
                    BrowserBottomNavButton(
                        icon = Icons.Filled.Download,
                        label = "Video",
                        enabled = true,
                        highlighted = hasDownloadableVideo,
                        badgeCount = if (hasDownloadableVideo) 1 else 0,
                        onClick = { openSmartVideoDownloadSheet() },
                        testTag = "browser_bottom_download_button"
                    )
                    BrowserBottomNavButton(
                        icon = Icons.Filled.FolderOpen,
                        label = "Queue",
                        enabled = true,
                        highlighted = false,
                        onClick = {
                            onClose()
                            onOpenDownloadsTab()
                        },
                        testTag = "browser_queue_button"
                    )
                }
            }
        }

        // Fullscreen HTML5 video view
        androidx.compose.animation.AnimatedVisibility(
            visible = fullscreenView != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150))
        ) {
            fullscreenView?.let { customView ->
                AndroidView(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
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

        // In-Browser VIDEO-ONLY Download / Quality Picker Bottom Sheet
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
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (val state = analysisState) {
                            is AnalysisUiState.Loading, is AnalysisUiState.Idle -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = AccentCyan,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "ভিডিও খোঁজা ও কোয়ালিটি চেক করা হচ্ছে...",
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
                                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = ElegantError)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "এই পেজে কোনো ভিডিও পাওয়া যায়নি",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ElegantOnErrorContainer
                                            )
                                        }
                                        Text(
                                            text = "ভিডিওটি প্লে করে আবার চেষ্টা করুন, অথবা নিচের বাটন থেকে ডিটেক্টেড স্ট্রিম/আইফ্রেম চেষ্টা করুন।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElegantOnErrorContainer.copy(alpha = 0.9f)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    viewModel.analyzeUrl(
                                                        activeDownloadTargetUrl,
                                                        refererUrl = currentUrl,
                                                        cookieHeader = getCookiesFor(activeDownloadTargetUrl)
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = ElegantError,
                                                    contentColor = ElegantErrorContainer
                                                ),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("আবার চেষ্টা", fontWeight = FontWeight.Bold)
                                            }
                                            val fallbackUrl = when {
                                                !activeSniffedUrl.isNullOrBlank() && activeSniffedUrl != activeDownloadTargetUrl -> activeSniffedUrl
                                                !activeIframeUrl.isNullOrBlank() && activeIframeUrl != activeDownloadTargetUrl -> activeIframeUrl
                                                currentUrl != activeDownloadTargetUrl -> currentUrl
                                                else -> null
                                            }
                                            if (fallbackUrl != null) {
                                                Button(
                                                    onClick = { triggerAnalyzeVideoInSheet(fallbackUrl) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = ElegantDarkBg,
                                                        contentColor = ElegantTextPrimary
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text(if (fallbackUrl == currentUrl) "Scan Page" else "Try Player")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is AnalysisUiState.Success -> {
                                // Strictly VIDEO-ONLY inside the browser download sheet!
                                val videoOnlyFormats = state.metadata.availableFormats.filter {
                                    it.mediaType == MediaType.VIDEO
                                }
                                if (videoOnlyFormats.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = ElegantDarkCard,
                                        border = BorderStroke(1.dp, ElegantDarkBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "এই লিংকে কোনো ভিডিও ফরম্যাট পাওয়া যায়নি (এই অপশনটি শুধুমাত্র ভিডিও ডাউনলোডের জন্য)।",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ElegantTextSecondary,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    VideoResultCard(
                                        metadata = state.metadata.copy(availableFormats = videoOnlyFormats),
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
                                                "ভিডিও ডাউনলোড শুরু হয়েছে! Queue বাটনে প্রোগ্রেস দেখুন।",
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
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("View Downloads Queue", fontWeight = FontWeight.SemiBold)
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
private fun BrowserBottomNavButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0
) {
    val tintColor = when {
        highlighted -> AccentCyan
        enabled -> ElegantTextPrimary
        else -> ElegantTextMuted.copy(alpha = 0.35f)
    }

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(containerColor = AccentCyan, contentColor = ElegantDarkBg) {
                        Text(
                            text = if (badgeCount > 9) "9+" else "$badgeCount",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = tintColor, modifier = Modifier.size(22.dp))
            }
        } else {
            Icon(imageVector = icon, contentDescription = label, tint = tintColor, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
            ),
            color = tintColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
