package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.remote.CentralApiConfig
import com.example.data.remote.VideoAnalysisResult
import com.example.data.remote.VideoInfoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object ThumbnailDownloader {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val videoInfoRepository by lazy { VideoInfoRepository() }

    /**
     * Extracts and downloads thumbnail in 1-click from any supported link,
     * saving it properly into MediaStore / Gallery under Pictures/SmartDownloader.
     */
    suspend fun downloadThumbnail(
        context: Context,
        rawUrl: String
    ): Result<Pair<String, Uri>> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || (!trimmed.startsWith("http://") && !trimmed.startsWith("https://"))) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid HTTP or HTTPS link."))
        }

        try {
            var resolvedImageUrl: String? = null
            var resolvedTitle: String = "Thumbnail"

            // Case 1: Direct image link
            val lower = trimmed.lowercase()
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
                resolvedImageUrl = trimmed
                resolvedTitle = "Direct_Image"
            }

            // Case 2: YouTube link pattern
            if (resolvedImageUrl == null && (trimmed.contains("youtube.com") || trimmed.contains("youtu.be"))) {
                val ytId = extractYoutubeId(trimmed)
                if (ytId != null) {
                    val maxRes = "https://img.youtube.com/vi/$ytId/maxresdefault.jpg"
                    if (isUrlReachable(maxRes)) {
                        resolvedImageUrl = maxRes
                    } else {
                        resolvedImageUrl = "https://img.youtube.com/vi/$ytId/hqdefault.jpg"
                    }
                    resolvedTitle = "YouTube_$ytId"
                }
            }

            // Case 3: Universal video parser for Facebook, Instagram, TikTok, Twitter/X, etc.
            if (resolvedImageUrl == null) {
                try {
                    when (val result = videoInfoRepository.analyzeVideoUrl(trimmed)) {
                        is VideoAnalysisResult.Success -> {
                            val thumb = result.metadata.thumbnailUrl
                            if (!thumb.isNullOrBlank()) {
                                resolvedImageUrl = thumb
                                resolvedTitle = result.metadata.title.ifBlank { "Media_Thumbnail" }
                            }
                        }
                        else -> {}
                    }
                } catch (_: Exception) {}
            }

            // Case 4: Web OpenGraph fallback
            if (resolvedImageUrl == null) {
                val ogInfo = extractOpenGraphImage(trimmed)
                if (ogInfo != null) {
                    resolvedImageUrl = ogInfo.first
                    if (ogInfo.second.isNotBlank()) resolvedTitle = ogInfo.second
                }
            }

            if (resolvedImageUrl == null || resolvedImageUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("No thumbnail found for this media link."))
            }

            // Download image bytes
            val request = Request.Builder()
                .url(resolvedImageUrl)
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .header("Accept", "image/*,*/*;q=0.8")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                response.close()
                return@withContext Result.failure(IllegalStateException("Failed to download image (HTTP ${response.code})"))
            }

            val body = response.body ?: throw IllegalStateException("Empty image response body")
            val contentType = body.contentType()?.toString()?.lowercase() ?: "image/jpeg"
            val imageBytes = body.bytes()
            response.close()

            if (imageBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Downloaded image file is empty."))
            }

            val extension = when {
                contentType.contains("png") || resolvedImageUrl.endsWith(".png", true) -> "png"
                contentType.contains("webp") || resolvedImageUrl.endsWith(".webp", true) -> "webp"
                else -> "jpg"
            }

            val mimeType = when (extension) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }

            val cleanTitle = resolvedTitle
                .replace(Regex("[^a-zA-Z0-9\\-_\\s]"), "")
                .trim()
                .replace("\\s+".toRegex(), "_")
                .take(35)
                .ifBlank { "thumb" }

            val fileName = "Thumb_${cleanTitle}_${System.currentTimeMillis()}.$extension"

            // Save to MediaStore (Pictures/SmartDownloader)
            val savedUri = saveImageToMediaStore(context, fileName, mimeType, imageBytes)
            Result.success(Pair(fileName, savedUri))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractYoutubeId(url: String): String? {
        val pattern = Pattern.compile("(?:v=|/shorts/|youtu\\.be/|embed/|/v/)([a-zA-Z0-9_-]{11})")
        val matcher = pattern.matcher(url)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun isUrlReachable(url: String): Boolean {
        return try {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .build()
            val resp = okHttpClient.newCall(req).execute()
            val code = resp.code
            resp.close()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private fun extractOpenGraphImage(pageUrl: String): Pair<String, String>? {
        return try {
            val req = Request.Builder()
                .url(pageUrl)
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .build()
            val resp = okHttpClient.newCall(req).execute()
            if (!resp.isSuccessful) {
                resp.close()
                return null
            }
            val html = resp.body?.string() ?: ""
            resp.close()

            val imgMatcher = Pattern.compile("<meta\\s+(?:property|name)=[\"'](?:og:image|twitter:image)[\"']\\s+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
            val imgUrl = if (imgMatcher.find()) imgMatcher.group(1) else null

            val titleMatcher = Pattern.compile("<meta\\s+(?:property|name)=[\"']og:title[\"']\\s+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
            val title = if (titleMatcher.find()) titleMatcher.group(1) else "Thumbnail"

            if (imgUrl != null && (imgUrl.startsWith("http://") || imgUrl.startsWith("https://"))) {
                Pair(imgUrl, title ?: "Thumbnail")
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun saveImageToMediaStore(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Uri {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SmartDownloader")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, contentValues)
                ?: throw IllegalStateException("Could not create MediaStore entry")

            resolver.openOutputStream(uri)?.use { os ->
                os.write(bytes)
            }

            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
            return uri
        } else {
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val appDir = File(picturesDir, "SmartDownloader")
            if (!appDir.exists()) appDir.mkdirs()

            val targetFile = File(appDir, fileName)
            targetFile.writeBytes(bytes)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(mimeType),
                null
            )
            return Uri.fromFile(targetFile)
        }
    }
}
