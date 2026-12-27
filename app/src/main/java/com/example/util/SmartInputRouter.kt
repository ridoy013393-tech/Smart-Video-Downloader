package com.example.util

import java.net.URI
import java.net.URLEncoder

/**
 * Classifies what the user typed or pasted into the unified Home / Browser omnibox.
 */
sealed class SmartInputIntent {
    data object Empty : SmartInputIntent()
    data class BatchDownload(val rawText: String, val count: Int) : SmartInputIntent()
    data class DirectDownload(val url: String) : SmartInputIntent()
    data class OpenBrowser(val url: String, val isSearchQuery: Boolean = false) : SmartInputIntent()
}

/**
 * Smart router distinguishing:
 *  - Direct video / media download links (YouTube watch/shorts, TikTok video, FB/IG reel, .mp4, etc.)
 *  - Multiple links (routed to batch download)
 *  - Website domains / homepage URLs (e.g. "youtube.com", "tiktok.com", "https://facebook.com") -> in-app browser
 *  - Plain search keywords -> in-app browser search
 */
object SmartInputRouter {

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "3gp", "flv", "m4v", "ts",
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "m3u8"
    )

    private val IGNORED_SNIFF_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "svg", "ico", "bmp",
        "css", "js", "mjs", "json", "xml", "woff", "woff2", "ttf", "otf",
        "html", "htm", "php", "asp", "m4s", "map", "txt"
    )

    private val AD_OR_TRACKING_HOSTS = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "facebook.net/tr",
        "adservice.google",
        "ads.",
        "analytics."
    )

    private val KNOWN_VIDEO_PLATFORM_HOSTS = listOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com",
        "tiktok.com", "douyin.com",
        "facebook.com", "fb.watch", "fb.com", "fb.gg",
        "instagram.com",
        "twitter.com", "x.com",
        "reddit.com", "v.redd.it",
        "pinterest.com", "pin.it",
        "vimeo.com",
        "dailymotion.com", "dai.ly",
        "threads.net", "threads.com",
        "snapchat.com",
        "likee.video",
        "kwai.com", "kw.ai",
        "bilibili.com", "b23.tv",
        "rumble.com",
        "streamable.com",
        "soundcloud.com"
    )

    private val DOMAIN_REGEX = Regex(
        """^(https?://)?([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(:[0-9]{1,5})?(/[^\s]*)?$""",
        RegexOption.IGNORE_CASE
    )

    fun classify(rawInput: String): SmartInputIntent {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return SmartInputIntent.Empty

        // 1. Multiple URLs -> Batch download
        val extractedUrls = ClipboardHelper.extractAllUniversalUrls(trimmed)
        if (extractedUrls.size > 1) {
            return SmartInputIntent.BatchDownload(rawText = trimmed, count = extractedUrls.size)
        }

        // 2. Single URL embedded in share text or pasted directly
        val singleExtracted = extractedUrls.firstOrNull()
        if (singleExtracted != null) {
            val normalized = ensureHttpScheme(singleExtracted)
            return if (isDownloadableVideoPage(normalized) || isDirectMediaFileUrl(normalized)) {
                SmartInputIntent.DirectDownload(normalized)
            } else {
                SmartInputIntent.OpenBrowser(normalized, isSearchQuery = false)
            }
        }

        // 3. Domain / website typed without scheme (e.g. "youtube.com", "m.tiktok.com", "fb.watch/abc")
        if (!trimmed.contains(" ") && DOMAIN_REGEX.matches(trimmed)) {
            val normalized = ensureHttpScheme(trimmed)
            return if (isDownloadableVideoPage(normalized) || isDirectMediaFileUrl(normalized)) {
                SmartInputIntent.DirectDownload(normalized)
            } else {
                SmartInputIntent.OpenBrowser(normalized, isSearchQuery = false)
            }
        }

        // 4. Plain keywords -> Search inside the in-app browser
        val encoded = try {
            URLEncoder.encode(trimmed, "UTF-8")
        } catch (_: Exception) {
            trimmed.replace(" ", "+")
        }
        return SmartInputIntent.OpenBrowser(
            url = "https://www.google.com/search?q=$encoded",
            isSearchQuery = true
        )
    }

    fun ensureHttpScheme(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    fun isSafeWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }

    fun isKnownPlatformHost(url: String): Boolean {
        val host = extractHost(url) ?: return false
        return KNOWN_VIDEO_PLATFORM_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /**
     * Returns true ONLY for direct media file URLs like https://site.com/video.mp4
     */
    fun isDirectMediaFileUrl(url: String): Boolean {
        val uri = safeParseUri(url) ?: return false
        val path = (uri.path ?: "").lowercase()
        val ext = path.substringAfterLast('.', "").substringBefore('?')
        return ext.isNotBlank() && ext in DIRECT_MEDIA_EXTENSIONS
    }

    /**
     * Returns true if a URL intercepted inside WebView looks like a downloadable standalone video/audio stream.
     */
    fun isSniffableMediaStream(url: String): Boolean {
        if (!isSafeWebUrl(url)) return false
        val lower = url.lowercase()

        if (AD_OR_TRACKING_HOSTS.any { lower.contains(it) }) return false
        // Skip YouTube adaptive fragment URLs and chunk segments (platform page URL is used instead)
        if (lower.contains("googlevideo.com") || lower.contains("/videoplayback")) return false
        if (lower.contains("byteoversea") || lower.contains("ibyteimg")) return false
        if (lower.contains(".m4s") || lower.contains("segment") || lower.contains("init.mp4")) return false

        val uri = safeParseUri(url) ?: return false
        val path = (uri.path ?: "").lowercase()
        val ext = path.substringAfterLast('.', "")
        if (ext in IGNORED_SNIFF_EXTENSIONS) return false

        if (ext in setOf("mp4", "m3u8", "webm", "mov", "mkv", "mp3", "m4a", "aac")) {
            // Skip tiny HLS chunk playlists or .ts segments
            if (ext == "ts") return false
            return true
        }

        // Common query-parameter mime hints
        val query = (uri.query ?: "").lowercase()
        if ((query.contains("mime=video/mp4") || query.contains("mime=audio/mp4")) &&
            !lower.contains("range=")
        ) {
            return true
        }

        return false
    }

    /**
     * Returns true when [url] points to a specific downloadable video/reel/post page,
     * and FALSE for homepages, channels, feeds, or search result pages.
     */
    fun isDownloadableVideoPage(url: String): Boolean {
        if (!isSafeWebUrl(url)) return false
        val uri = safeParseUri(url) ?: return false
        val host = (uri.host ?: "").lowercase().removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        val path = (uri.path ?: "").lowercase().trimEnd('/')
        val query = (uri.query ?: "").lowercase()

        if (isDirectMediaFileUrl(url)) return true

        // YouTube
        if (host == "youtu.be") {
            return path.length > 1
        }
        if (host == "youtube.com" || host == "youtube-nocookie.com" || host == "music.youtube.com") {
            if (path == "/watch" && query.contains("v=")) return true
            if (path.startsWith("/shorts/") && path.removePrefix("/shorts/").isNotBlank()) return true
            if (path.startsWith("/live/") && path.removePrefix("/live/").isNotBlank()) return true
            if (path.startsWith("/embed/") && path.removePrefix("/embed/").isNotBlank()) return true
            return false
        }

        // TikTok
        if (host == "vt.tiktok.com" || host == "vm.tiktok.com") {
            return path.length > 1
        }
        if (host == "tiktok.com") {
            if (path.contains("/video/") || path.contains("/photo/")) return true
            if (path.startsWith("/t/") && path.removePrefix("/t/").isNotBlank()) return true
            if (path.startsWith("/v/") && path.removePrefix("/v/").isNotBlank()) return true
            return false
        }

        // Facebook
        if (host == "fb.watch") {
            return path.length > 1
        }
        if (host == "facebook.com" || host == "fb.com" || host == "fb.gg") {
            if (path.startsWith("/reel/") && path.removePrefix("/reel/").isNotBlank()) return true
            if (path.startsWith("/reels/") && path.removePrefix("/reels/").isNotBlank()) return true
            if (path.contains("/videos/")) return true
            if (path.startsWith("/share/v/") || path.startsWith("/share/r/")) return true
            if (path == "/watch" && query.contains("v=")) return true
            if (path == "/story.php" && query.contains("story_fbid=")) return true
            if (path == "/video.php" && query.contains("v=")) return true
            return false
        }

        // Instagram
        if (host == "instagram.com") {
            if (path.startsWith("/reel/") && path.removePrefix("/reel/").isNotBlank()) return true
            if (path.startsWith("/reels/") && path.removePrefix("/reels/").isNotBlank()) return true
            if (path.startsWith("/p/") && path.removePrefix("/p/").isNotBlank()) return true
            if (path.startsWith("/tv/") && path.removePrefix("/tv/").isNotBlank()) return true
            return false
        }

        // X / Twitter
        if (host == "x.com" || host == "twitter.com") {
            return path.contains("/status/")
        }

        // Reddit
        if (host == "v.redd.it") return path.length > 1
        if (host == "reddit.com") return path.contains("/comments/")

        // Pinterest
        if (host == "pin.it") return path.length > 1
        if (host.contains("pinterest.")) return path.contains("/pin/")

        // Vimeo
        if (host == "vimeo.com") {
            return path.trimStart('/').all { it.isDigit() } && path.length > 3
        }

        // Dailymotion
        if (host == "dai.ly") return path.length > 1
        if (host == "dailymotion.com") return path.startsWith("/video/")

        // Threads
        if (host == "threads.net" || host == "threads.com") return path.contains("/post/")

        // Snapchat
        if (host == "snapchat.com") return path.startsWith("/spotlight/")

        // Likee / Kwai / Bilibili / Rumble / Streamable / SoundCloud
        if (host == "likee.video" && path.contains("/video/")) return true
        if (host == "l.likee.video" && path.startsWith("/v/")) return true
        if (host == "kwai.com" && path.contains("/video/")) return true
        if (host == "kw.ai" && path.length > 1) return true
        if (host == "bilibili.com" && path.startsWith("/video/")) return true
        if (host == "b23.tv" && path.length > 1) return true
        if (host == "rumble.com" && path.startsWith("/v") && path.length > 4) return true
        if (host == "streamable.com" && path.trimStart('/').length >= 4 && !path.contains("/explore")) return true
        if (host == "soundcloud.com") {
            val segments = path.split('/').filter { it.isNotBlank() }
            val reserved = setOf("discover", "stream", "you", "search", "charts", "upload", "settings", "feed")
            return segments.size >= 2 && segments.first() !in reserved
        }

        return false
    }

    fun extractDisplayDomain(url: String): String {
        val host = extractHost(url) ?: return url
        return host.removePrefix("www.").removePrefix("m.")
    }

    private fun extractHost(url: String): String? {
        val uri = safeParseUri(url) ?: return null
        return uri.host?.lowercase()?.removePrefix("www.")
    }

    private fun safeParseUri(url: String): URI? {
        return try {
            URI(url.trim())
        } catch (_: Exception) {
            null
        }
    }
}
