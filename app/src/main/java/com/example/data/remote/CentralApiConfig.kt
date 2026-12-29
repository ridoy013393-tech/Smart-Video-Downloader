package com.example.data.remote

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object CentralApiConfig {
    /**
     * Primary endpoint for fetching video metadata and download links
     */
    private const val BASE_DOWNLOAD_API = "https://nepcoderapis.pages.dev/api/v1/video/download"

    /**
     * Builds the complete request URL with properly URL-encoded prompt_text parameter
     */
    fun buildApiUrl(videoUrl: String): String {
        val sanitized = videoUrl.trim()
        val encoded = URLEncoder.encode(sanitized, StandardCharsets.UTF_8.name())
        return "$BASE_DOWNLOAD_API?url=$encoded"
    }

    const val TIMEOUT_SECONDS = 30L
    const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; SmartVideoDownloader/1.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    /**
     * Injects platform-specific anti-hotlinking headers (Referer, Origin, Sec-Fetch)
     * to prevent CDN HTTP 403 Forbidden errors when downloading from TikTok, YouTube, FB, IG, etc.
     */
    fun getPlatformHeaders(streamUrl: String, originalPlatformUrl: String? = null): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        headers["User-Agent"] = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        headers["Accept"] = "*/*"
        headers["Accept-Language"] = "en-US,en;q=0.9"

        val lowerUrl = streamUrl.lowercase(java.util.Locale.ROOT)
        val lowerPlatform = originalPlatformUrl?.lowercase(java.util.Locale.ROOT) ?: ""

        when {
            lowerUrl.contains("tikwm.com") -> {
                headers["Referer"] = "https://www.tikwm.com/"
                headers["Origin"] = "https://www.tikwm.com"
            }
            lowerUrl.contains("tiktok") || lowerUrl.contains("byteoversea") || lowerUrl.contains("ibytedtos") || lowerUrl.contains("musical.ly") || lowerPlatform.contains("tiktok") -> {
                headers["Referer"] = "https://www.tiktok.com/"
                headers["Origin"] = "https://www.tiktok.com"
            }
            lowerUrl.contains("googlevideo.com") || lowerUrl.contains("youtube.com") || lowerUrl.contains("youtu.be") || lowerPlatform.contains("youtube") -> {
                headers["Referer"] = "https://www.youtube.com/"
                headers["Origin"] = "https://www.youtube.com"
            }
            lowerUrl.contains("fbcdn.net") || lowerUrl.contains("facebook.com") || lowerPlatform.contains("facebook") -> {
                headers["Referer"] = "https://www.facebook.com/"
                headers["Origin"] = "https://www.facebook.com"
            }
            lowerUrl.contains("cdninstagram.com") || lowerUrl.contains("instagram.com") || lowerPlatform.contains("instagram") -> {
                headers["Referer"] = "https://www.instagram.com/"
                headers["Origin"] = "https://www.instagram.com"
            }
            lowerUrl.contains("twimg.com") || lowerUrl.contains("twitter.com") || lowerUrl.contains("x.com") || lowerPlatform.contains("twitter") -> {
                headers["Referer"] = "https://twitter.com/"
                headers["Origin"] = "https://twitter.com"
            }
            originalPlatformUrl != null && (originalPlatformUrl.startsWith("http://") || originalPlatformUrl.startsWith("https://")) -> {
                headers["Referer"] = originalPlatformUrl
                try {
                    val uri = android.net.Uri.parse(originalPlatformUrl)
                    val s = uri.scheme
                    val h = uri.host
                    if (!s.isNullOrBlank() && !h.isNullOrBlank()) {
                        headers["Origin"] = "$s://$h"
                    }
                } catch (_: Exception) {}
            }
        }

        // Forward browser session cookies safely for third-party / protected video CDNs
        try {
            val cookie = android.webkit.CookieManager.getInstance()?.getCookie(streamUrl)
                ?: originalPlatformUrl?.let { android.webkit.CookieManager.getInstance()?.getCookie(it) }
            if (!cookie.isNullOrBlank()) {
                headers["Cookie"] = cookie
            }
        } catch (_: Exception) {}

        return headers
    }

    /**
     * Clean generic headers without Referer or Origin to bypass CDNs that reject cross-origin referers
     */
    fun getCleanHeaders(): Map<String, String> {
        return mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9"
        )
    }
}
