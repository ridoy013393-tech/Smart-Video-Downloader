package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType

/**
 * Room Type Converters for Enums and custom types
 * Ensuring robust schema serialization and backward/forward compatibility across app sessions.
 */
class Converters {

    @TypeConverter
    fun fromDownloadStatus(status: DownloadStatus?): String {
        return status?.name ?: DownloadStatus.PENDING.name
    }

    @TypeConverter
    fun toDownloadStatus(value: String?): DownloadStatus {
        if (value.isNullOrBlank()) return DownloadStatus.PENDING
        return try {
            DownloadStatus.valueOf(value)
        } catch (e: Exception) {
            DownloadStatus.PENDING
        }
    }

    @TypeConverter
    fun fromMediaType(mediaType: MediaType?): String {
        return mediaType?.name ?: MediaType.VIDEO.name
    }

    @TypeConverter
    fun toMediaType(value: String?): MediaType {
        if (value.isNullOrBlank()) return MediaType.VIDEO
        return try {
            MediaType.valueOf(value)
        } catch (e: Exception) {
            MediaType.VIDEO
        }
    }
}
