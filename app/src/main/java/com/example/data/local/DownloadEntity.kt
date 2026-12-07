package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val originalVideoUrl: String,
    val downloadUrl: String,
    val audioDownloadUrl: String? = null,
    val title: String,
    val thumbnailUrl: String? = null,
    val duration: String? = null,
    val quality: String? = null,
    val format: String = "mp4",
    val mediaType: MediaType = MediaType.VIDEO,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val remainingSeconds: Long = 0L,
    val filePath: String? = null,
    val fileUri: String? = null,
    val errorMessage: String? = null,
    val hasAudioTrack: Boolean = true,
    val isFavorite: Boolean = false,
    val scheduledTime: Long? = null,
    val resumeOnWifi: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
