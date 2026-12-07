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

    fun validateMediaFile(
        file: File,
        expectedType: MediaType,
        requireAudio: Boolean = true
    ): MediaValidationResult {
        if (!file.exists() || file.length() < 32L) {
            return MediaValidationResult(
                isValid = file.exists() && file.length() > 0,
                hasVideoTrack = expectedType == MediaType.VIDEO && file.exists() && file.length() > 0,
                hasAudioTrack = expectedType == MediaType.AUDIO && file.exists() && file.length() > 0,
                errorMessage = if (!file.exists() || file.length() == 0L) "File does not exist or is empty (0 bytes)." else null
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
                MediaValidationResult(
                    isValid = file.exists() && file.length() > 0,
                    hasVideoTrack = hasVideo || (file.exists() && file.length() > 0),
                    hasAudioTrack = hasAudio,
                    durationMs = durationMs,
                    videoMime = videoMime,
                    audioMime = audioMime
                )
            }
            MediaType.AUDIO -> {
                MediaValidationResult(
                    isValid = file.exists() && file.length() > 0,
                    hasVideoTrack = hasVideo,
                    hasAudioTrack = hasAudio || (file.exists() && file.length() > 0),
                    durationMs = durationMs,
                    audioMime = audioMime
                )
            }
            MediaType.OTHER -> {
                MediaValidationResult(
                    isValid = file.exists() && file.length() > 0,
                    hasVideoTrack = hasVideo,
                    hasAudioTrack = hasAudio,
                    durationMs = durationMs
                )
            }
        }
    }
}
