package com.example.data.remote

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.util.SmartInputRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FeedVideoItem(
    val videoId: String,
    val title: String,
    val author: String,
    val durationText: String,
    val viewCountText: String,
    val publishedText: String,
    val thumbnailUrl: String,
    val likeCountText: String = "",
    val commentCountText: String = "",
    val description: String = ""
) {
    val watchUrl: String
        get() = "https://www.youtube.com/watch?v=$videoId"
}

data class VideoDetails(
    val videoId: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String,
    val viewCountText: String,
    val likeCountText: String,
    val commentCountText: String,
    val publishedText: String,
    val durationText: String,
    val description: String
)

data class VideoComment(
    val id: String,
    val author: String,
    val text: String,
    val likeCountText: String,
    val publishedText: String,
    val authorAvatarUrl: String = ""
)

sealed interface CommentsUiState {
    data object Idle : CommentsUiState
    data object Loading : CommentsUiState
    data class Success(val comments: List<VideoComment>, val totalCountText: String = "") : CommentsUiState
    data class Error(val message: String) : CommentsUiState
}

enum class FeedCategory(val label: String, val query: String, val queryVariants: List<String>) {
    TRENDING(
        "All",
        "trending viral video bangla hindi 2026",
        listOf(
            "trending viral video bangla 2026",
            "new bangla song natok viral",
            "popular youtube videos bangladesh today",
            "latest hindi bangla hit video 2026"
        )
    ),
    BANGLA(
        "Bangla",
        "bangla natok music viral video",
        listOf(
            "new bangla natok full 2026",
            "bangla viral video comedy",
            "bangla new song official video",
            "bangladeshi popular vlog today"
        )
    ),
    MUSIC(
        "Music",
        "new official music video 2026",
        listOf(
            "new bangla song official 2026",
            "hindi romantic hit songs latest",
            "trending music video bangla hindi",
            "acoustic cover bangla songs"
        )
    ),
    SHORT_CLIPS(
        "Shorts",
        "youtube shorts viral status video",
        listOf(
            "bangla viral shorts funny",
            "status video bangla shorts",
            "trending shorts clips 2026"
        )
    ),
    ISLAMIC(
        "Islamic",
        "bangla islamic waz gojol",
        listOf(
            "bangla new waz 2026",
            "heart touching islamic gojol bangla",
            "quran tilawat beautiful voice",
            "mizanur rahman azhari new waz"
        )
    ),
    TECH(
        "Tech",
        "tech review android tips bangla",
        listOf(
            "smartphone review bangla 2026",
            "android tips tricks bangla",
            "best budget phone bangladesh"
        )
    ),
    GAMING(
        "Gaming",
        "gaming highlights free fire pubg",
        listOf(
            "free fire bangla gameplay highlights",
            "pubg mobile intense clutch",
            "gta 5 funny moments gameplay"
        )
    ),
    SPORTS(
        "Sports",
        "cricket football highlights latest",
        listOf(
            "bangladesh cricket highlights latest",
            "football goals highlights today",
            "ipl bpl cricket match highlights"
        )
    );

    fun queryForSeed(seed: Int): String {
        if (queryVariants.isEmpty()) return query
        return queryVariants[kotlin.math.abs(seed) % queryVariants.size]
    }
}

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Success(val videos: List<FeedVideoItem>, val category: FeedCategory, val query: String) : FeedUiState
    data class Error(val message: String, val category: FeedCategory) : FeedUiState
}

/**
 * Fetches real, live YouTube video listings for the scrollable Home feed.
 *
 * Priority order:
 * 1. Official YouTube Data API v3 (`BuildConfig.YOUTUBE_API_KEY` from AI Studio Secrets)
 *    sending `X-Android-Package` and `X-Android-Cert` headers so Android-restricted keys work.
 * 2. Fallback: Live YouTube `ytInitialData` HTML parser.
 * 3. Fallback: Public Invidious JSON instances.
 */
class YouTubeFeedRepository(private val appContext: Context? = null) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val signingCertSha1Hex: String? by lazy {
        appContext?.let { computeSigningSha1Hex(it) }
    }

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
        category: FeedCategory = FeedCategory.TRENDING,
        isCustomSearch: Boolean = false,
        limit: Int = 24,
        refreshSeed: Int = 0
    ): Result<List<FeedVideoItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = if (isCustomSearch) {
            query.trim().ifBlank { category.queryForSeed(refreshSeed) }
        } else {
            category.queryForSeed(refreshSeed)
        }

        // 1. Primary: Official YouTube Data API v3 (uses BuildConfig.YOUTUBE_API_KEY when provided)
        val apiKey = resolveApiKey()
        if (!apiKey.isNullOrBlank()) {
            val apiResult = runCatching {
                if (!isCustomSearch && category == FeedCategory.TRENDING && refreshSeed % 2 == 0) {
                    fetchTrendingFromDataApi(apiKey, limit)
                        .ifEmpty { fetchSearchFromDataApi(apiKey, cleanQuery, limit) }
                } else {
                    fetchSearchFromDataApi(apiKey, cleanQuery, limit)
                }
            }.onFailure {
                Log.w(TAG, "YouTube Data API v3 request failed: ${it.message}")
            }.getOrNull()

            if (!apiResult.isNullOrEmpty()) {
                val ordered = if (refreshSeed > 0 && !isCustomSearch) apiResult.shuffled() else apiResult
                return@withContext Result.success(ordered)
            }
        }

        // 2. Fallback: Live YouTube ytInitialData JSON
        val primary = runCatching { fetchFromYouTubeHtml(cleanQuery, limit) }
            .onFailure { Log.w(TAG, "Primary YouTube HTML feed fetch failed: ${it.message}") }
            .getOrNull()

        if (!primary.isNullOrEmpty()) {
            val ordered = if (refreshSeed > 0 && !isCustomSearch) primary.shuffled() else primary
            return@withContext Result.success(ordered)
        }

        // 3. Fallback: Public Invidious instances
        for (host in fallbackInvidiousHosts) {
            val fallback = runCatching { fetchFromInvidious(host, cleanQuery, limit) }
                .onFailure { Log.w(TAG, "Fallback $host failed: ${it.message}") }
                .getOrNull()
            if (!fallback.isNullOrEmpty()) {
                val ordered = if (refreshSeed > 0 && !isCustomSearch) fallback.shuffled() else fallback
                return@withContext Result.success(ordered)
            }
        }

        Result.failure(
            IllegalStateException("ইন্টারনেট সংযোগ বা YouTube সার্ভার থেকে ভিডিও লোড করা যায়নি। আবার চেষ্টা করুন।")
        )
    }

    private fun resolveApiKey(): String? {
        val raw = BuildConfig.YOUTUBE_API_KEY
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
        if (raw.isBlank() || raw.startsWith("MY_", ignoreCase = true)) return null
        return raw
    }

    private fun Request.Builder.withAndroidApiHeaders(): Request.Builder {
        val pkg = appContext?.packageName
        val cert = signingCertSha1Hex
        if (!pkg.isNullOrBlank() && !cert.isNullOrBlank()) {
            header("X-Android-Package", pkg)
            header("X-Android-Cert", cert)
        }
        return this
    }

    private fun fetchTrendingFromDataApi(apiKey: String, limit: Int): List<FeedVideoItem> {
        val encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
        val safeMax = limit.coerceIn(1, 50)
        val url = "https://www.googleapis.com/youtube/v3/videos" +
            "?part=snippet,contentDetails,statistics&chart=mostPopular&regionCode=BD&maxResults=$safeMax&key=$encodedKey"

        val request = Request.Builder()
            .url(url)
            .withAndroidApiHeaders()
            .header("Accept", "application/json")
            .build()

        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Trending API HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
        return parseVideosListResponse(body, limit)
    }

    private fun fetchSearchFromDataApi(apiKey: String, query: String, limit: Int): List<FeedVideoItem> {
        val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
        val safeMax = limit.coerceIn(1, 50)
        // videoEmbeddable=true ensures every returned video plays cleanly inside the app's IFrame Player
        val searchUrl = "https://www.googleapis.com/youtube/v3/search" +
            "?part=snippet&type=video&videoEmbeddable=true&maxResults=$safeMax&regionCode=BD&q=$encodedQuery&key=$encodedKey"

        val searchRequest = Request.Builder()
            .url(searchUrl)
            .withAndroidApiHeaders()
            .header("Accept", "application/json")
            .build()

        val searchBody = client.newCall(searchRequest).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Search API HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }

        val items = JSONObject(searchBody).optJSONArray("items") ?: return emptyList()
        val draftList = ArrayList<FeedVideoItem>(items.length())
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val rawId = obj.optJSONObject("id")?.optString("videoId").orEmpty().trim()
            val videoId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$rawId") ?: continue
            val snippet = obj.optJSONObject("snippet") ?: continue
            val title = decodeHtmlEntities(snippet.optString("title").trim())
            if (title.isBlank()) continue
            val author = decodeHtmlEntities(snippet.optString("channelTitle").trim()).ifBlank { "YouTube" }
            val thumbUrl = pickBestThumbnail(snippet.optJSONObject("thumbnails"), videoId)
            val published = formatRelativeDate(snippet.optString("publishedAt"))
            val isLive = snippet.optString("liveBroadcastContent").equals("live", ignoreCase = true)

            draftList.add(
                FeedVideoItem(
                    videoId = videoId,
                    title = title,
                    author = author,
                    durationText = if (isLive) "LIVE" else "",
                    viewCountText = "",
                    publishedText = published,
                    thumbnailUrl = thumbUrl
                )
            )
        }
        if (draftList.isEmpty()) return emptyList()

        // Enrich durations & view counts in a single cheap batch request (1 quota unit)
        val detailsMap = runCatching {
            fetchVideoDetailsMap(apiKey, draftList.map { it.videoId })
        }.getOrDefault(emptyMap())

        return draftList.map { item ->
            val details = detailsMap[item.videoId]
            if (details != null) {
                item.copy(
                    durationText = item.durationText.ifBlank { details.durationText },
                    viewCountText = details.viewCountText.ifBlank { item.viewCountText },
                    likeCountText = details.likeCountText,
                    commentCountText = details.commentCountText,
                    description = details.description.ifBlank { item.description }
                )
            } else {
                item
            }
        }
    }

    private data class VideoStatsBatch(
        val durationText: String,
        val viewCountText: String,
        val likeCountText: String,
        val commentCountText: String,
        val description: String
    )

    private fun fetchVideoDetailsMap(apiKey: String, ids: List<String>): Map<String, VideoStatsBatch> {
        if (ids.isEmpty()) return emptyMap()
        val encodedIds = URLEncoder.encode(ids.take(50).joinToString(","), StandardCharsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
        val url = "https://www.googleapis.com/youtube/v3/videos" +
            "?part=snippet,contentDetails,statistics&id=$encodedIds&key=$encodedKey"

        val request = Request.Builder()
            .url(url)
            .withAndroidApiHeaders()
            .header("Accept", "application/json")
            .build()

        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyMap()
            response.body?.string().orEmpty()
        }
        val items = JSONObject(body).optJSONArray("items") ?: return emptyMap()
        val map = HashMap<String, VideoStatsBatch>(items.length())
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val isoDur = obj.optJSONObject("contentDetails")?.optString("duration").orEmpty()
            val formattedDur = parseIsoDuration(isoDur)
            val stats = obj.optJSONObject("statistics")
            val viewsRaw = stats?.optString("viewCount")?.toLongOrNull() ?: 0L
            val likesRaw = stats?.optString("likeCount")?.toLongOrNull() ?: 0L
            val commentsRaw = stats?.optString("commentCount")?.toLongOrNull() ?: 0L
            val desc = decodeHtmlEntities(obj.optJSONObject("snippet")?.optString("description").orEmpty().trim())
            map[id] = VideoStatsBatch(
                durationText = formattedDur,
                viewCountText = if (viewsRaw > 0L) formatViews(viewsRaw) else "",
                likeCountText = if (likesRaw > 0L) formatCompactCount(likesRaw) else "",
                commentCountText = if (commentsRaw > 0L) formatCompactCount(commentsRaw) else "",
                description = desc.take(2000)
            )
        }
        return map
    }

    suspend fun fetchVideoDetails(videoId: String): Result<VideoDetails> = withContext(Dispatchers.IO) {
        val cleanId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$videoId")
            ?: return@withContext Result.failure(IllegalArgumentException("সঠিক ভিডিও ID পাওয়া যায়নি।"))

        val apiKey = resolveApiKey()
        if (!apiKey.isNullOrBlank()) {
            val fromApi = runCatching {
                val encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
                val url = "https://www.googleapis.com/youtube/v3/videos" +
                    "?part=snippet,contentDetails,statistics&id=$cleanId&key=$encodedKey"
                val request = Request.Builder()
                    .url(url)
                    .withAndroidApiHeaders()
                    .header("Accept", "application/json")
                    .build()
                val body = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("Video Details HTTP ${response.code}")
                    response.body?.string().orEmpty()
                }
                val item = JSONObject(body).optJSONArray("items")?.optJSONObject(0)
                    ?: throw IllegalStateException("Empty video details")
                val snippet = item.optJSONObject("snippet")
                val stats = item.optJSONObject("statistics")
                val viewsRaw = stats?.optString("viewCount")?.toLongOrNull() ?: 0L
                val likesRaw = stats?.optString("likeCount")?.toLongOrNull() ?: 0L
                val commentsRaw = stats?.optString("commentCount")?.toLongOrNull() ?: 0L
                VideoDetails(
                    videoId = cleanId,
                    title = decodeHtmlEntities(snippet?.optString("title").orEmpty().trim()),
                    author = decodeHtmlEntities(snippet?.optString("channelTitle").orEmpty().trim()).ifBlank { "YouTube" },
                    thumbnailUrl = pickBestThumbnail(snippet?.optJSONObject("thumbnails"), cleanId),
                    viewCountText = if (viewsRaw > 0L) formatViews(viewsRaw) else "",
                    likeCountText = if (likesRaw > 0L) formatCompactCount(likesRaw) else "",
                    commentCountText = if (commentsRaw > 0L) formatCompactCount(commentsRaw) else "",
                    publishedText = formatRelativeDate(snippet?.optString("publishedAt").orEmpty()),
                    durationText = parseIsoDuration(item.optJSONObject("contentDetails")?.optString("duration").orEmpty()),
                    description = decodeHtmlEntities(snippet?.optString("description").orEmpty().trim())
                )
            }.onFailure {
                Log.w(TAG, "YouTube Data API video details failed: ${it.message}")
            }.getOrNull()

            if (fromApi != null) {
                return@withContext Result.success(fromApi)
            }
        }

        // Lightweight oEmbed fallback when API key isn't active or quota exceeded
        runCatching {
            val encodedWatch = URLEncoder.encode("https://www.youtube.com/watch?v=$cleanId", StandardCharsets.UTF_8.name())
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encodedWatch&format=json")
                .header("Accept", "application/json")
                .build()
            val body = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("oEmbed HTTP ${res.code}")
                res.body?.string().orEmpty()
            }
            val json = JSONObject(body)
            VideoDetails(
                videoId = cleanId,
                title = json.optString("title").trim(),
                author = json.optString("author_name").trim().ifBlank { "YouTube" },
                thumbnailUrl = json.optString("thumbnail_url").trim()
                    .ifBlank { "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" },
                viewCountText = "",
                likeCountText = "",
                commentCountText = "",
                publishedText = "",
                durationText = "",
                description = ""
            )
        }
    }

    suspend fun fetchVideoComments(
        videoId: String,
        maxResults: Int = 30
    ): Result<List<VideoComment>> = withContext(Dispatchers.IO) {
        val cleanId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$videoId")
            ?: return@withContext Result.failure(IllegalArgumentException("সঠিক ভিডিও ID পাওয়া যায়নি।"))

        val apiKey = resolveApiKey()
            ?: return@withContext Result.failure(
                IllegalStateException("কমেন্ট দেখার জন্য YOUTUBE_API_KEY সেট থাকা প্রয়োজন।")
            )

        runCatching {
            val encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
            val safeMax = maxResults.coerceIn(1, 50)
            val url = "https://www.googleapis.com/youtube/v3/commentThreads" +
                "?part=snippet&videoId=$cleanId&order=relevance&maxResults=$safeMax&textFormat=plainText&key=$encodedKey"
            val request = Request.Builder()
                .url(url)
                .withAndroidApiHeaders()
                .header("Accept", "application/json")
                .build()

            val (code, body) = client.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
            if (code == 403 && body.contains("commentsDisabled", ignoreCase = true)) {
                throw IllegalStateException("এই ভিডিওটিতে কমেন্ট বন্ধ করা আছে।")
            }
            if (code !in 200..299) {
                throw IllegalStateException("কমেন্ট লোড করা যায়নি (HTTP $code)।")
            }

            val items = JSONObject(body).optJSONArray("items") ?: return@runCatching emptyList()
            val out = ArrayList<VideoComment>(items.length())
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val top = obj.optJSONObject("snippet")
                    ?.optJSONObject("topLevelComment")
                    ?.optJSONObject("snippet") ?: continue
                val text = decodeHtmlEntities(top.optString("textDisplay").trim())
                if (text.isBlank()) continue
                val author = top.optString("authorDisplayName").trim().ifBlank { "User" }
                val likes = top.optLong("likeCount", 0L)
                val published = formatRelativeDate(top.optString("publishedAt"))
                val avatar = top.optString("authorProfileImageUrl").trim()
                out.add(
                    VideoComment(
                        id = id.ifBlank { "c_$i" },
                        author = author,
                        text = text,
                        likeCountText = if (likes > 0L) formatCompactCount(likes) else "",
                        publishedText = published,
                        authorAvatarUrl = avatar
                    )
                )
            }
            out
        }
    }

    private fun parseVideosListResponse(body: String, limit: Int): List<FeedVideoItem> {
        val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<FeedVideoItem>(limit)
        for (i in 0 until items.length()) {
            if (out.size >= limit) break
            val obj = items.optJSONObject(i) ?: continue
            val rawId = obj.optString("id").trim()
            val videoId = SmartInputRouter.extractYouTubeVideoId("https://youtu.be/$rawId") ?: continue
            val snippet = obj.optJSONObject("snippet") ?: continue
            val title = decodeHtmlEntities(snippet.optString("title").trim())
            if (title.isBlank()) continue
            val author = decodeHtmlEntities(snippet.optString("channelTitle").trim()).ifBlank { "YouTube" }
            val thumbUrl = pickBestThumbnail(snippet.optJSONObject("thumbnails"), videoId)
            val published = formatRelativeDate(snippet.optString("publishedAt"))
            val isoDur = obj.optJSONObject("contentDetails")?.optString("duration").orEmpty()
            val duration = parseIsoDuration(isoDur)
            val stats = obj.optJSONObject("statistics")
            val viewsRaw = stats?.optString("viewCount")?.toLongOrNull() ?: 0L
            val likesRaw = stats?.optString("likeCount")?.toLongOrNull() ?: 0L
            val commentsRaw = stats?.optString("commentCount")?.toLongOrNull() ?: 0L
            val views = if (viewsRaw > 0L) formatViews(viewsRaw) else ""
            val desc = decodeHtmlEntities(snippet.optString("description").trim()).take(2000)

            out.add(
                FeedVideoItem(
                    videoId = videoId,
                    title = title,
                    author = author,
                    durationText = duration,
                    viewCountText = views,
                    publishedText = published,
                    thumbnailUrl = thumbUrl,
                    likeCountText = if (likesRaw > 0L) formatCompactCount(likesRaw) else "",
                    commentCountText = if (commentsRaw > 0L) formatCompactCount(commentsRaw) else "",
                    description = desc
                )
            )
        }
        return out
    }

    private fun pickBestThumbnail(thumbs: JSONObject?, videoId: String): String {
        val url = thumbs?.optJSONObject("maxres")?.optString("url")
            ?.takeIf { it.isNotBlank() }
            ?: thumbs?.optJSONObject("high")?.optString("url")?.takeIf { it.isNotBlank() }
            ?: thumbs?.optJSONObject("medium")?.optString("url")?.takeIf { it.isNotBlank() }
            ?: thumbs?.optJSONObject("default")?.optString("url")?.takeIf { it.isNotBlank() }
        return url ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    private fun parseIsoDuration(iso: String): String {
        if (iso.isBlank() || !iso.startsWith("PT", ignoreCase = true)) return ""
        val match = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE).find(iso)
            ?: return ""
        val h = match.groupValues[1].toLongOrNull() ?: 0L
        val m = match.groupValues[2].toLongOrNull() ?: 0L
        val s = match.groupValues[3].toLongOrNull() ?: 0L
        val total = h * 3600L + m * 60L + s
        return if (total > 0L) formatDuration(total) else ""
    }

    private fun formatRelativeDate(isoDate: String): String {
        if (isoDate.length < 10) return ""
        return try {
            val year = isoDate.substring(0, 4).toInt()
            val month = isoDate.substring(5, 7).toInt()
            val day = isoDate.substring(8, 10).toInt()
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.set(year, month - 1, day, 0, 0, 0)
            val diffDays = ((System.currentTimeMillis() - cal.timeInMillis) / 86_400_000L).coerceAtLeast(0L)
            when {
                diffDays == 0L -> "Today"
                diffDays == 1L -> "1 day ago"
                diffDays < 30L -> "$diffDays days ago"
                diffDays < 365L -> "${diffDays / 30L} mo ago"
                else -> "${diffDays / 365L} yr ago"
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun decodeHtmlEntities(raw: String): String {
        if (!raw.contains('&')) return raw
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    private fun computeSigningSha1Hex(context: Context): String? {
        return try {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signers = info.signingInfo?.apkContentsSigners
                signers?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString("") { "%02X".format(Locale.US, it) }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read signing cert SHA-1: ${e.message}")
            null
        }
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
        return if (h > 0L) "%d:%02d:%02d".format(Locale.US, h, m, s) else "%d:%02d".format(Locale.US, m, s)
    }

    private fun formatViews(count: Long): String {
        return "${formatCompactCount(count)} views"
    }

    private fun formatCompactCount(count: Long): String {
        return when {
            count >= 1_000_000_000L -> "%.1fB".format(Locale.US, count / 1_000_000_000.0)
            count >= 1_000_000L -> "%.1fM".format(Locale.US, count / 1_000_000.0)
            count >= 1_000L -> "%.1fK".format(Locale.US, count / 1_000.0)
            else -> "$count"
        }
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        return@withContext try {
            val encoded = URLEncoder.encode(clean, StandardCharsets.UTF_8.name())
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=bn&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val root = JSONArray(body)
                if (root.length() < 2) return@use emptyList()
                val arr = root.optJSONArray(1) ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank() && size < 7) add(s)
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val TAG = "YouTubeFeedRepo"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
