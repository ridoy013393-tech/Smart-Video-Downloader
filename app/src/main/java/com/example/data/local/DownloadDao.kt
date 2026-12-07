package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN (:activeStatuses) ORDER BY createdAt DESC")
    fun getQueueDownloads(
        activeStatuses: List<DownloadStatus> = listOf(
            DownloadStatus.PENDING,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PAUSED,
            DownloadStatus.FAILED
        )
    ): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN (:activeStatuses) ORDER BY createdAt DESC")
    suspend fun getQueueDownloadsOnce(
        activeStatuses: List<DownloadStatus> = listOf(
            DownloadStatus.PENDING,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PAUSED,
            DownloadStatus.FAILED
        )
    ): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE status = :status ORDER BY completedAt DESC, createdAt DESC")
    fun getCompletedDownloads(status: DownloadStatus = DownloadStatus.COMPLETED): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isFavorite = 1 ORDER BY completedAt DESC, createdAt DESC")
    fun getFavoriteDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isFavorite = 1 AND status = :status ORDER BY completedAt DESC, createdAt DESC")
    fun getFavoriteCompletedDownloads(status: DownloadStatus = DownloadStatus.COMPLETED): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE title LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun searchDownloads(query: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun getDownloadById(id: Long): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getDownloadByIdOnce(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE originalVideoUrl = :url AND quality = :quality AND mediaType = :mediaType ORDER BY createdAt DESC LIMIT 1")
    suspend fun findExistingDownload(url: String, quality: String, mediaType: MediaType): DownloadEntity?

    @Query("SELECT COUNT(*) FROM downloads WHERE status IN (:activeStatuses)")
    suspend fun getActiveDownloadCount(
        activeStatuses: List<DownloadStatus> = listOf(
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PENDING
        )
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity): Long

    @Update
    suspend fun updateDownload(download: DownloadEntity)

    @Delete
    suspend fun deleteDownload(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: Long)

    @Query("DELETE FROM downloads WHERE status = :status")
    suspend fun clearCompletedHistory(status: DownloadStatus = DownloadStatus.COMPLETED)

    @Query("UPDATE downloads SET status = :targetStatus WHERE status = :sourceStatus")
    suspend fun resetInterruptedDownloads(
        sourceStatus: DownloadStatus = DownloadStatus.DOWNLOADING,
        targetStatus: DownloadStatus = DownloadStatus.PAUSED
    )

    @Query("UPDATE downloads SET title = :newTitle, filePath = :newPath, fileUri = :newUri WHERE id = :id")
    suspend fun updateFileInfo(id: Long, newTitle: String, newPath: String?, newUri: String?)

    @Query("UPDATE downloads SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean)

    @Query("UPDATE downloads SET isFavorite = CASE WHEN isFavorite = 1 THEN 0 ELSE 1 END WHERE id = :id")
    suspend fun toggleFavorite(id: Long)

    @Query("UPDATE downloads SET scheduledTime = :scheduledTime, resumeOnWifi = :resumeOnWifi WHERE id = :id")
    suspend fun updateSchedule(id: Long, scheduledTime: Long?, resumeOnWifi: Boolean)

    @Query("UPDATE downloads SET scheduledTime = NULL, resumeOnWifi = 0 WHERE id = :id")
    suspend fun clearSchedule(id: Long)

    @Query("SELECT * FROM downloads WHERE (status = :pausedStatus OR status = :pendingStatus) AND scheduledTime IS NOT NULL AND scheduledTime <= :currentTime")
    suspend fun getDueScheduledDownloads(
        currentTime: Long = System.currentTimeMillis(),
        pausedStatus: DownloadStatus = DownloadStatus.PAUSED,
        pendingStatus: DownloadStatus = DownloadStatus.PENDING
    ): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE (status = :pausedStatus OR status = :pendingStatus) AND resumeOnWifi = 1")
    suspend fun getWifiPendingDownloads(
        pausedStatus: DownloadStatus = DownloadStatus.PAUSED,
        pendingStatus: DownloadStatus = DownloadStatus.PENDING
    ): List<DownloadEntity>

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: DownloadStatus, errorMessage: String? = null)

    @Query("UPDATE downloads SET status = :status, completedAt = :completedAt WHERE id = :id")
    suspend fun markCompleted(
        id: Long,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long)

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, remainingSeconds = :eta WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long, speed: Long, eta: Long)
}
