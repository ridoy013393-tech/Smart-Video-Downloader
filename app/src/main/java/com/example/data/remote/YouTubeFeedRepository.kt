package com.example.data.remote

import android.util.Log
import com.example.util.SmartInputRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class FeedVideoItem(
    val videoId: String,
    val title: String,
    val author: String,
    val durationText: String,
    val viewCountText: String,
    val publishedText: String,
    val thumbnailUrl: String
) {
    val watchUrl: String
        get() = "https://www.youtube.com/watch?v=$videoId"
}

enum class FeedCategory(val label: String, val query: String) {
    TRENDING("All", "trending viral video bangla hindi 2026"),
    BANGLA("Bangla", "bangla natok music viral video"),
    MUSIC("Music", "new official music video 2026"),
    SHORT_CLIPS("Shorts", "youtube shorts viral status video"),
    ISLAMIC("Islamic", "bangla islamic waz gojol"),
    TECH("Tech", "tech review android tips bangla"),
    GAMING("Gaming", "gaming highlights free fire pubg"),
    SPORTS("Sports", "cricket football highlights latest")
}

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Success(val videos: List<FeedVideoItem>, val category: FeedCategory, val query: String) : FeedUiState
    data class Error(val message: String, val category: FeedCategory) : FeedUiState
}

/**
 * Fetches real, live YouTube video listings without requiring an API key or mock data.
 * Primary source: YouTube search HTML `ytInitialData` (filtered to video results).
 * Secondary fallback: Public Invidious / Piped JSON API endpoints.
 */
class YouTubeFeedRepository {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val fallbackInvidiousHosts = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be"
    )

    private val initialDataRegex = Regex(
        """(?:var\s+ytInitialData|window\["ytInitialData"])\s*=\s*(\{.*?\});\s*(?:</script>|var\s|window\.)""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    suspend fun fetchVideos(
        query: String,
        limit: Int = 24
    ): Result<List<FeedVideoItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { FeedCategory.TRENDING.query }

        // 1. Primary: Live YouTube ytInitialData JSON
        val primary = runCatching { fetchFromYouTubeHtml(cleanQuery, limit) }
            .onFailure { Log.w(TAG, "Primary YouTube feed fetch failed: ${it.message}") }
            .getOrNull()

        if (!primary.isNullOrEmpty()) {
            return@withContext Result.success(primary)
        }

        // 2. Fallback: Public Invidious instances
        for (host in fallbackInvidiousHosts) {
            val fallback = runCatching { fetchFromInvidious(host, cleanQuery, limit) }
                .onFailure { Log.w(TAG, "Fallback $host failed: ${it.message}") }
                .getOrNull()
            if (!fallback.isNullOrEmpty()) {
                return@withContext Result.success(fallback)
            }
        }

        Result.failure(
            IllegalStateException("ইন্টারনেট সংযোগ বা YouTube সার্ভার থেকে ভিডিও লোড করা যায়নি। আবার চেষ্টা করুন।")
        )
    }

    private fun fetchFromYouTubeHtml(query: String, limit: Int): List<FeedVideoItem> {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        // sp=EgIQAQ%3D%3D restricts search strictly to videos (no channels/playlists)
        val url = "https://www.youtube.com/results?search_query=$encoded&sp=EgIQAQ%3D%3D&hl=en&gl=BD"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "en-US,en;q=0.9,bn;q=0.8")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        if (html.isBlank()) return emptyList()

        val jsonText = extractYtInitialDataJson(html) ?: return emptyList()
        val root = JSONObject(jsonText)
        val results = LinkedHashMap<String, FeedVideoItem>()
        collectVideoRenderers(root, results, limit)
        return results.values.toList()
    }

    private fun extractYtInitialDataJson(html: String): String? {
        initialDataRegex.find(html)?.groupValues?.getOrNull(1)?.let { return it }

        // Balanced-brace fallback extractor in case trailing script format differs
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ", "ytInitialData = ")
        val startIdx = markers.firstNotNullOfOrNull { marker ->
            val pos = html.indexOf(marker)
            if (pos >= 0) pos + marker.length else null
        } ?: return null

        val braceStart = html.indexOf('{', startIdx)
        if (braceStart < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        var i = braceStart
        val maxEnd = (braceStart + 4_000_000).coerceAtMost(html.length)
        while (i < maxEnd) {
            val c = html[i]
            if (escaped) {
                escaped = false
            } else if (c == '\\' && inString) {
                escaped = true
            } else if (c == '"') {
                inString = !inString
            } else if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return html.substring(braceStart, i + 1)
                    }
                }
            }
            i++
        }
        return null
    }

    private fun collectVideoRenderers(
        node: Any?,
        out: LinkedHashMap<String, FeedVideoItem>,
        limit: Int
    ) {
        if (out.size >= limit || node == null) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("videoRenderer")
                if (renderer != null) {
                    parseVideoRenderer(renderer)?.let { item ->
                        out.putIfAbsent(item.videoId, item)
                    }
                    if (out.size >= limit) return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    val key = keys.next()
                    if (key == "videoRenderer") continue
                    collectVideoRenderers(node.opt(key), out, limit)
                }
            }
            is JSONArray -> {
                for (idx in 0 until node.length()) {
                    if (out.size >= limit) return
                    collectVideoRenderers(node.opt(idx), out, limit)
                }
            }
        }
    }

    private fun parseVideoRenderer(renderer: JSONObject): FeedVideoItem? {
        val rawId = renderer.optString("videoId").trim()
        val videoId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$rawId") ?: return null
        val title = extractRunsOrSimpleText(renderer.optJSONObject("title")).ifBlank { return null }
        val author = extractRunsOrSimpleText(renderer.optJSONObject("ownerText"))
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("longBylineText")) }
            .ifBlank { "YouTube" }
        val duration = extractRunsOrSimpleText(renderer.optJSONObject("lengthText"))
            .ifBlank {
                // Skip live/unbounded badges with no duration only if clearly not playable? Keep as "LIVE"
                if (renderer.optJSONArray("badges")?.toString()?.contains("LIVE", true) == true) "LIVE" else ""
            }
        val views = extractRunsOrSimpleText(renderer.optJSONObject("shortViewCountText"))
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("viewCountText")) }
        val published = extractRunsOrSimpleText(renderer.optJSONObject("publishedTimeText"))

        val thumbArray = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val parsedThumb = thumbArray?.let { arr ->
            if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
        }.orEmpty().let { raw ->
            when {
                raw.startsWith("//") -> "https:$raw"
                raw.startsWith("http://") || raw.startsWith("https://") -> raw
                else -> "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            }
        }

        return FeedVideoItem(
            videoId = videoId,
            title = title,
            author = author,
            durationText = duration,
            viewCountText = views,
            publishedText = published,
            thumbnailUrl = parsedThumb
        )
    }

    private fun extractRunsOrSimpleText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple.trim()
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val text = runs.optJSONObject(i)?.optString("text").orEmpty()
            sb.append(text)
        }
        return sb.toString().trim()
    }

    private fun fetchFromInvidious(baseHost: String, query: String, limit: Int): List<FeedVideoItem> {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val request = Request.Builder()
            .url("$baseHost/api/v1/search?q=$encoded&type=video")
            .header("User-Agent", DESKTOP_UA)
            .header("Accept", "application/json")
            .build()

        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        val array = JSONArray(body)
        val out = ArrayList<FeedVideoItem>(limit)
        for (i in 0 until array.length()) {
            if (out.size >= limit) break
            val obj = array.optJSONObject(i) ?: continue
            val rawId = obj.optString("videoId").trim()
            val videoId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$rawId") ?: continue
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
            val author = obj.optString("author").trim().ifBlank { "YouTube" }
            val seconds = obj.optLong("lengthSeconds", 0L)
            val duration = if (seconds > 0L) formatDuration(seconds) else ""
            val viewCount = obj.optLong("viewCount", 0L)
            val views = if (viewCount > 0L) formatViews(viewCount) else ""
            val published = obj.optString("publishedText").trim()
            out.add(
                FeedVideoItem(
                    videoId = videoId,
                    title = title,
                    author = author,
                    durationText = duration,
                    viewCountText = views,
                    publishedText = published,
                    thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                )
            )
        }
        return out
    }

    private fun formatDuration(totalSec: Long): String {
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun formatViews(count: Long): String {
        return when {
            count >= 1_000_000_000L -> "%.1fB views".format(count / 1_000_000_000.0)
            count >= 1_000_000L -> "%.1fM views".format(count / 1_000_000.0)
            count >= 1_000L -> "%.1fK views".format(count / 1_000.0)
            else -> "$count views"
        }
    }

    companion object {
        private const val TAG = "YouTubeFeedRepo"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
