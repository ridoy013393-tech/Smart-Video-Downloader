package com.example.util

import android.net.Uri
import android.webkit.MimeTypeMap
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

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
        "tiktok.com", "douyin.com", "capcut.com",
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
        val path = (uri.path ?: "").lowercase(Locale.ROOT)
        val ext = path.substringAfterLast('.', "").substringBefore('?')
        return ext.isNotBlank() && ext in DIRECT_MEDIA_EXTENSIONS
    }

    fun isAudioMediaUrlOrMime(url: String, mimeType: String? = null): Boolean {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        if (mime.startsWith("audio/")) return true
        val uri = safeParseUri(url) ?: return false
        val path = (uri.path ?: "").lowercase(Locale.ROOT)
        val ext = path.substringAfterLast('.', "")
        return ext in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma")
    }

    fun isVideoOrAudioMime(url: String, mimeType: String?): Boolean {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        if (mime.startsWith("video/") || mime.startsWith("audio/")) return true
        if (mime.contains("mpegurl") || mime.contains("octet-stream") && isDirectMediaFileUrl(url)) return true
        return isDirectMediaFileUrl(url)
    }

    fun extractSuggestedFileInfo(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        fallbackTitle: String? = null
    ): Pair<String, String> {
        var rawName = ""
        if (!contentDisposition.isNullOrBlank()) {
            val idx = contentDisposition.indexOf("filename=", ignoreCase = true)
            if (idx != -1) {
                rawName = contentDisposition.substring(idx + 9)
                    .substringBefore(";")
                    .trim()
                    .trim('"', '\'')
            }
        }
        if (rawName.isBlank()) {
            val pathName = safeParseUri(url)?.lastPathSegment.orEmpty()
            if (pathName.isNotBlank()) {
                rawName = try {
                    URLDecoder.decode(pathName, "UTF-8")
                } catch (_: Exception) {
                    pathName
                }
            }
        }
        var ext = if (rawName.contains('.')) {
            rawName.substringAfterLast('.').lowercase(Locale.ROOT).take(6)
        } else {
            ""
        }
        if (ext.isBlank() && !mimeType.isNullOrBlank()) {
            ext = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(mimeType.substringBefore(';').trim())
                ?.lowercase(Locale.ROOT)
                .orEmpty()
        }
        if (ext.isBlank()) {
            ext = if (isAudioMediaUrlOrMime(url, mimeType)) "mp3" else "mp4"
        }
        val baseTitle = rawName.substringBeforeLast('.')
            .ifBlank { fallbackTitle?.trim().orEmpty() }
            .ifBlank { "Browser Download" }
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        return baseTitle to ext
    }

    fun isVideoOnlyUrlOrMime(url: String, mimeType: String? = null): Boolean {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        if (mime.startsWith("audio/")) return false
        if (mime.startsWith("image/") || mime.startsWith("text/") || mime.contains("pdf") || mime.contains("zip") || mime.contains("android.package")) {
            return false
        }
        if (mime.startsWith("video/") || mime.contains("mpegurl")) return true

        val uri = safeParseUri(url) ?: return false
        val path = (uri.path ?: "").lowercase(Locale.ROOT)
        val query = (uri.query ?: "").lowercase(Locale.ROOT)
        val ext = path.substringAfterLast('.', "")
        if (ext in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "jpg", "jpeg", "png", "gif", "webp", "svg", "vtt", "srt", "key")) {
            return false
        }
        if (ext in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "flv", "m4v", "m3u8", "m3u")) return true
        return query.contains("mime=video/") || query.contains("type=video/")
    }

    private val NON_PRIMARY_VIDEO_HINTS = listOf(
        "preview", "hover", "thumb", "thumbnail", "teaser", "sprite", "poster",
        "preroll", "midroll", "postroll", "advert", "ad_video", "/ads/", "banner",
        "spacer", "blank.mp4", "pixel", "tracking", "audio_only", "/audio/"
    )

    fun isMasterHlsPlaylist(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("master.m3u8") ||
            lower.contains("playlist.m3u8") ||
            lower.contains("manifest.m3u8") ||
            (lower.contains(".m3u8") && !isLikelyVariantSubPlaylist(url))
    }

    fun isLikelyVariantSubPlaylist(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        val fileName = (safeParseUri(url)?.lastPathSegment ?: lower.substringAfterLast('/').substringBefore('?')).lowercase(Locale.ROOT)
        if (fileName.contains("master") || fileName.contains("playlist") || fileName.contains("manifest")) return false
        return Regex("""(chunklist|index[-_]?v\d|prog_index|\b\d{3,4}p\b|band_|bw_|quality_|audio[-_]?\d|subtitles?[-_]?\d)""").containsMatchIn(fileName)
    }

    fun scoreSniffedVideoCandidate(url: String): Int {
        val lower = url.lowercase(Locale.ROOT)
        var score = 0
        if (lower.contains(".m3u8")) {
            score += if (lower.contains("master.m3u8") || lower.contains("playlist.m3u8")) 120
            else if (!isLikelyVariantSubPlaylist(url)) 95
            else 45
        } else if (lower.contains(".mp4")) {
            score += 80
        } else {
            score += 60
        }
        if (lower.contains("1080") || lower.contains("fhd")) score += 15
        else if (lower.contains("720") || lower.contains("hd")) score += 10
        if (lower.contains("trailer") || lower.contains("intro") || lower.contains("promo")) score -= 40
        if (NON_PRIMARY_VIDEO_HINTS.any { lower.contains(it) }) score -= 100
        return score
    }

    /**
     * Returns true if a URL intercepted inside WebView looks like a downloadable primary VIDEO stream
     * (strictly excludes audio-only, ads, previews, thumbnails, chunks, subtitles, keys, and non-video files).
     */
    fun isSniffableMediaStream(url: String): Boolean {
        if (!isSafeWebUrl(url)) return false
        val lower = url.lowercase(Locale.ROOT)

        if (AD_OR_TRACKING_HOSTS.any { lower.contains(it) }) return false
        if (NON_PRIMARY_VIDEO_HINTS.any { lower.contains(it) }) return false
        // Skip YouTube adaptive fragment URLs (canonical YouTube watch URL is used instead)
        if (lower.contains("googlevideo.com") || lower.contains("/videoplayback")) return false
        if (lower.contains("byteoversea") || lower.contains("ibyteimg")) return false
        if (lower.contains(".m4s") || lower.contains("segment") || lower.contains("init.mp4") || lower.contains("blank.mp4")) return false
        // Skip subtitle/audio HLS playlists and segment files
        if (lower.contains("subtitles") || lower.contains("caption") || lower.contains(".vtt") || lower.contains(".srt") || lower.contains(".key")) return false
        if (Regex("""(/|_|-)a\d+\.m3u8|audio\.m3u8|sound\.m3u8""").containsMatchIn(lower)) return false

        val uri = safeParseUri(url) ?: return false
        val path = (uri.path ?: "").lowercase(Locale.ROOT)
        val ext = path.substringAfterLast('.', "")
        if (ext in IGNORED_SNIFF_EXTENSIONS) return false
        // Strictly video-only (exclude standalone audio files and raw TS segments)
        if (ext in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "ts", "vtt", "srt", "key")) return false

        if (ext in setOf("mp4", "m3u8", "m3u", "webm", "mov", "mkv", "flv", "3gp", "m4v")) {
            return true
        }

        // HLS playlist / video CDN URL hints without extension in path
        if (lower.contains(".m3u8?") || lower.contains("master.m3u8") || lower.contains("index.m3u8")) {
            return true
        }
        val query = (uri.query ?: "").lowercase(Locale.ROOT)
        if ((query.contains("mime=video/") || query.contains("type=video/")) && !lower.contains("range=")) {
            return true
        }
        if ((path.contains("/hls/") && (path.contains("master") || path.contains("playlist") || path.contains("index"))) && !lower.contains("audio")) {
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
        val host = (uri.host ?: "").lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("mobile.")
            .removePrefix("web.")
        val path = (uri.path ?: "").lowercase(Locale.ROOT).trimEnd('/')
        val query = (uri.query ?: "").lowercase(Locale.ROOT)

        if (isDirectMediaFileUrl(url)) return true

        // YouTube
        if (host == "youtu.be") {
            return path.length > 1
        }
        if (host == "youtube.com" || host == "youtube-nocookie.com" || host == "music.youtube.com") {
            if (path == "/watch" && (query.contains("v=") || !uri.getQueryParameter("v").isNullOrBlank())) return true
            if (path.startsWith("/shorts/") && path.removePrefix("/shorts/").isNotBlank()) return true
            if (path.startsWith("/live/") && path.removePrefix("/live/").isNotBlank()) return true
            if (path.startsWith("/embed/") && path.removePrefix("/embed/").isNotBlank()) return true
            if (path.startsWith("/v/") && path.removePrefix("/v/").isNotBlank()) return true
            return false
        }

        // TikTok / Douyin / CapCut
        if (host == "vt.tiktok.com" || host == "vm.tiktok.com") {
            return path.length > 1
        }
        if (host == "tiktok.com" || host == "douyin.com") {
            if (path.contains("/video/") || path.contains("/photo/")) return true
            if (path.startsWith("/t/") && path.removePrefix("/t/").isNotBlank()) return true
            if (path.startsWith("/v/") && path.removePrefix("/v/").isNotBlank()) return true
            return false
        }
        if (host == "capcut.com" && (path.contains("/t/") || path.contains("/template"))) return true

        // Facebook
        if (host == "fb.watch") {
            return path.length > 1
        }
        if (host == "facebook.com" || host == "fb.com" || host == "fb.gg") {
            if (path.startsWith("/reel/") && path.removePrefix("/reel/").isNotBlank()) return true
            if (path.startsWith("/reels/") && path.removePrefix("/reels/").isNotBlank()) return true
            if (path.contains("/videos/")) return true
            if (path.startsWith("/share/v/") || path.startsWith("/share/r/")) return true
            if (path.startsWith("/share/") && path.removePrefix("/share/").isNotBlank()) return true
            if (path == "/watch" && query.contains("v=")) return true
            if (path.startsWith("/watch/live") && query.contains("v=")) return true
            if (path == "/story.php" && query.contains("story_fbid=")) return true
            if (path == "/video.php" && query.contains("v=")) return true
            if (path == "/plugins/video.php" && query.contains("href=")) return true
            return false
        }

        // Instagram
        if (host == "instagram.com") {
            if (path.contains("/reel/") || path.contains("/reels/")) return true
            if (path.contains("/p/") || path.contains("/tv/")) return true
            if (path.startsWith("/share/reel/") || path.startsWith("/share/p/")) return true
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

    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

    /**
     * Extracts a strictly validated 11-character YouTube video ID from watch, shorts, live,
     * embed, or youtu.be URLs. Returns null for homepages, channels, playlists, or invalid IDs.
     */
    fun extractYouTubeVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = safeParseUri(normalized) ?: return null
        val host = (uri.host ?: "").lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("mobile.")
            .removePrefix("web.")
        val pathSegments = uri.pathSegments.orEmpty()

        val candidate: String? = when (host) {
            "youtu.be" -> pathSegments.firstOrNull()
            "youtube.com", "youtube-nocookie.com", "music.youtube.com" -> {
                val first = pathSegments.firstOrNull()?.lowercase(Locale.ROOT)
                when {
                    first == "watch" -> uri.getQueryParameter("v")
                    first in setOf("shorts", "embed", "live", "v") -> pathSegments.getOrNull(1)
                    else -> null
                }
            }
            else -> null
        }

        val cleaned = candidate?.substringBefore('?')?.substringBefore('&')?.substringBefore('#')?.trim()
        return cleaned?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
    }

    fun extractDisplayDomain(url: String): String {
        val host = extractHost(url) ?: return url
        return host.removePrefix("www.").removePrefix("m.").removePrefix("web.")
    }

    private fun extractHost(url: String): String? {
        val uri = safeParseUri(url) ?: return null
        return uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")
    }

    private fun safeParseUri(url: String): Uri? {
        return try {
            val trimmed = url.trim()
            if (trimmed.isBlank()) null else Uri.parse(trimmed)
        } catch (_: Exception) {
            null
        }
    }
}
