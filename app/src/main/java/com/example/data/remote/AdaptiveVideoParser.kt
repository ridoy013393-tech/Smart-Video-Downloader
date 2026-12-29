package com.example.data.remote

import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object AdaptiveVideoParser {

    fun parse(originalUrl: String, rawJson: String): VideoMetadata {
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            try {
                val array = JSONArray(rawJson)
                val wrapper = JSONObject()
                wrapper.put("formats", array)
                wrapper
            } catch (ex: Exception) {
                throw IllegalArgumentException("Invalid JSON response received from API")
            }
        }

        // Check if API returned an error status or message
        val status = root.opt("status")
        val success = root.optBoolean("success", true)
        val errorMessage = root.optString("error", root.optString("message", ""))
        if (status == false || status == 0 || (!success && errorMessage.isNotEmpty())) {
            if (errorMessage.isNotEmpty() && !errorMessage.equals("null", ignoreCase = true)) {
                throw IllegalStateException(errorMessage)
            }
        }

        // Check for nested "data", "result", "response", or "video" container
        val mainObj = findMainObject(root)

        val title = extractTitle(mainObj, root) ?: extractTitleFromUrl(originalUrl)
        val thumbnail = extractThumbnail(mainObj, root)
        val duration = extractDuration(mainObj, root)
        val author = extractAuthor(mainObj, root)
        val platform = detectPlatform(originalUrl, mainObj, root)

        val formats = extractFormats(originalUrl, mainObj, root)

        if (formats.isEmpty()) {
            // Check TikWM API structure: data.hdplay, data.play, data.wmplay, data.music
            val tikwmHdPlay = resolveTikWmUrl(mainObj.optString("hdplay", ""))
            val tikwmPlay = resolveTikWmUrl(mainObj.optString("play", ""))
            val tikwmWmPlay = resolveTikWmUrl(mainObj.optString("wmplay", ""))
            val tikwmMusic = resolveTikWmUrl(mainObj.optString("music", ""))

            if (tikwmHdPlay != null || tikwmPlay != null) {
                val tikwmFormats = mutableListOf<MediaQualityOption>()
                val standardSizeStr = extractSize(mainObj)
                val hdSizeBytes = mainObj.optLong("hd_size", 0L)
                val hdSizeStr = if (hdSizeBytes > 0L) formatBytes(hdSizeBytes) else standardSizeStr

                // 1. True Full HD (hdplay, no watermark) ALWAYS FIRST when available
                if (tikwmHdPlay != null) {
                    tikwmFormats.add(
                        MediaQualityOption(
                            quality = "HD 1080p (No Watermark)",
                            downloadUrl = tikwmHdPlay,
                            audioUrl = null,
                            format = "mp4",
                            fileSize = hdSizeStr,
                            mediaType = MediaType.VIDEO,
                            hasAudio = true
                        )
                    )
                }

                // 2. Direct Standard Play stream (no watermark)
                if (tikwmPlay != null && tikwmPlay != tikwmHdPlay) {
                    tikwmFormats.add(
                        MediaQualityOption(
                            quality = if (tikwmHdPlay == null) "HD (No Watermark)" else "Standard (No Watermark)",
                            downloadUrl = tikwmPlay,
                            audioUrl = null,
                            format = "mp4",
                            fileSize = standardSizeStr,
                            mediaType = MediaType.VIDEO,
                            hasAudio = true
                        )
                    )
                }

                if (tikwmWmPlay != null && tikwmWmPlay != tikwmPlay && tikwmWmPlay != tikwmHdPlay) {
                    tikwmFormats.add(
                        MediaQualityOption(
                            quality = "With Watermark",
                            downloadUrl = tikwmWmPlay,
                            audioUrl = null,
                            format = "mp4",
                            fileSize = null,
                            mediaType = MediaType.VIDEO,
                            hasAudio = true
                        )
                    )
                }
                if (tikwmMusic != null) {
                    tikwmFormats.add(
                        MediaQualityOption(
                            quality = "Audio Only (MP3)",
                            downloadUrl = tikwmMusic,
                            audioUrl = null,
                            format = "mp3",
                            fileSize = null,
                            mediaType = MediaType.AUDIO,
                            hasAudio = true,
                            isAudioOnly = true
                        )
                    )
                }

                return VideoMetadata(
                    originalUrl = originalUrl,
                    title = title,
                    thumbnailUrl = thumbnail,
                    duration = duration,
                    sourcePlatform = platform.ifBlank { "TikTok" },
                    author = author,
                    availableFormats = tikwmFormats,
                    rawJson = rawJson
                )
            }

            val directUrl = extractDirectUrl(mainObj, root)
            if (directUrl != null && directUrl.startsWith("http")) {
                val isAudio = isAudioUrl(directUrl)
                val singleFormat = MediaQualityOption(
                    quality = if (isAudio) "Audio (Original)" else "Default Quality (Video + Audio)",
                    downloadUrl = directUrl,
                    format = detectFormatFromUrl(directUrl),
                    fileSize = extractSize(mainObj),
                    mediaType = if (isAudio) MediaType.AUDIO else MediaType.VIDEO,
                    hasAudio = true
                )
                return VideoMetadata(
                    originalUrl = originalUrl,
                    title = title,
                    thumbnailUrl = thumbnail,
                    duration = duration,
                    sourcePlatform = platform,
                    author = author,
                    availableFormats = listOf(singleFormat),
                    rawJson = rawJson
                )
            } else {
                throw IllegalStateException("This video link is not supported.")
            }
        }

        return VideoMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = thumbnail,
            duration = duration,
            sourcePlatform = platform,
            author = author,
            availableFormats = formats,
            rawJson = rawJson
        )
    }

    private fun findMainObject(root: JSONObject): JSONObject {
        val candidates = listOf("data", "result", "video", "info", "response", "item", "media")
        for (key in candidates) {
            val obj = root.optJSONObject(key)
            if (obj != null) return obj
        }
        return root
    }

    private fun extractTitle(vararg objects: JSONObject): String? {
        val titleKeys = listOf(
            "title", "video_title", "name", "caption", "description", "text", "heading"
        )
        for (obj in objects) {
            for (key in titleKeys) {
                val value = obj.optString(key, "")
                if (value.isNotBlank() && !value.equals("null", ignoreCase = true)) {
                    return value.trim()
                }
            }
        }
        return null
    }

    private fun extractThumbnail(vararg objects: JSONObject): String? {
        val thumbKeys = listOf(
            "thumbnail", "thumb", "image", "cover", "poster", "preview", "picture", "thumbnail_url"
        )
        for (obj in objects) {
            for (key in thumbKeys) {
                val value = obj.optString(key, "")
                if (value.startsWith("http")) {
                    return value
                }
            }
        }
        return null
    }

    private fun extractDuration(vararg objects: JSONObject): String? {
        val durationKeys = listOf("duration", "duration_string", "length", "video_duration", "time")
        for (obj in objects) {
            for (key in durationKeys) {
                val opt = obj.opt(key)
                if (opt != null) {
                    when (opt) {
                        is Number -> {
                            val seconds = opt.toLong()
                            if (seconds > 0) return formatDurationSeconds(seconds)
                        }
                        is String -> {
                            if (opt.isNotBlank() && !opt.equals("null", ignoreCase = true)) {
                                val parsedSec = opt.toLongOrNull()
                                return if (parsedSec != null && parsedSec > 0) {
                                    formatDurationSeconds(parsedSec)
                                } else {
                                    opt.trim()
                                }
                            }
                        }
                    }
                }
            }
        }
        return null
    }

    private fun extractAuthor(vararg objects: JSONObject): String? {
        val authorKeys = listOf("author", "creator", "uploader", "channel", "owner", "user", "channel_title")
        for (obj in objects) {
            for (key in authorKeys) {
                val opt = obj.opt(key)
                if (opt is JSONObject) {
                    val name = opt.optString("name", opt.optString("username", ""))
                    if (name.isNotBlank()) return name
                } else if (opt is String && opt.isNotBlank() && !opt.equals("null", ignoreCase = true)) {
                    return opt.trim()
                }
            }
        }
        return null
    }

    private fun detectPlatform(originalUrl: String, vararg objects: JSONObject): String {
        for (obj in objects) {
            val p = obj.optString("platform", obj.optString("source", obj.optString("extractor", "")))
            if (p.isNotBlank() && !p.equals("null", ignoreCase = true)) {
                return p.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
        }

        val lower = originalUrl.lowercase(Locale.ROOT)
        return when {
            "youtube.com" in lower || "youtu.be" in lower -> "YouTube"
            "facebook.com" in lower || "fb.watch" in lower -> "Facebook"
            "instagram.com" in lower -> "Instagram"
            "tiktok.com" in lower -> "TikTok"
            "twitter.com" in lower || "x.com" in lower -> "X / Twitter"
            "pinterest.com" in lower || "pin.it" in lower -> "Pinterest"
            "reddit.com" in lower -> "Reddit"
            "vimeo.com" in lower -> "Vimeo"
            "dailymotion.com" in lower -> "Dailymotion"
            "threads.net" in lower -> "Threads"
            "snapchat.com" in lower -> "Snapchat"
            else -> "Web Video"
        }
    }

    private fun extractDirectUrl(vararg objects: JSONObject): String? {
        val urlKeys = listOf("url", "download_url", "video_url", "link", "download", "src", "stream_url", "media")
        for (obj in objects) {
            for (key in urlKeys) {
                val v = obj.optString(key, "")
                if (v.startsWith("http")) return v
            }
        }
        return null
    }

    private fun extractSize(obj: JSONObject): String? {
        val sizeKeys = listOf("formatted_size", "size", "filesize", "filesize_str", "size_bytes")
        for (k in sizeKeys) {
            val v = obj.opt(k) ?: continue
            when (v) {
                is String -> if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) return v.trim()
                is Number -> {
                    val bytes = v.toLong()
                    if (bytes > 0) return formatBytes(bytes)
                }
            }
        }
        return null
    }

    /**
     * Extracts formats, verifies audio availability, and pairs separate video & audio streams for complete playback
     */
    private fun extractFormats(originalUrl: String, vararg objects: JSONObject): List<MediaQualityOption> {
        val rawFormats = mutableListOf<RawFormatInfo>()
        val arrayKeys = listOf(
            "formats", "medias", "urls", "links", "videos", "downloads", "qualities", "stream", "download_links",
            "images", "photos", "slides", "album", "pictures"
        )

        var bestAacAudioUrl: String? = null
        var bestOpusAudioUrl: String? = null
        var bestGeneralAudioUrl: String? = null

        // 1. First pass: extract all formats and discover available audio streams
        for (obj in objects) {
            // Also check root/object level companion audio
            val rootAudioUrl = obj.optString("audio", obj.optString("audio_url", obj.optString("audio_stream", "")))
            if (rootAudioUrl.startsWith("http")) {
                bestGeneralAudioUrl = rootAudioUrl
                if (rootAudioUrl.contains(".m4a") || rootAudioUrl.contains(".aac")) {
                    bestAacAudioUrl = rootAudioUrl
                }
            }

            for (key in arrayKeys) {
                val array = obj.optJSONArray(key) ?: continue
                for (i in 0 until array.length()) {
                    val item = array.opt(i)
                    when (item) {
                        is JSONObject -> {
                            val formatUrl = extractDirectUrl(item)
                            if (!formatUrl.isNullOrBlank() && formatUrl.startsWith("http")) {
                                val qualityStr = item.optString("quality", item.optString("resolution", item.optString("format_id", item.optString("label", ""))))
                                val ext = item.optString("ext", item.optString("extension", item.optString("format", detectFormatFromUrl(formatUrl)))).lowercase(Locale.ROOT)
                                val size = extractSize(item)
                                val vcodec = item.optString("vcodec", "")
                                val acodec = item.optString("acodec", "")
                                val companionAudio = item.optString("audio_url", item.optString("audio", ""))
                                val mimeType = item.optString("mimeType", item.optString("mime", "")).lowercase(Locale.ROOT)
                                val typeStr = item.optString("type", "").lowercase(Locale.ROOT)
                                val formatId = item.optInt("formatId", item.optInt("itag", -1))
                                val audioQuality = item.opt("audioQuality")
                                val isAudioFlag = item.optBoolean("is_audio", false)

                                val isAudioOnly = isAudioFlag ||
                                        typeStr == "audio" ||
                                        vcodec.equals("none", ignoreCase = true) ||
                                        mimeType.startsWith("audio/") ||
                                        ext in listOf("mp3", "m4a", "aac", "wav", "ogg", "opus") ||
                                        qualityStr.contains("audio", ignoreCase = true) ||
                                        qualityStr.contains("kb/s", ignoreCase = true) ||
                                        formatId in listOf(140, 139, 251, 250, 249)

                                val isAac = ext in listOf("m4a", "aac", "mp4") ||
                                        mimeType.contains("mp4a") ||
                                        formatId in listOf(140, 139) ||
                                        qualityStr.contains("m4a", true) ||
                                        qualityStr.contains("aac", true)
                                val isOpus = ext in listOf("opus", "webm", "ogg") ||
                                        mimeType.contains("opus") ||
                                        mimeType.contains("vorbis") ||
                                        formatId in listOf(251, 250, 249)

                                if (isAudioOnly) {
                                    if (isAac && bestAacAudioUrl == null) {
                                        bestAacAudioUrl = formatUrl
                                    } else if (isOpus && bestOpusAudioUrl == null) {
                                        bestOpusAudioUrl = formatUrl
                                    }
                                    if (bestGeneralAudioUrl == null) {
                                        bestGeneralAudioUrl = formatUrl
                                    }
                                }

                                val isKnownMuxed = formatId in listOf(18, 22) ||
                                        (mimeType.contains("video/") && (mimeType.contains("mp4a") || mimeType.contains("opus") || mimeType.contains("aac")))
                                val isExplicitNoAudio = acodec.equals("none", ignoreCase = true) ||
                                        item.optBoolean("has_audio", true) == false ||
                                        item.optBoolean("no_audio", false) ||
                                        item.optInt("audio_channels", 1) == 0 ||
                                        ((audioQuality == null || audioQuality == JSONObject.NULL || audioQuality == "null") && (typeStr == "video" || mimeType.startsWith("video/")) && !isKnownMuxed)

                                val isDashVideoOnly = !isAudioOnly && (
                                    isExplicitNoAudio ||
                                    (!isKnownMuxed && (
                                        formatId in listOf(137, 248, 271, 313, 400, 401, 399, 136, 247, 135, 244, 134, 243, 133, 242, 160, 278) ||
                                        qualityStr.contains("1080", true) || qualityStr.contains("1440", true) || qualityStr.contains("2160", true) ||
                                        qualityStr.contains("2K", true) || qualityStr.contains("4K", true) || qualityStr.contains("8K", true) ||
                                        (qualityStr.contains("720", true) && mimeType.contains("video/") && !mimeType.contains("mp4a"))
                                    ))
                                )

                                val isVideoOnly = !isAudioOnly && isDashVideoOnly
                                val hasMuxedAudio = !isAudioOnly && isKnownMuxed && !isDashVideoOnly

                                val isImageItem = !isAudioOnly && (
                                    key in listOf("images", "photos", "slides", "album", "pictures") ||
                                        mimeType.startsWith("image/") ||
                                        ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg")
                                )

                                rawFormats.add(
                                    RawFormatInfo(
                                        url = formatUrl,
                                        companionAudioUrl = if (companionAudio.startsWith("http")) companionAudio else null,
                                        rawQuality = qualityStr,
                                        ext = ext,
                                        size = size,
                                        isAudioOnly = isAudioOnly && !isImageItem,
                                        isVideoOnly = isVideoOnly && !isImageItem,
                                        hasMuxedAudio = hasMuxedAudio && !isImageItem,
                                        isImage = isImageItem,
                                        mimeType = mimeType,
                                        vcodec = vcodec,
                                        formatId = formatId
                                    )
                                )
                            }
                        }
                        is String -> {
                            if (item.startsWith("http")) {
                                val isAudio = isAudioUrl(item)
                                if (isAudio) {
                                    if (bestGeneralAudioUrl == null) bestGeneralAudioUrl = item
                                    if (item.contains(".m4a") || item.contains(".aac")) bestAacAudioUrl = item
                                }
                                rawFormats.add(
                                    RawFormatInfo(
                                        url = item,
                                        companionAudioUrl = null,
                                        rawQuality = if (isAudio) "Audio" else "Video",
                                        ext = detectFormatFromUrl(item),
                                        size = null,
                                        isAudioOnly = isAudio,
                                        isVideoOnly = false,
                                        hasMuxedAudio = !isAudio
                                    )
                                )
                            }
                        }
                    }
                }
                if (rawFormats.isNotEmpty()) break
            }
            if (rawFormats.isNotEmpty()) break
        }

        // 2. Second pass: Construct final MediaQualityOption list ensuring Audio + Video availability
        val result = mutableListOf<MediaQualityOption>()

        for (rf in rawFormats) {
            val isAudio = rf.isAudioOnly
            val isImage = rf.isImage
            val ext = rf.ext.ifBlank { if (isAudio) "mp3" else if (isImage) "jpg" else "mp4" }
            val cleanQuality = if (isImage) {
                if (rf.rawQuality.isNotBlank() && !rf.rawQuality.equals("null", ignoreCase = true)) rf.rawQuality else "Photo (HD)"
            } else {
                formatQualityLabel(rf.rawQuality, isAudio, ext)
            }

            if (isImage) {
                result.add(
                    MediaQualityOption(
                        quality = cleanQuality,
                        downloadUrl = rf.url,
                        audioUrl = null,
                        format = ext,
                        fileSize = rf.size,
                        mediaType = MediaType.OTHER,
                        hasAudio = false,
                        isAudioOnly = false,
                        isVideoOnly = false,
                        note = "High Quality Image"
                    )
                )
            } else if (isAudio) {
                // Standalone Audio Option
                result.add(
                    MediaQualityOption(
                        quality = cleanQuality,
                        downloadUrl = rf.url,
                        audioUrl = null,
                        format = ext,
                        fileSize = rf.size,
                        mediaType = MediaType.AUDIO,
                        hasAudio = true,
                        isAudioOnly = true,
                        isVideoOnly = false
                    )
                )
            } else {
                // Video Option: Choose matching container companion audio for lossless native merge
                val isMp4Video = ext.contains("mp4") || rf.mimeType.contains("mp4") || rf.vcodec.contains("avc") || rf.vcodec.contains("h264") || rf.vcodec.contains("av01")
                val isWebmVideo = ext.contains("webm") || rf.mimeType.contains("webm") || rf.vcodec.contains("vp9") || rf.vcodec.contains("vp8")

                val matchedAudio = when {
                    isMp4Video -> bestAacAudioUrl ?: bestGeneralAudioUrl ?: bestOpusAudioUrl
                    isWebmVideo -> bestOpusAudioUrl ?: bestGeneralAudioUrl ?: bestAacAudioUrl
                    else -> bestAacAudioUrl ?: bestGeneralAudioUrl ?: bestOpusAudioUrl
                }

                val pairedAudio = rf.companionAudioUrl ?: if (rf.isVideoOnly || !rf.hasMuxedAudio) matchedAudio else null
                val finalHasAudio = rf.hasMuxedAudio || pairedAudio != null

                val note = if (!finalHasAudio) "Audio is not available for this download." else null

                result.add(
                    MediaQualityOption(
                        quality = cleanQuality,
                        downloadUrl = rf.url,
                        audioUrl = pairedAudio,
                        format = ext,
                        fileSize = rf.size,
                        mediaType = MediaType.VIDEO,
                        hasAudio = finalHasAudio,
                        isVideoOnly = rf.isVideoOnly && pairedAudio == null,
                        isAudioOnly = false,
                        note = note
                    )
                )
            }
        }

        // If no dedicated audio option was found in API formats, synthesize an Audio option from best audio stream
        val hasAudioOption = result.any { it.mediaType == MediaType.AUDIO }
        if (!hasAudioOption) {
            val audioSource = bestAacAudioUrl ?: bestGeneralAudioUrl ?: result.firstOrNull { it.hasAudio }?.downloadUrl
            if (audioSource != null) {
                result.add(
                    MediaQualityOption(
                        quality = "Audio Only (M4A / MP3)",
                        downloadUrl = audioSource,
                        audioUrl = null,
                        format = "m4a",
                        fileSize = null,
                        mediaType = MediaType.AUDIO,
                        hasAudio = true,
                        isAudioOnly = true,
                        isVideoOnly = false,
                        note = "Pure audio stream (no video)"
                    )
                )
            }
        }

        // Sort to prioritize highest-resolution Video + Audio options at the top
        return result.distinctBy { "${it.quality}_${it.format}_${it.downloadUrl}_${it.audioUrl}" }
            .sortedWith(
                compareByDescending<MediaQualityOption> { it.mediaType == MediaType.VIDEO && it.hasAudio }
                    .thenByDescending { it.mediaType == MediaType.VIDEO }
                    .thenByDescending { if (it.mediaType == MediaType.VIDEO) parseResolutionScore(it.quality) else 0 }
                    .thenByDescending { if (it.mediaType == MediaType.VIDEO) it.format.equals("mp4", ignoreCase = true) else false }
                    .thenByDescending { if (it.mediaType == MediaType.VIDEO) it.audioUrl == null else false }
                    .thenByDescending { it.hasAudio }
                    .thenByDescending { it.mediaType == MediaType.AUDIO }
                    .thenByDescending { if (it.mediaType == MediaType.AUDIO) parseAudioBitrateScore(it.quality) else 0 }
            )
    }

    private fun resolveTikWmUrl(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isBlank() || trimmed.equals("null", ignoreCase = true) -> null
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("/") -> "https://www.tikwm.com$trimmed"
            else -> null
        }
    }

    private fun parseResolutionScore(quality: String): Int {
        val q = quality.lowercase(Locale.ROOT)
        return when {
            q.contains("4320") || q.contains("8k") -> 4320
            q.contains("2160") || q.contains("4k") -> 2160
            q.contains("1440") || q.contains("2k") -> 1440
            q.contains("1080") || q.contains("fhd") || q.contains("full hd") -> 1080
            q.contains("720") || q.contains("hd") -> 720
            q.contains("480") || q.contains("sd") -> 480
            q.contains("360") -> 360
            q.contains("240") -> 240
            q.contains("144") -> 144
            else -> 0
        }
    }

    private fun parseAudioBitrateScore(quality: String): Int {
        return Regex("(\\d+)").find(quality)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private data class RawFormatInfo(
        val url: String,
        val companionAudioUrl: String?,
        val rawQuality: String,
        val ext: String,
        val size: String?,
        val isAudioOnly: Boolean,
        val isVideoOnly: Boolean,
        val hasMuxedAudio: Boolean,
        val isImage: Boolean = false,
        val mimeType: String = "",
        val vcodec: String = "",
        val formatId: Int = -1
    )

    private fun formatQualityLabel(rawQuality: String, isAudio: Boolean, ext: String): String {
        if (rawQuality.isBlank() || rawQuality.equals("null", ignoreCase = true)) {
            return if (isAudio) "Audio (${ext.uppercase(Locale.ROOT)})" else "Video (${ext.uppercase(Locale.ROOT)})"
        }
        val q = rawQuality.trim()
        return when {
            q.equals("4320", true) || q.equals("4320p", true) || q.equals("8k", true) -> "4320p 8K"
            q.equals("2160", true) || q.equals("2160p", true) || q.equals("4k", true) -> "2160p 4K UHD"
            q.equals("1440", true) || q.equals("1440p", true) || q.equals("2k", true) -> "1440p 2K QHD"
            q.equals("1080", true) || q.equals("1080p", true) -> "1080p Full HD"
            q.equals("720", true) || q.equals("720p", true) -> "720p HD"
            q.equals("480", true) || q.equals("480p", true) -> "480p SD"
            q.equals("360", true) || q.equals("360p", true) -> "360p"
            q.equals("240", true) || q.equals("240p", true) -> "240p"
            q.equals("144", true) || q.equals("144p", true) -> "144p"
            isAudio && !q.lowercase(Locale.ROOT).contains("audio") -> "$q Audio"
            else -> q
        }
    }

    private fun detectFormatFromUrl(url: String): String {
        val clean = url.substringBefore("?").lowercase(Locale.ROOT)
        return when {
            clean.endsWith(".mp4") -> "mp4"
            clean.endsWith(".m4a") -> "m4a"
            clean.endsWith(".mp3") -> "mp3"
            clean.endsWith(".webm") -> "webm"
            clean.endsWith(".mkv") -> "mkv"
            clean.endsWith(".3gp") -> "3gp"
            clean.endsWith(".aac") -> "aac"
            clean.endsWith(".wav") -> "wav"
            else -> "mp4"
        }
    }

    private fun isAudioUrl(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase(Locale.ROOT)
        return clean.endsWith(".mp3") || clean.endsWith(".m4a") || clean.endsWith(".aac") || clean.endsWith(".wav")
    }

    private fun extractTitleFromUrl(url: String): String {
        val clean = url.trim().removeSuffix("/").substringAfterLast("/")
        return if (clean.isNotBlank() && clean.length > 3) {
            "Video_${clean.take(20)}"
        } else {
            "Video_${System.currentTimeMillis() % 10000}"
        }
    }

    private fun formatDurationSeconds(rawSeconds: Long): String {
        // Only treat value as milliseconds when larger than 24 hours of seconds (86,400)
        // so valid long-video durations like 3600s (1 hr) or 7200s (2 hr) are never corrupted.
        val seconds = if (rawSeconds > 86_400L) {
            rawSeconds / 1000L
        } else {
            rawSeconds
        }
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, 3)
        return String.format(
            Locale.getDefault(),
            "%.1f %s",
            bytes / Math.pow(1024.0, digitGroups.toDouble()),
            units[digitGroups]
        )
    }
}
