package com.example.data.model

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class MediaType {
    VIDEO,
    AUDIO,
    OTHER
}

enum class AppTheme {
    SYSTEM,
    DARK,
    LIGHT
}

data class MediaQualityOption(
    val quality: String,
    val downloadUrl: String,
    val audioUrl: String? = null,
    val format: String = "mp4",
    val fileSize: String? = null,
    val mediaType: MediaType = MediaType.VIDEO,
    val hasAudio: Boolean = true,
    val isVideoOnly: Boolean = false,
    val isAudioOnly: Boolean = false,
    val note: String? = null
)

data class VideoMetadata(
    val originalUrl: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val duration: String? = null,
    val sourcePlatform: String? = null,
    val author: String? = null,
    val description: String? = null,
    val availableFormats: List<MediaQualityOption> = emptyList(),
    val rawJson: String? = null
)

data class DownloadProgressInfo(
    val id: Long,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progressPercentage: Int = 0,
    val speedBytesPerSec: Long = 0L,
    val remainingSeconds: Long = 0L,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val errorMessage: String? = null,
    val isMuxing: Boolean = false
)

enum class BatchQualityPreset(val title: String, val subtitle: String) {
    BEST_VIDEO("Best Video", "Highest available video (up to 4K / 1080p)"),
    STANDARD_VIDEO("Standard Video", "Balanced quality (480p / 360p)"),
    AUDIO_ONLY("Audio Only", "Extract MP3 / M4A audio only")
}

enum class BatchItemStatus {
    IDLE,
    ANALYZING,
    READY,
    ERROR,
    ENQUEUED
}

data class BatchUrlItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val originalUrl: String,
    val status: BatchItemStatus = BatchItemStatus.IDLE,
    val metadata: VideoMetadata? = null,
    val selectedOption: MediaQualityOption? = null,
    val errorMessage: String? = null,
    val isSelected: Boolean = true
)

