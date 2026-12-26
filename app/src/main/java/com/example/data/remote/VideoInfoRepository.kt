package com.example.data.remote

import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class VideoAnalysisResult {
    data class Success(val metadata: VideoMetadata) : VideoAnalysisResult()
    data class Error(val userFriendlyMessage: String, val technicalDetail: String? = null) : VideoAnalysisResult()
}

class VideoInfoRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CentralApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(CentralApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(CentralApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {

    suspend fun analyzeVideoUrl(url: String): VideoAnalysisResult = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://"))) {
            return@withContext VideoAnalysisResult.Error("অনুগ্রহ করে একটি সঠিক ভিডিও লিংক (HTTP/HTTPS) দিন।")
        }

        // 1. Direct media file check (e.g. .mp4, .mp3, .mkv, .webm, .m4a direct links)
        if (isDirectMediaUrl(trimmedUrl)) {
            val directResult = probeDirectMedia(trimmedUrl)
            if (directResult != null) {
                return@withContext VideoAnalysisResult.Success(directResult)
            }
        }

        // 2. High-speed Direct Native Resolver for TikTok videos (TikTok CDN direct stream)
        val isTikTok = isTikTokUrl(trimmedUrl)
        if (isTikTok) {
            val tikTokDirect = resolveTikTokViaApi(trimmedUrl)
            if (tikTokDirect != null && tikTokDirect.availableFormats.isNotEmpty()) {
                return@withContext VideoAnalysisResult.Success(tikTokDirect)
            }
        }

        // 3. Query central extraction API for social/streaming platforms (YouTube, TikTok, FB, IG, etc.)
        val apiUrl = CentralApiConfig.buildApiUrl(trimmedUrl)
        val request = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", CentralApiConfig.USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .build()

        try {
            val (code, isSuccessful, bodyString) = client.newCall(request).execute().use { response ->
                Triple(response.code, response.isSuccessful, response.body?.string().orEmpty())
            }

            if (!isSuccessful) {
                // Before returning failure, check if the input URL itself is a direct or streaming media file
                val fallbackDirect = probeDirectMedia(trimmedUrl)
                if (fallbackDirect != null) {
                    return@withContext VideoAnalysisResult.Success(fallbackDirect)
                }

                return@withContext when (code) {
                    400, 422 -> VideoAnalysisResult.Error("এই ভিডিও লিংকটি বর্তমানে সাপোর্ট করা হচ্ছে না। (This video link is not supported)")
                    403 -> VideoAnalysisResult.Error("ভিডিওটি প্রাইভেট অথবা সার্ভারে অ্যাক্সেস নিষিদ্ধ।")
                    404 -> VideoAnalysisResult.Error("ভিডিওটি পাওয়া যায়নি বা মুছে ফেলা হয়েছে।")
                    429 -> VideoAnalysisResult.Error("অতিরিক্ত অনুরোধ পাঠানো হয়েছে, অনুগ্রহ করে একটু পর চেষ্টা করুন।")
                    500, 502, 503, 504 -> VideoAnalysisResult.Error("Server temporarily unavailable — সার্ভার সাময়িকভাবে অনুপলব্ধ।")
                    else -> VideoAnalysisResult.Error("সার্ভার রেসপন্স কোড: $code (This video link is not supported)")
                }
            }

            if (bodyString.isBlank()) {
                val fallbackDirect = probeDirectMedia(trimmedUrl)
                if (fallbackDirect != null) {
                    return@withContext VideoAnalysisResult.Success(fallbackDirect)
                }
                return@withContext VideoAnalysisResult.Error("ভিডিও তথ্য পাওয়া যায়নি। (This video link is not supported)")
            }

            try {
                var metadata = AdaptiveVideoParser.parse(trimmedUrl, bodyString)
                if (metadata.availableFormats.any { it.downloadUrl.contains("tikwm.com/video/") }) {
                    val direct = resolveTikTokViaApi(trimmedUrl)
                    if (direct != null && direct.availableFormats.isNotEmpty()) {
                        metadata = direct
                    }
                }
                if (metadata.availableFormats.isEmpty()) {
                    val fallbackDirect = probeDirectMedia(trimmedUrl)
                    if (fallbackDirect != null) {
                        VideoAnalysisResult.Success(fallbackDirect)
                    } else {
                        VideoAnalysisResult.Error("কোনো Download Link পাওয়া যায়নি। (This video link is not supported)")
                    }
                } else {
                    VideoAnalysisResult.Success(metadata)
                }
            } catch (ex: IllegalStateException) {
                val fallbackDirect = probeDirectMedia(trimmedUrl)
                if (fallbackDirect != null) {
                    VideoAnalysisResult.Success(fallbackDirect)
                } else {
                    VideoAnalysisResult.Error("এই ভিডিও লিংকটি বর্তমানে সাপোর্ট করা হচ্ছে না।", ex.message)
                }
            } catch (ex: Exception) {
                val fallbackDirect = probeDirectMedia(trimmedUrl)
                if (fallbackDirect != null) {
                    VideoAnalysisResult.Success(fallbackDirect)
                } else {
                    VideoAnalysisResult.Error("ভিডিও প্রসেস করতে ব্যর্থ হয়েছে।", ex.localizedMessage)
                }
            }
        } catch (e: UnknownHostException) {
            val fallbackDirect = probeDirectMedia(trimmedUrl)
            if (fallbackDirect != null) {
                VideoAnalysisResult.Success(fallbackDirect)
            } else {
                VideoAnalysisResult.Error("ইন্টারনেট সংযোগ পরীক্ষা করুন।", e.message)
            }
        } catch (e: SocketTimeoutException) {
            val fallbackDirect = probeDirectMedia(trimmedUrl)
            if (fallbackDirect != null) {
                VideoAnalysisResult.Success(fallbackDirect)
            } else {
                VideoAnalysisResult.Error("সার্ভার টাইমআউট হয়েছে। অনুগ্রহ করে পুনরায় চেষ্টা করুন।", e.message)
            }
        } catch (e: IOException) {
            val fallbackDirect = probeDirectMedia(trimmedUrl)
            if (fallbackDirect != null) {
                VideoAnalysisResult.Success(fallbackDirect)
            } else {
                VideoAnalysisResult.Error("নেটওয়ার্ক ত্রুটি ঘটেছে: ${e.localizedMessage ?: "সংযোগ বিচ্ছিন্ন"}", e.message)
            }
        } catch (e: Exception) {
            val fallbackDirect = probeDirectMedia(trimmedUrl)
            if (fallbackDirect != null) {
                VideoAnalysisResult.Success(fallbackDirect)
            } else {
                VideoAnalysisResult.Error("অপ্রত্যাশিত সমস্যা: ${e.localizedMessage}", e.message)
            }
        }
    }

    private fun isDirectMediaUrl(url: String): Boolean {
        val path = try {
            URI(url).path?.lowercase(Locale.ROOT) ?: url.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            url.lowercase(Locale.ROOT)
        }
        val mediaExtensions = listOf(
            ".mp4", ".webm", ".mkv", ".mov", ".avi", ".3gp", ".flv", ".m4v",
            ".mp3", ".m4a", ".aac", ".flac", ".wav", ".ogg", ".opus", ".wma"
        )
        return mediaExtensions.any { path.endsWith(it) || path.contains("$it?") }
    }

    private fun probeDirectMedia(url: String): VideoMetadata? {
        val headRequest = Request.Builder()
            .url(url)
            .header("User-Agent", CentralApiConfig.USER_AGENT)
            .header("Range", "bytes=0-1024")
            .build()

        return try {
            val (code, contentType, contentRange, contentLength, contentDisposition, effectiveUrl) =
                client.newCall(headRequest).execute().use { response ->
                    ProbeMeta(
                        code = response.code,
                        contentType = response.header("Content-Type")?.lowercase(Locale.ROOT) ?: "",
                        contentRange = response.header("Content-Range"),
                        contentLength = response.header("Content-Length")?.toLongOrNull() ?: 0L,
                        contentDisposition = response.header("Content-Disposition") ?: "",
                        effectiveUrl = response.request.url.toString()
                    )
                }

            var totalBytes = contentLength
            if (code == 206 && contentRange != null) {
                val parts = contentRange.split("/")
                if (parts.size == 2) {
                    totalBytes = parts[1].trim().toLongOrNull() ?: contentLength
                }
            }

            val isMedia = contentType.startsWith("video/") ||
                    contentType.startsWith("audio/") ||
                    contentType.contains("application/octet-stream") ||
                    contentType.contains("application/x-mpegurl") ||
                    contentType.contains("application/vnd.apple.mpegurl") ||
                    isDirectMediaUrl(url) ||
                    isDirectMediaUrl(effectiveUrl)

            if (!isMedia && code != 200 && code != 206) {
                return null
            }

            val isAudio = contentType.startsWith("audio/") ||
                    url.contains(".mp3") || url.contains(".m4a") || url.contains(".aac") ||
                    url.contains(".flac") || url.contains(".wav") || url.contains(".ogg")

            val filename = extractFilenameFromHeadersOrUrl(contentDisposition, effectiveUrl)
            val ext = if (filename.contains(".")) {
                filename.substringAfterLast(".").lowercase(Locale.ROOT)
            } else if (isAudio) "mp3" else "mp4"

            val title = filename.substringBeforeLast(".").ifBlank { "Media Download" }
                .replace('_', ' ')
                .replace('-', ' ')
                .replace("%20", " ")
                .trim()

            val sizeStr = if (totalBytes > 0) FileUtils.formatFileSize(totalBytes) else "Direct Stream"

            val format = MediaQualityOption(
                quality = if (isAudio) "Audio ($ext)" else "Direct Stream (${ext.uppercase(Locale.ROOT)})",
                downloadUrl = effectiveUrl,
                audioUrl = null,
                format = ext,
                fileSize = sizeStr,
                mediaType = if (isAudio) MediaType.AUDIO else MediaType.VIDEO,
                hasAudio = true
            )

            val domain = try {
                URI(effectiveUrl).host ?: "Direct Link"
            } catch (_: Exception) {
                "Direct Link"
            }

            VideoMetadata(
                originalUrl = url,
                title = title,
                thumbnailUrl = null,
                duration = null,
                sourcePlatform = domain,
                author = "Direct Link",
                availableFormats = listOf(format),
                rawJson = ""
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFilenameFromHeadersOrUrl(contentDisposition: String, url: String): String {
        if (contentDisposition.isNotBlank()) {
            val fnIndex = contentDisposition.indexOf("filename=")
            if (fnIndex != -1) {
                var fn = contentDisposition.substring(fnIndex + 9).trim().trim('"', '\'')
                if (fn.contains(";")) {
                    fn = fn.substringBefore(";").trim().trim('"', '\'')
                }
                if (fn.isNotBlank()) return fn
            }
        }
        return try {
            val path = URI(url).path ?: ""
            val rawName = path.substringAfterLast('/')
            if (rawName.isNotBlank()) {
                URLDecoder.decode(rawName, StandardCharsets.UTF_8.name())
            } else {
                "video_file"
            }
        } catch (_: Exception) {
            "video_file"
        }
    }

    private fun isTikTokUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("tiktok.com") || lower.contains("douyin.com") || lower.contains("capcut.com") || lower.contains("tikwm.com")
    }

    private fun resolveTikTokViaApi(url: String): VideoMetadata? {
        val encoded = URLEncoder.encode(url.trim(), StandardCharsets.UTF_8.name())
        var bestFallback: VideoMetadata? = null

        // 1. Primary: tikwm.com API with hd=1 to retrieve true 1080p hdplay stream
        val attempts = listOf(
            Pair(
                "https://www.tikwm.com/api/?url=$encoded&hd=1",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            ),
            Pair(
                "https://www.tikwm.com/api/?url=$encoded&hd=1",
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            ),
            Pair(
                "https://www.tikwm.com/api/?url=$encoded",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            )
        )

        for ((endpoint, ua) in attempts) {
            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", ua)
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Referer", "https://www.tikwm.com/")
                    .build()

                val bodyString = client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) response.body?.string().orEmpty() else ""
                }

                if (bodyString.isNotBlank() && bodyString.contains("\"code\":0")) {
                    val metadata = AdaptiveVideoParser.parse(url, bodyString)
                    if (metadata.availableFormats.isNotEmpty()) {
                        val hasTrueHd = metadata.availableFormats.any {
                            it.quality.contains("1080", ignoreCase = true) ||
                                it.quality.contains("HD 1080", ignoreCase = true)
                        }
                        if (hasTrueHd) return metadata
                        if (bestFallback == null) bestFallback = metadata
                    }
                }
            } catch (_: Exception) {}
        }

        return bestFallback
    }

    private data class ProbeMeta(
        val code: Int,
        val contentType: String,
        val contentRange: String?,
        val contentLength: Long,
        val contentDisposition: String,
        val effectiveUrl: String
    )
}
