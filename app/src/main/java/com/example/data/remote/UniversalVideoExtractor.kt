package com.example.data.remote

import android.net.Uri
import android.webkit.CookieManager
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * Universal video extractor for ANY non-YouTube / third-party website or HLS (.m3u8) stream.
 *
 * Extracts ONLY real video streams (MP4, M3U8/HLS, WebM, MOV, MKV, FLV, 3GP):
 *  - Parses HLS master playlists into real selectable resolutions (1080p, 720p, 480p, 360p...)
 *  - Scrapes webpages for og:video, twitter:player:stream, JSON-LD contentUrl, <video>/<source>,
 *    data-src/data-video/data-hls attributes, inline script URLs, and embedded <iframe> video players.
 */
object UniversalVideoExtractor {

    private const val MAX_HTML_BYTES = 2 * 1024 * 1024 // 2 MB cap
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val VIDEO_URL_IN_TEXT_REGEX = Regex(
        """https?://[^\s"'<>\\)]+\.(?:m3u8|mp4|webm|mov|mkv|flv|3gp|m4v)(?:\?[^\s"'<>\\)]*)?""",
        RegexOption.IGNORE_CASE
    )

    private val ESCAPED_VIDEO_URL_REGEX = Regex(
        """https?:\\/\\/[^\s"'<>]+?\.(?:m3u8|mp4|webm|mov|mkv|flv|3gp|m4v)(?:\?[^\s"'<>]*)?""",
        RegexOption.IGNORE_CASE
    )

    private val META_TAG_REGEX = Pattern.compile(
        """<meta[^>]+(?:property|name)=["'](?:og:video|og:video:url|og:video:secure_url|twitter:player:stream)["'][^>]+content=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val META_TAG_REV_REGEX = Pattern.compile(
        """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:video|og:video:url|og:video:secure_url|twitter:player:stream)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val META_TITLE_REGEX = Pattern.compile(
        """<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]+content=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val HTML_TITLE_REGEX = Pattern.compile(
        """<title[^>]*>([^<]+)</title>""",
        Pattern.CASE_INSENSITIVE
    )

    private val META_IMAGE_REGEX = Pattern.compile(
        """<meta[^>]+(?:property|name)=["'](?:og:image|twitter:image)["'][^>]+content=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val JSON_LD_CONTENT_URL_REGEX = Pattern.compile(
        """"contentUrl"\s*:\s*"([^"]+)"""",
        Pattern.CASE_INSENSITIVE
    )

    private val VIDEO_SRC_REGEX = Pattern.compile(
        """<(?:video|source)[^>]+(?:src|data-src|data-video|data-mp4|data-hls|data-file)=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val DATA_VIDEO_ATTR_REGEX = Pattern.compile(
        """(?:data-video-url|data-video|data-mp4|data-hls|data-stream|data-source)=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val IFRAME_SRC_REGEX = Pattern.compile(
        """<iframe[^>]+src=["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    fun isHlsUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        val path = try {
            Uri.parse(url).path?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: Exception) {
            lower
        }
        return path.endsWith(".m3u8") ||
            path.endsWith(".m3u") ||
            lower.contains(".m3u8?") ||
            lower.contains("/hls/") && lower.contains("playlist") ||
            lower.contains("master.m3u8") ||
            lower.contains("index.m3u8")
    }

    fun getSafeCookies(url: String): String? {
        return try {
            CookieManager.getInstance()?.getCookie(url)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildRequest(
        url: String,
        refererUrl: String? = null,
        cookieHeader: String? = null
    ): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")

        if (!refererUrl.isNullOrBlank() &&
            (refererUrl.startsWith("http://", true) || refererUrl.startsWith("https://", true))
        ) {
            builder.header("Referer", refererUrl)
            try {
                val uri = Uri.parse(refererUrl)
                val scheme = uri.scheme
                val host = uri.host
                if (!scheme.isNullOrBlank() && !host.isNullOrBlank()) {
                    builder.header("Origin", "$scheme://$host")
                }
            } catch (_: Exception) {
            }
        }

        val cookies = cookieHeader?.takeIf { it.isNotBlank() } ?: getSafeCookies(url)
            ?: refererUrl?.let { getSafeCookies(it) }
        if (!cookies.isNullOrBlank()) {
            builder.header("Cookie", cookies)
        }
        return builder.build()
    }

    /**
     * Parses an HLS (.m3u8) playlist URL into selectable VIDEO quality options.
     */
    suspend fun extractHlsOptions(
        playlistUrl: String,
        refererUrl: String? = null,
        cookieHeader: String? = null,
        fallbackTitle: String? = null
    ): VideoMetadata? = withContext(Dispatchers.IO) {
        try {
            val req = buildRequest(playlistUrl, refererUrl, cookieHeader)
            val bodyText = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                if (!raw.trimStart().startsWith("#EXTM3U")) return@withContext null
                raw
            }

            val baseHttpUrl = playlistUrl.toHttpUrlOrNull()
            val lines = bodyText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            val variants = mutableListOf<Pair<Int, MediaQualityOption>>() // height/score -> option
            var durationSec = 0.0

            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                    val resolutionMatch = Regex("""RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE).find(line)
                    val bandwidthMatch = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE).find(line)
                    val height = resolutionMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                    val bandwidth = bandwidthMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

                    // Next non-comment line is the variant playlist URL
                    val nextLine = lines.drop(i + 1).firstOrNull { !it.startsWith("#") }
                    if (!nextLine.isNullOrBlank()) {
                        val resolvedUrl = baseHttpUrl?.resolve(nextLine)?.toString() ?: nextLine
                        val label = when {
                            height >= 2160 -> "4K (${height}p)"
                            height >= 1440 -> "2K (${height}p)"
                            height >= 1080 -> "Full HD (${height}p)"
                            height >= 720 -> "HD (${height}p)"
                            height > 0 -> "${height}p Video"
                            bandwidth > 0 -> "${(bandwidth / 1000L)} kbps"
                            else -> "HLS Video"
                        }
                        val note = if (bandwidth > 0) "${(bandwidth / 1000L)} kbps HLS" else "HLS Stream"
                        val score = if (height > 0) height * 10_000 + (bandwidth / 1000).toInt() else (bandwidth / 1000).toInt()
                        variants.add(
                            score to MediaQualityOption(
                                quality = label,
                                downloadUrl = resolvedUrl,
                                audioUrl = null,
                                format = "mp4",
                                fileSize = "HLS Video",
                                mediaType = MediaType.VIDEO,
                                hasAudio = true,
                                note = note
                            )
                        )
                    }
                } else if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    val secStr = line.removePrefix("#EXTINF:").substringBefore(',').trim()
                    durationSec += secStr.toDoubleOrNull() ?: 0.0
                }
                i++
            }

            val domain = try {
                Uri.parse(refererUrl ?: playlistUrl).host?.removePrefix("www.") ?: "Web Video"
            } catch (_: Exception) {
                "Web Video"
            }

            val title = fallbackTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: run {
                    val seg = try {
                        Uri.parse(playlistUrl).lastPathSegment.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    seg.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                        .ifBlank { "Web Video" }
                }

            val durationLabel = if (durationSec >= 1.0) formatDuration(durationSec.toLong()) else null

            val finalFormats = if (variants.isNotEmpty()) {
                variants.sortedByDescending { it.first }
                    .distinctBy { it.second.quality }
                    .map { it.second }
            } else {
                listOf(
                    MediaQualityOption(
                        quality = "HD Video (HLS)",
                        downloadUrl = playlistUrl,
                        audioUrl = null,
                        format = "mp4",
                        fileSize = durationLabel ?: "HLS Stream",
                        mediaType = MediaType.VIDEO,
                        hasAudio = true,
                        note = "HLS Stream"
                    )
                )
            }

            VideoMetadata(
                originalUrl = refererUrl ?: playlistUrl,
                title = title,
                thumbnailUrl = null,
                duration = durationLabel,
                sourcePlatform = domain,
                author = domain,
                availableFormats = finalFormats,
                rawJson = ""
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extracts downloadable VIDEO streams from ANY arbitrary HTML webpage.
     */
    suspend fun extractFromWebpage(
        pageUrl: String,
        refererUrl: String? = null,
        cookieHeader: String? = null,
        depth: Int = 0
    ): VideoMetadata? = withContext(Dispatchers.IO) {
        if (depth > 1) return@withContext null
        try {
            val req = buildRequest(pageUrl, refererUrl ?: pageUrl, cookieHeader)
            val responseTuple = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val contentType = resp.header("Content-Type")?.lowercase(Locale.ROOT).orEmpty()
                val effectiveUrl = resp.request.url.toString()

                // If server returned a playlist or direct video instead of HTML!
                if (contentType.contains("mpegurl") || isHlsUrl(effectiveUrl)) {
                    return@withContext extractHlsOptions(effectiveUrl, refererUrl ?: pageUrl, cookieHeader)
                }
                if (contentType.startsWith("video/")) {
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: 0L
                    val domain = Uri.parse(effectiveUrl).host?.removePrefix("www.") ?: "Web Video"
                    val ext = when {
                        contentType.contains("webm") -> "webm"
                        contentType.contains("quicktime") -> "mov"
                        contentType.contains("matroska") -> "mkv"
                        contentType.contains("3gpp") -> "3gp"
                        else -> "mp4"
                    }
                    return@withContext VideoMetadata(
                        originalUrl = refererUrl ?: effectiveUrl,
                        title = "Web Video",
                        sourcePlatform = domain,
                        author = domain,
                        availableFormats = listOf(
                            MediaQualityOption(
                                quality = "Video (${ext.uppercase(Locale.ROOT)})",
                                downloadUrl = effectiveUrl,
                                format = ext,
                                fileSize = if (len > 0) FileUtils.formatFileSize(len) else "Direct Video",
                                mediaType = MediaType.VIDEO,
                                hasAudio = true
                            )
                        )
                    )
                }

                if (!contentType.contains("html") && !contentType.contains("xml") && contentType.isNotBlank()) {
                    return@withContext null
                }

                val bytes = resp.body?.byteStream()?.let { stream ->
                    val buffer = ByteArray(MAX_HTML_BYTES)
                    var total = 0
                    while (total < MAX_HTML_BYTES) {
                        val read = stream.read(buffer, total, MAX_HTML_BYTES - total)
                        if (read == -1) break
                        total += read
                    }
                    String(buffer, 0, total, Charsets.UTF_8)
                }.orEmpty()

                effectiveUrl to bytes
            }

            val (effectiveUrl, html) = responseTuple
            if (html.isBlank()) return@withContext null

            val baseHttpUrl = effectiveUrl.toHttpUrlOrNull()
            val title = extractFirstMatch(META_TITLE_REGEX, html)
                ?: extractFirstMatch(HTML_TITLE_REGEX, html)
                ?: "Web Video"
            val cleanTitle = decodeHtmlEntities(title).trim().take(120).ifBlank { "Web Video" }
            val thumbnail = extractFirstMatch(META_IMAGE_REGEX, html)?.let {
                baseHttpUrl?.resolve(decodeHtmlEntities(it))?.toString()
            }

            val metaCandidates = linkedSetOf<String>()
            val ldCandidates = linkedSetOf<String>()
            val elementCandidates = linkedSetOf<String>()
            val scriptCandidates = linkedSetOf<String>()

            fun addCandidateInto(target: MutableSet<String>, raw: String?) {
                if (raw.isNullOrBlank()) return
                var cleaned = decodeHtmlEntities(raw.trim())
                    .replace("\\/", "/")
                    .replace("\\u002F", "/", ignoreCase = true)
                    .replace("\\u0026", "&", ignoreCase = true)
                    .replace("\\u003D", "=", ignoreCase = true)
                    .replace("\\u003F", "?", ignoreCase = true)
                    .trimEnd('\\', '"', '\'', ')', ']')
                if (cleaned.startsWith("//")) cleaned = "https:$cleaned"
                if (cleaned.startsWith("blob:", true) || cleaned.startsWith("data:", true)) return
                val abs = baseHttpUrl?.resolve(cleaned)?.toString() ?: cleaned
                if (!abs.startsWith("http://", true) && !abs.startsWith("https://", true)) return
                if (!isLikelyRealVideoUrl(abs)) return
                target.add(abs)
            }

            // 1. og:video / twitter:player:stream (highest confidence: exact page video)
            extractAllMatches(META_TAG_REGEX, html).forEach { addCandidateInto(metaCandidates, it) }
            extractAllMatches(META_TAG_REV_REGEX, html).forEach { addCandidateInto(metaCandidates, it) }

            // 2. JSON-LD contentUrl (exact main article/video item)
            extractAllMatches(JSON_LD_CONTENT_URL_REGEX, html).forEach { addCandidateInto(ldCandidates, it) }

            // 3. <video> / <source> / data-video attributes
            extractAllMatches(VIDEO_SRC_REGEX, html).forEach { addCandidateInto(elementCandidates, it) }
            extractAllMatches(DATA_VIDEO_ATTR_REGEX, html).forEach { addCandidateInto(elementCandidates, it) }

            // 4. Inline scripts / JSON blobs (only if nothing higher-confidence found)
            if (metaCandidates.isEmpty() && ldCandidates.isEmpty() && elementCandidates.isEmpty()) {
                VIDEO_URL_IN_TEXT_REGEX.findAll(html).take(15).forEach { addCandidateInto(scriptCandidates, it.value) }
                ESCAPED_VIDEO_URL_REGEX.findAll(html).take(15).forEach { addCandidateInto(scriptCandidates, it.value) }
            }

            // Choose ONLY the SINGLE highest-confidence video tier to avoid showing unrelated videos!
            val primaryPool: List<String> = when {
                metaCandidates.isNotEmpty() -> metaCandidates.toList()
                ldCandidates.isNotEmpty() -> ldCandidates.toList()
                elementCandidates.isNotEmpty() -> elementCandidates.toList()
                else -> scriptCandidates.toList()
            }

            val options = mutableListOf<MediaQualityOption>()

            // Strictly resolve the SINGLE best HLS master playlist first (gives real 1080p/720p/480p of that ONE video)
            val bestHls = primaryPool
                .filter { isHlsUrl(it) }
                .sortedByDescending { scorePrimaryUrl(it) }
                .firstOrNull()

            if (bestHls != null) {
                val hlsMeta = extractHlsOptions(
                    playlistUrl = bestHls,
                    refererUrl = effectiveUrl,
                    cookieHeader = cookieHeader,
                    fallbackTitle = cleanTitle
                )
                if (hlsMeta != null && hlsMeta.availableFormats.isNotEmpty()) {
                    options.addAll(hlsMeta.availableFormats)
                }
            }

            // If no HLS master playlist succeeded, pick ONLY the single best direct video URL
            if (options.isEmpty()) {
                val bestDirect = primaryPool
                    .filter { !isHlsUrl(it) }
                    .sortedByDescending { scorePrimaryUrl(it) }
                    .firstOrNull()

                if (bestDirect != null) {
                    val ext = extractExtension(bestDirect).ifBlank { "mp4" }
                    val qualityGuess = guessQualityFromUrl(bestDirect, ext)
                    options.add(
                        MediaQualityOption(
                            quality = qualityGuess,
                            downloadUrl = bestDirect,
                            audioUrl = null,
                            format = ext,
                            fileSize = "Direct Video",
                            mediaType = MediaType.VIDEO,
                            hasAudio = true
                        )
                    )
                }
            }

            // 5. If nothing found directly in the page HTML, inspect up to 2 embedded <iframe> video players
            if (options.isEmpty() && depth == 0) {
                val iframes = extractAllMatches(IFRAME_SRC_REGEX, html)
                    .mapNotNull { raw ->
                        val c = decodeHtmlEntities(raw.trim()).let {
                            if (it.startsWith("//")) "https:$it" else it
                        }
                        baseHttpUrl?.resolve(c)?.toString()
                    }
                    .filter { iframeUrl ->
                        val lower = iframeUrl.lowercase(Locale.ROOT)
                        !lower.contains("google") &&
                            !lower.contains("facebook.com/plugins/like") &&
                            !lower.contains("doubleclick") &&
                            !lower.contains("recaptcha") &&
                            !lower.contains("ads") &&
                            (lower.contains("embed") || lower.contains("player") || lower.contains("video") || lower.contains("vimeo") || lower.contains("dailymotion") || lower.contains("streamable") || lower.contains("jw") || lower.contains("v="))
                    }
                    .distinct()
                    .take(2)

                for (iframeUrl in iframes) {
                    val iframeMeta = extractFromWebpage(
                        pageUrl = iframeUrl,
                        refererUrl = effectiveUrl,
                        cookieHeader = cookieHeader,
                        depth = depth + 1
                    )
                    if (iframeMeta != null && iframeMeta.availableFormats.isNotEmpty()) {
                        return@withContext iframeMeta.copy(
                            originalUrl = effectiveUrl,
                            title = if (iframeMeta.title == "Web Video") cleanTitle else iframeMeta.title,
                            thumbnailUrl = iframeMeta.thumbnailUrl ?: thumbnail
                        )
                    }
                }
            }

            if (options.isEmpty()) return@withContext null

            val domain = try {
                Uri.parse(effectiveUrl).host?.removePrefix("www.") ?: "Web Video"
            } catch (_: Exception) {
                "Web Video"
            }

            VideoMetadata(
                originalUrl = effectiveUrl,
                title = cleanTitle,
                thumbnailUrl = thumbnail,
                duration = null,
                sourcePlatform = domain,
                author = domain,
                availableFormats = options,
                rawJson = ""
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun scorePrimaryUrl(url: String): Int {
        val lower = url.lowercase(Locale.ROOT)
        var score = 0
        if (lower.contains("master.m3u8") || lower.contains("playlist.m3u8")) score += 120
        else if (lower.contains(".m3u8")) score += 90
        if (lower.contains("1080") || lower.contains("fhd")) score += 20
        else if (lower.contains("720") || lower.contains("hd")) score += 15
        if (lower.contains("480") || lower.contains("sd")) score += 8
        if (lower.contains("preview") || lower.contains("trailer") || lower.contains("teaser") || lower.contains("promo") || lower.contains("thumb") || lower.contains("hover")) {
            score -= 80
        }
        return score
    }

    private fun isLikelyRealVideoUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        if (lower.contains("doubleclick") || lower.contains("googlesyndication") || lower.contains("google-analytics")) return false
        if (lower.contains("googlevideo.com") || lower.contains("/videoplayback")) return false
        if (lower.contains(".m4s") || lower.contains("init.mp4") || lower.contains("blank.mp4") || lower.contains("spacer")) return false
        if (lower.contains("preroll") || lower.contains("midroll") || lower.contains("postroll") || lower.contains("/ads/") || lower.contains("sprite") || lower.contains("hover") || lower.contains("thumbnail")) return false
        if (Regex("""(/|_|-)a\d+\.m3u8|audio\.m3u8|subtitles?\.m3u8""").containsMatchIn(lower)) return false
        val ext = extractExtension(lower)
        if (ext in setOf("jpg", "jpeg", "png", "gif", "webp", "svg", "css", "js", "json", "ico", "woff", "woff2", "mp3", "m4a", "aac", "ogg", "wav", "flac", "vtt", "srt", "key")) {
            return false
        }
        return ext in setOf("mp4", "m3u8", "m3u", "webm", "mov", "mkv", "flv", "3gp", "m4v") ||
            lower.contains("mime=video/") ||
            lower.contains(".m3u8")
    }

    private fun extractExtension(url: String): String {
        val path = try {
            Uri.parse(url).path?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: Exception) {
            url.substringBefore('?').lowercase(Locale.ROOT)
        }
        return path.substringAfterLast('.', "")
    }

    private fun guessQualityFromUrl(url: String, ext: String): String {
        val lower = url.lowercase(Locale.ROOT)
        val upperExt = ext.uppercase(Locale.ROOT)
        return when {
            lower.contains("2160") || lower.contains("4k") -> "4K ($upperExt)"
            lower.contains("1440") || lower.contains("2k") -> "2K ($upperExt)"
            lower.contains("1080") -> "Full HD 1080p ($upperExt)"
            lower.contains("720") -> "HD 720p ($upperExt)"
            lower.contains("480") -> "SD 480p ($upperExt)"
            lower.contains("360") -> "360p ($upperExt)"
            else -> "Video ($upperExt)"
        }
    }

    private fun extractFirstMatch(pattern: Pattern, input: String): String? {
        val matcher = pattern.matcher(input)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractAllMatches(pattern: Pattern, input: String): List<String> {
        val results = mutableListOf<String>()
        val matcher = pattern.matcher(input)
        var count = 0
        while (matcher.find() && count < 30) {
            matcher.group(1)?.let { results.add(it) }
            count++
        }
        return results
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    private fun formatDuration(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
