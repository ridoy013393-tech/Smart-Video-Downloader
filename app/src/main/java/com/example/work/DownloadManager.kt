package com.example.work

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.asFlow
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import androidx.lifecycle.Observer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * DownloadManager using Android Jetpack WorkManager to handle background video downloading tasks,
 * including pause, resume, and cancellation capabilities.
 */
class DownloadManager(
    private val context: Context,
    private val downloadDao: DownloadDao
) {
    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Map download ID to WorkManager WorkRequest UUID
    private val activeWorkMap = ConcurrentHashMap<Long, UUID>()

    // Live progress state flow for UI observation
    private val _downloadProgressMap = MutableStateFlow<Map<Long, DownloadProgressInfo>>(emptyMap())
    val downloadProgressMap: StateFlow<Map<Long, DownloadProgressInfo>> = _downloadProgressMap.asStateFlow()

    /**
     * Enqueue a new video download task using WorkManager.
     *
     * @param downloadId ID of download entity in database
     * @param url Direct video stream or file URL
     * @param title Title of the video
     * @param destinationPath Local destination target file path
     * @param audioUrl Optional companion audio URL for dual stream
     * @param requiresWifi Whether downloading requires unmetered Wi-Fi connection
     */
    fun startDownload(
        downloadId: Long,
        url: String,
        title: String,
        destinationPath: String,
        audioUrl: String? = null,
        requiresWifi: Boolean = false
    ): UUID {
        // Build network constraints
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (requiresWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()

        // Build input data
        val inputData = Data.Builder()
            .putLong(VideoDownloadWorker.KEY_DOWNLOAD_ID, downloadId)
            .putString(VideoDownloadWorker.KEY_DOWNLOAD_URL, url)
            .putString(VideoDownloadWorker.KEY_TITLE, title)
            .putString(VideoDownloadWorker.KEY_DESTINATION_PATH, destinationPath)
            .apply {
                if (!audioUrl.isNullOrBlank()) {
                    putString(VideoDownloadWorker.KEY_AUDIO_URL, audioUrl)
                }
            }
            .build()

        val uniqueWorkName = getUniqueWorkName(downloadId)

        val downloadWorkRequest: OneTimeWorkRequest = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(inputData)
            .addTag(TAG_DOWNLOAD)
            .addTag(getTagForId(downloadId))
            .build()

        val workId = downloadWorkRequest.id
        activeWorkMap[downloadId] = workId

        // Enqueue unique work to avoid duplicates
        workManager.enqueueUniqueWork(
            uniqueWorkName,
            ExistingWorkPolicy.REPLACE,
            downloadWorkRequest
        )

        // Observe worker progress and state
        observeWork(downloadId, workId)

        return workId
    }

    /**
     * Enqueue an existing download entity
     */
    fun startDownload(entity: DownloadEntity, requiresWifi: Boolean = false): UUID {
        return startDownload(
            downloadId = entity.id,
            url = entity.downloadUrl,
            title = entity.title,
            destinationPath = entity.filePath ?: "",
            audioUrl = entity.audioDownloadUrl,
            requiresWifi = requiresWifi
        )
    }

    /**
     * Pauses the ongoing download task.
     * WorkManager cancels the worker; the worker saves current downloaded bytes on disk so it can resume via HTTP Range.
     */
    fun pauseDownload(downloadId: Long) {
        scope.launch {
            // Update entity status in database
            downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, "Paused by user")

            // Cancel the active work request in WorkManager
            val uniqueWorkName = getUniqueWorkName(downloadId)
            workManager.cancelUniqueWork(uniqueWorkName)
            activeWorkMap.remove(downloadId)

            // Update in-memory progress state
            val currentMap = _downloadProgressMap.value.toMutableMap()
            currentMap[downloadId]?.let { info ->
                currentMap[downloadId] = info.copy(
                    status = DownloadStatus.PAUSED,
                    speedBytesPerSec = 0L,
                    errorMessage = null
                )
                _downloadProgressMap.value = currentMap
            }
        }
    }

    /**
     * Resumes a paused download task using WorkManager.
     * The worker will check the existing file length on disk and issue an HTTP Range request.
     */
    fun resumeDownload(downloadId: Long, requiresWifi: Boolean = false) {
        scope.launch {
            val entity = downloadDao.getDownloadByIdOnce(downloadId) ?: return@launch
            downloadDao.updateStatus(downloadId, DownloadStatus.PENDING, null)

            val currentMap = _downloadProgressMap.value.toMutableMap()
            currentMap[downloadId] = DownloadProgressInfo(
                id = downloadId,
                downloadedBytes = entity.downloadedBytes,
                totalBytes = entity.totalBytes,
                progressPercentage = if (entity.totalBytes > 0) ((entity.downloadedBytes * 100) / entity.totalBytes).toInt() else 0,
                status = DownloadStatus.PENDING
            )
            _downloadProgressMap.value = currentMap

            startDownload(
                downloadId = entity.id,
                url = entity.downloadUrl,
                title = entity.title,
                destinationPath = entity.filePath ?: "",
                audioUrl = entity.audioDownloadUrl,
                requiresWifi = requiresWifi
            )
        }
    }

    /**
     * Cancels an ongoing or queued download task, stops the worker, and optionally deletes partial files.
     */
    fun cancelDownload(downloadId: Long, deleteFile: Boolean = true) {
        scope.launch {
            // Cancel the worker
            val uniqueWorkName = getUniqueWorkName(downloadId)
            workManager.cancelUniqueWork(uniqueWorkName)
            activeWorkMap.remove(downloadId)

            val entity = downloadDao.getDownloadByIdOnce(downloadId)
            if (entity != null) {
                if (deleteFile && !entity.filePath.isNullOrBlank()) {
                    val file = File(entity.filePath)
                    if (file.exists()) {
                        file.delete()
                    }
                }
                downloadDao.deleteDownload(entity)
            }

            // Remove from progress map atomically
            _downloadProgressMap.update { it - downloadId }
        }
    }

    /**
     * Cancels all active download tasks
     */
    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG_DOWNLOAD)
        activeWorkMap.clear()
        _downloadProgressMap.value = emptyMap()
    }

    /**
     * Observes WorkManager state and progress for a download task
     */
    private fun observeWork(downloadId: Long, workId: UUID) {
        scope.launch(Dispatchers.Main) {
            val liveData = workManager.getWorkInfoByIdLiveData(workId)
            val observer = object : Observer<WorkInfo?> {
                override fun onChanged(value: WorkInfo?) {
                    val workInfo = value ?: return

                    val progressData = workInfo.progress
                    val percent = progressData.getInt(VideoDownloadWorker.KEY_PROGRESS_PERCENT, 0)
                    val downloaded = progressData.getLong(VideoDownloadWorker.KEY_DOWNLOADED_BYTES, 0L)
                    val total = progressData.getLong(VideoDownloadWorker.KEY_TOTAL_BYTES, 0L)
                    val speed = progressData.getLong(VideoDownloadWorker.KEY_SPEED_BYTES_PER_SEC, 0L)

                    val status = when (workInfo.state) {
                        WorkInfo.State.ENQUEUED -> DownloadStatus.PENDING
                        WorkInfo.State.RUNNING -> DownloadStatus.DOWNLOADING
                        WorkInfo.State.SUCCEEDED -> DownloadStatus.COMPLETED
                        WorkInfo.State.FAILED -> DownloadStatus.FAILED
                        WorkInfo.State.CANCELLED -> DownloadStatus.PAUSED
                        WorkInfo.State.BLOCKED -> DownloadStatus.PENDING
                    }

                    _downloadProgressMap.update { current ->
                        current + (downloadId to DownloadProgressInfo(
                            id = downloadId,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            progressPercentage = percent,
                            speedBytesPerSec = speed,
                            status = status
                        ))
                    }

                    if (workInfo.state.isFinished) {
                        activeWorkMap.remove(downloadId)
                        liveData.removeObserver(this)
                    }
                }
            }
            liveData.observeForever(observer)
        }
    }

    /**
     * Get WorkInfo Flow for a specific download
     */
    fun getWorkInfoFlow(downloadId: Long): Flow<List<WorkInfo>> {
        return workManager.getWorkInfosForUniqueWorkFlow(getUniqueWorkName(downloadId))
    }

    companion object {
        const val TAG_DOWNLOAD = "video_download_task"
        fun getUniqueWorkName(downloadId: Long) = "download_worker_$downloadId"
        fun getTagForId(downloadId: Long) = "tag_download_$downloadId"
    }
}
