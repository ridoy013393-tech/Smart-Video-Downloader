package com.example.media

import android.net.Uri
import com.example.data.model.MediaType

/**
 * Clean data model representing a playable media track (Audio or Video).
 */
data class MediaTrack(
    val id: String,
    val title: String,
    val artist: String = "Offline Media",
    val album: String = "Downloads",
    val mediaUri: Uri,
    val filePath: String? = null,
    val artworkUri: Uri? = null,
    val durationMs: Long = 0L,
    val mediaType: MediaType = MediaType.AUDIO,
    val folderName: String = "Downloads",
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis()
)
