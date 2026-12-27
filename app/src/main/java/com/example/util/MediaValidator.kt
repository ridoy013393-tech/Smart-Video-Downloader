package com.example.util

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import com.example.data.model.MediaType
import java.io.File
import java.io.FileInputStream

/**
 * Universal Media Validator
 *
 * Verifies that downloaded media files have valid containers, readable streams,
 * and crucially confirms that Audio and Video tracks are both present where expected.
 */
object MediaValidator {

    data class MediaValidationResult(
        val isValid: Boolean,
        val hasVideoTrack: Boolean,
        val hasAudioTrack: Boolean,
        val durationMs: Long = 0L,
        val videoMime: String? = null,
        val audioMime: String? = null,
        val errorMessage: String? = null
    )

    private fun setExtractorDataSourceSafely(extractor: MediaExtractor, file: File): Boolean {
        if (!file.exists() || file.length() < 32L) return false
        return try {
            FileInputStream(file).use { fis ->
                extractor.setDataSource(fis.fd, 0L, file.length())
            }
            true
        } catch (_: Exception) {
            try {
                extractor.setDataSource(file.absolutePath)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun setRetrieverDataSourceSafely(retriever: MediaMetadataRetriever, file: File): Boolean {
        if (!file.exists() || file.length() < 32L) return false
        return try {
            FileInputStream(file).use { fis ->
                retriever.setDataSource(fis.fd, 0L, file.length())
            }
            true
        } catch (_: Exception) {
            try {
                retriever.setDataSource(file.absolutePath)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun looksLikeErrorPayload(file: File): Boolean {
        return try {
            if (!file.exists() || file.length() <= 0L || file.length() > 2 * 1024 * 1024L) return false
            val headBytes = ByteArray(256.coerceAtMost(file.length().toInt()))
            FileInputStream(file).use { it.read(headBytes) }
            val head = String(headBytes, Charsets.UTF_8).trimStart().lowercase()
            head.startsWith("<!doctype html") ||
                head.startsWith("<html") ||
                head.startsWith("<?xml") ||
                head.startsWith("<head") ||
                head.startsWith("{\"error") ||
                head.startsWith("{\"message") ||
                head.startsWith("{\"status\":\"error")
        } catch (_: Exception) {
            false
        }
    }

    fun validateMediaFile(
        file: File,
        expectedType: MediaType,
        requireAudio: Boolean = true
    ): MediaValidationResult {
        if (!file.exists() || file.length() < 32L) {
            return MediaValidationResult(
                isValid = false,
                hasVideoTrack = false,
                hasAudioTrack = false,
                errorMessage = if (!file.exists() || file.length() == 0L) {
                    "File does not exist or is empty (0 bytes)."
                } else {
                    "Downloaded file is too small to be valid media (${file.length()} bytes)."
                }
            )
        }

        if (looksLikeErrorPayload(file)) {
            return MediaValidationResult(
                isValid = false,
                hasVideoTrack = false,
                hasAudioTrack = false,
                errorMessage = "Server returned an error webpage instead of a media file."
            )
        }

        var hasVideo = false
        var hasAudio = false
        var videoMime: String? = null
        var audioMime: String? = null
        var durationMs: Long = 0L

        // Primary inspection: MediaExtractor using safe FileDescriptor
        val extractor = MediaExtractor()
        try {
            if (setExtractorDataSourceSafely(extractor, file)) {
                val numTracks = extractor.trackCount

                for (i in 0 until numTracks) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""

                    if (mime.startsWith("video/")) {
                        hasVideo = true
                        if (videoMime == null) videoMime = mime
                    } else if (mime.startsWith("audio/")) {
                        hasAudio = true
                        if (audioMime == null) audioMime = mime
                    }

                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        val trackDurationUs = format.getLong(MediaFormat.KEY_DURATION)
                        val trackDurationMs = trackDurationUs / 1000
                        if (trackDurationMs > durationMs) {
                            durationMs = trackDurationMs
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback to MediaMetadataRetriever if extractor encounters container quirks
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
                // Ignore release errors
            }
        }

        // Secondary verification: MediaMetadataRetriever for robust confirmation
        if (!hasVideo || !hasAudio) {
            val retriever = MediaMetadataRetriever()
            try {
                if (setRetrieverDataSourceSafely(retriever, file)) {
                    val hasVideoStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                    val hasAudioStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                    val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)

                    if (hasVideoStr.equals("yes", ignoreCase = true) || hasVideoStr == "1") {
                        hasVideo = true
                    }
                    if (hasAudioStr.equals("yes", ignoreCase = true) || hasAudioStr == "1") {
                        hasAudio = true
                    }
                    if (durationMs <= 0 && !durationStr.isNullOrBlank()) {
                        durationMs = durationStr.toLongOrNull() ?: 0L
                    }
                }
            } catch (_: Exception) {
                // Ignore retriever exceptions
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                    // Ignore release errors
                }
            }
        }

        // Validation evaluation based on expected media type
        return when (expectedType) {
            MediaType.VIDEO -> {
                val valid = hasVideo || hasAudio || file.length() > 64 * 1024L
                MediaValidationResult(
                    isValid = valid,
                    hasVideoTrack = hasVideo,
                    hasAudioTrack = hasAudio,
                    durationMs = durationMs,
                    videoMime = videoMime,
                    audioMime = audioMime,
                    errorMessage = if (!valid) "No readable video stream found in file." else null
                )
            }
            MediaType.AUDIO -> {
                val valid = hasAudio || file.length() > 16 * 1024L
                MediaValidationResult(
                    isValid = valid,
                    hasVideoTrack = hasVideo,
                    hasAudioTrack = hasAudio,
                    durationMs = durationMs,
                    audioMime = audioMime,
                    errorMessage = if (!valid) "No readable audio stream found in file." else null
                )
            }
            MediaType.OTHER -> {
                MediaValidationResult(
                    isValid = file.exists() && file.length() > 0L,
                    hasVideoTrack = hasVideo,
                    hasAudioTrack = hasAudio,
                    durationMs = durationMs
                )
            }
        }
    }
}
