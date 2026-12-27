package com.example.work

import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.SmartDownloaderApplication
import com.example.data.downloader.NotificationHelper
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.data.remote.CentralApiConfig
import com.example.util.FileUtils
import com.example.util.MediaStoreHelper
import com.example.util.MediaValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/**
 * Background Video Download Worker using Jetpack WorkManager.
 * Supports persistent foreground execution, pause, resume via HTTP Range requests,
 * and cancellation capabilities.
 */
class VideoDownloadWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val notificationHelper = NotificationHelper(context)
    private val okHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        val url = inputData.getString(KEY_DOWNLOAD_URL)
        val title = inputData.getString(KEY_TITLE) ?: "Downloading video"
        val destinationPath = inputData.getString(KEY_DESTINATION_PATH)
        val audioUrl = inputData.getString(KEY_AUDIO_URL)

        if (downloadId == -1L || url.isNullOrBlank() || destinationPath.isNullOrBlank()) {
            return@withContext Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Invalid download parameters"))
        }

        val database = AppDatabase.getDatabase(context)
        val downloadDao = database.downloadDao()
        var entity = downloadDao.getDownloadByIdOnce(downloadId)
            ?: return@withContext Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Download entity not found"))

        val targetFile = File(destinationPath)
        val parentDir = targetFile.parentFile ?: FileUtils.getDownloadDirectory(context)
        if (!parentDir.exists()) {
            parentDir.mkdirs()
        }

        // Set initial foreground notification for reliable execution
        try {
            val notification = notificationHelper.buildProgressNotification(
                downloadId = downloadId,
                title = title,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = entity.totalBytes,
                speedBytesPerSec = 0L,
                status = DownloadStatus.DOWNLOADING
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setForeground(ForegroundInfo(downloadId.toInt() + 1000, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC))
            } else {
                setForeground(ForegroundInfo(downloadId.toInt() + 1000, notification))
            }
        } catch (e: Exception) {
            // Notification permission or foreground exception on some OEM skins
        }

        downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)

        var currentDownloaded = if (targetFile.exists()) targetFile.length() else 0L
        var totalBytes = entity.totalBytes

        try {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
            CentralApiConfig.getPlatformHeaders(url, entity.originalVideoUrl).forEach { (k, v) ->
                requestBuilder.header(k, v)
            }

            if (currentDownloaded > 0) {
                requestBuilder.header("Range", "bytes=$currentDownloaded-")
            }

            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val code = response.code
                if (!response.isSuccessful && code != 206) {
                    if (code == 416 && currentDownloaded > 0 && targetFile.exists()) {
                        targetFile.delete()
                        return@withContext Result.retry()
                    }
                    val errorMsg = "Server error HTTP $code"
                    downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, errorMsg)
                    notificationHelper.showFailedNotification(downloadId, title, errorMsg)
                    return@withContext if (code in listOf(400, 401, 403, 404, 410)) {
                        Result.failure(workDataOf("error" to errorMsg))
                    } else {
                        Result.retry()
                    }
                }

                val body = response.body ?: throw IllegalStateException("Empty response body")
                val contentLength = body.contentLength()
                if (totalBytes <= 0L) {
                    totalBytes = if (code == 206) {
                        val contentRange = response.header("Content-Range")
                        val parsedTotal = contentRange?.substringAfterLast("/")?.trim()?.toLongOrNull()
                        parsedTotal ?: (currentDownloaded + contentLength)
                    } else {
                        contentLength
                    }
                    downloadDao.updateProgress(downloadId, currentDownloaded, totalBytes)
                }

                val readBufferSize = 128 * 1024
                val writeBatchSize = 1024 * 1024
                body.byteStream().use { inputStream ->
                    RandomAccessFile(targetFile, "rw").use { randomAccessFile ->
                        if (currentDownloaded > 0 && code == 206) {
                            randomAccessFile.seek(currentDownloaded)
                        } else {
                            randomAccessFile.setLength(0)
                            randomAccessFile.seek(0)
                            currentDownloaded = 0L
                        }

                        val buffer = ByteArray(readBufferSize)
                        val stagingBuffer = ByteArray(writeBatchSize)
                        var stagedBytes = 0
                        var bytesRead: Int
                        var lastProgressTime = System.currentTimeMillis()
                        var speedTrackerStart = System.currentTimeMillis()
                        var speedTrackerBytes = 0L
                        var currentSpeed = 0L

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            // Cancellation or pause handling
                            if (isStopped) {
                                if (stagedBytes > 0) {
                                    randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                                    stagedBytes = 0
                                }
                                throw CancellationException("WorkManager task was stopped or cancelled")
                            }

                            if (stagedBytes + bytesRead > stagingBuffer.size) {
                                if (stagedBytes > 0) {
                                    randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                                    stagedBytes = 0
                                }
                                if (bytesRead >= stagingBuffer.size) {
                                    randomAccessFile.write(buffer, 0, bytesRead)
                                } else {
                                    System.arraycopy(buffer, 0, stagingBuffer, 0, bytesRead)
                                    stagedBytes = bytesRead
                                }
                            } else {
                                System.arraycopy(buffer, 0, stagingBuffer, stagedBytes, bytesRead)
                                stagedBytes += bytesRead
                            }

                            currentDownloaded += bytesRead
                            speedTrackerBytes += bytesRead

                            val now = System.currentTimeMillis()
                            val speedDuration = now - speedTrackerStart
                            if (speedDuration >= 400) {
                                currentSpeed = (speedTrackerBytes * 1000L) / speedDuration
                                speedTrackerStart = now
                                speedTrackerBytes = 0L
                            }

                            // Update Progress every 500ms
                            if (now - lastProgressTime >= 500) {
                                lastProgressTime = now
                                val percent = if (totalBytes > 0) ((currentDownloaded * 100) / totalBytes).toInt().coerceIn(0, 100) else 0

                                // Report progress to WorkManager
                                setProgress(
                                    workDataOf(
                                        KEY_DOWNLOAD_ID to downloadId,
                                        KEY_PROGRESS_PERCENT to percent,
                                        KEY_DOWNLOADED_BYTES to currentDownloaded,
                                        KEY_TOTAL_BYTES to totalBytes,
                                        KEY_SPEED_BYTES_PER_SEC to currentSpeed,
                                        KEY_STATUS to DownloadStatus.DOWNLOADING.name
                                    )
                                )

                                // Update Notification
                                notificationHelper.showProgressNotification(
                                    downloadId = downloadId,
                                    title = title,
                                    progressPercent = percent,
                                    downloadedBytes = currentDownloaded,
                                    totalBytes = totalBytes,
                                    speedBytesPerSec = currentSpeed,
                                    status = DownloadStatus.DOWNLOADING
                                )
                            }
                        }

                        if (stagedBytes > 0) {
                            randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                            stagedBytes = 0
                        }
                    }
                }
            }

            // Validate downloaded media before marking complete (catches HTML error pages & empty/corrupt files)
            val validation = com.example.util.MediaValidator.validateMediaFile(
                file = targetFile,
                expectedType = entity.mediaType,
                requireAudio = false
            )
            if (!validation.isValid) {
                if (targetFile.exists()) targetFile.delete()
                val errMsg = validation.errorMessage ?: "ডাউনলোড করা ফাইলটি সঠিক ভিডিও/অডিও নয়।"
                downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, errMsg)
                notificationHelper.showFailedNotification(downloadId, title, errMsg)
                return@withContext Result.failure(workDataOf(KEY_ERROR_MESSAGE to errMsg))
            }

            // Finalize & save to MediaStore (after HTTP stream is closed)
            val registration = MediaStoreHelper.saveAndRegisterMedia(
                context = context,
                tempFile = targetFile,
                title = entity.title,
                mediaType = entity.mediaType,
                extension = entity.format
            )

            val publicPath = if (registration.success && registration.publicFilePath.isNotBlank()) {
                if (registration.publicFilePath != targetFile.absolutePath && targetFile.exists()) {
                    try { targetFile.delete() } catch (_: Exception) {}
                }
                val pubFile = File(registration.publicFilePath)
                if (pubFile.exists() && pubFile.canRead() && pubFile.length() > 0L) {
                    registration.publicFilePath
                } else {
                    registration.mediaStoreUri?.toString() ?: registration.publicFilePath
                }
            } else {
                targetFile.absolutePath
            }

            val completedEntity = entity.copy(
                id = downloadId,
                filePath = publicPath,
                downloadedBytes = currentDownloaded,
                totalBytes = if (totalBytes > 0) totalBytes else currentDownloaded,
                status = DownloadStatus.COMPLETED,
                hasAudioTrack = validation.hasAudioTrack,
                completedAt = System.currentTimeMillis(),
                errorMessage = null
            )
            downloadDao.updateDownload(completedEntity)

            notificationHelper.showCompletedNotification(
                downloadId = downloadId,
                title = title,
                filePath = publicPath,
                mimeType = registration.mimeType
            )

            return@withContext Result.success(
                workDataOf(
                    KEY_DOWNLOAD_ID to downloadId,
                    KEY_DESTINATION_PATH to publicPath,
                    KEY_PROGRESS_PERCENT to 100
                )
            )

        } catch (e: CancellationException) {
            // Task was paused or cancelled by user or system
            val latestEntity = downloadDao.getDownloadByIdOnce(downloadId)
            val isPaused = latestEntity?.status == DownloadStatus.PAUSED
            if (isPaused) {
                notificationHelper.showPausedNotification(downloadId, title, currentDownloaded, totalBytes)
            }
            return@withContext Result.success(workDataOf(KEY_STATUS to if (isPaused) "PAUSED" else "CANCELLED"))
        } catch (e: Exception) {
            e.printStackTrace()
            val errorMsg = e.localizedMessage ?: "Download failed"
            downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, errorMsg)
            notificationHelper.showFailedNotification(downloadId, title, errorMsg)
            return@withContext Result.failure(workDataOf(KEY_ERROR_MESSAGE to errorMsg))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, 1001L)
        val title = inputData.getString(KEY_TITLE) ?: "Downloading video"
        val notification = notificationHelper.buildProgressNotification(
            downloadId = if (downloadId != -1L) downloadId else 1001L,
            title = title,
            progressPercent = 0,
            downloadedBytes = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            status = DownloadStatus.DOWNLOADING
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                (if (downloadId != -1L) downloadId.toInt() else 1001) + 1000,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(
                (if (downloadId != -1L) downloadId.toInt() else 1001) + 1000,
                notification
            )
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "key_download_id"
        const val KEY_DOWNLOAD_URL = "key_download_url"
        const val KEY_TITLE = "key_title"
        const val KEY_DESTINATION_PATH = "key_destination_path"
        const val KEY_AUDIO_URL = "key_audio_url"
        const val KEY_PROGRESS_PERCENT = "key_progress_percent"
        const val KEY_DOWNLOADED_BYTES = "key_downloaded_bytes"
        const val KEY_TOTAL_BYTES = "key_total_bytes"
        const val KEY_SPEED_BYTES_PER_SEC = "key_speed_bytes_per_sec"
        const val KEY_STATUS = "key_status"
        const val KEY_ERROR_MESSAGE = "key_error_message"
    }
}
