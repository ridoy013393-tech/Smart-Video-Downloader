package com.example.data.downloader

import android.content.Context
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.UserSettings
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.data.remote.CentralApiConfig
import com.example.data.remote.OnDeviceVideoEngine
import com.example.data.remote.VideoAnalysisResult
import com.example.data.remote.VideoInfoRepository
import com.example.service.DownloadForegroundService
import com.example.util.FileUtils
import com.example.util.HapticFeedbackHelper
import com.example.util.MediaMuxerHelper
import com.example.util.MediaStoreHelper
import com.example.util.MediaValidator
import com.example.util.NetworkConnectionType
import com.example.util.NetworkHelper
import com.example.util.NetworkStateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

/**
 * Ultra-Fast High-Performance Download Manager Repository
 *
 * Implements:
 * 1. Multi-Threaded Chunking (Dynamic Part Segmenting) with HTTP Range Requests
 * 2. Adaptive Chunk Sizing based on payload size
 * 3. Connection Pooling & HTTP/2 Multiplexing
 * 4. Dual-Stream Concurrent Downloading & Native Muxing for Separate Audio/Video Streams
 * 5. Comprehensive Post-Download Audio/Video Track Integrity Validation
 * 6. Non-Blocking High-Throughput I/O with 128KB - 256KB configurable buffers
 * 7. Live Speedometer, ETA, and Resumable Partial Stream Reconnects
 */
class DownloadManagerRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val userSettings: UserSettings,
    val notificationHelper: NotificationHelper = NotificationHelper(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Dedicated high-throughput OkHttpClient with expanded Dispatcher & unlimited call duration
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 160
                maxRequestsPerHost = 48
            }
        )
        .connectionPool(ConnectionPool(96, 5, TimeUnit.MINUTES))
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val smartDownloader: SmartMultiThreadDownloader by lazy {
        SmartMultiThreadDownloader(context, okHttpClient, userSettings)
    }

    private val hlsDownloader: HlsStreamDownloader by lazy {
        HlsStreamDownloader(context, okHttpClient)
    }

    // Active in-flight jobs (downloadId -> Job)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    // Track downloads automatically paused due to network switches/loss
    private val autoPausedByNetwork = ConcurrentHashMap.newKeySet<Long>()
    @Volatile
    private var networkLossDebounceJob: Job? = null

    // Live progress state flow for UI speed and percentage
    private val _liveProgress = MutableStateFlow<Map<Long, DownloadProgressInfo>>(emptyMap())
    val liveProgress = _liveProgress.asStateFlow()

    // Network connection state
    private val _networkState = MutableStateFlow(NetworkHelper.getCurrentNetworkState(context))
    val networkState = _networkState.asStateFlow()

    private val queueMutex = Mutex()
    private val videoRepo = VideoInfoRepository()

    /**
     * Automatically fetches a fresh streaming URL if a temporary CDN or signed link expired
     */
    suspend fun refreshStreamUrlsIfNeeded(entity: DownloadEntity): DownloadEntity = withContext(Dispatchers.IO) {
        if (entity.originalVideoUrl.isBlank()) return@withContext entity
        try {
            val result = videoRepo.analyzeVideoUrl(entity.originalVideoUrl)
            if (result is VideoAnalysisResult.Success) {
                val matched = result.metadata.availableFormats.find {
                    it.downloadUrl != entity.downloadUrl && it.mediaType == entity.mediaType && it.quality.equals(entity.quality, ignoreCase = true)
                } ?: result.metadata.availableFormats.find {
                    it.downloadUrl != entity.downloadUrl && it.mediaType == entity.mediaType && (it.hasAudio || it.audioUrl.isNullOrBlank())
                } ?: result.metadata.availableFormats.find {
                    it.downloadUrl != entity.downloadUrl && it.mediaType == entity.mediaType
                } ?: result.metadata.availableFormats.find {
                    it.downloadUrl != entity.downloadUrl
                } ?: result.metadata.availableFormats.firstOrNull()

                if (matched != null && matched.downloadUrl.isNotBlank()) {
                    val updated = entity.copy(
                        downloadUrl = matched.downloadUrl,
                        audioDownloadUrl = matched.audioUrl,
                        hasAudioTrack = matched.hasAudio
                    )
                    downloadDao.updateDownload(updated)
                    return@withContext updated
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext entity
    }

    init {
        // Recover interrupted downloads from previous app sessions
        scope.launch {
            try {
                downloadDao.resetInterruptedDownloads(
                    sourceStatus = DownloadStatus.DOWNLOADING,
                    targetStatus = DownloadStatus.PAUSED
                )
                scheduleQueueCheck()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // ConnectivityManager Listener for dynamic network switches (Wi-Fi / Cellular / Disconnect)
        scope.launch {
            NetworkHelper.observeDetailedNetworkState(context).collect { state ->
                _networkState.value = state
                handleNetworkChange(state)
            }
        }

        // React when user changes Wi-Fi only setting
        scope.launch {
            userSettings.wifiOnly.collect {
                val currentState = _networkState.value
                handleNetworkChange(currentState)
            }
        }
    }

    /**
     * Handles network state changes: automatically pauses downloads on network loss or
     * when switching to cellular with 'Wi-Fi only' active, and auto-resumes when conditions are restored.
     */
    private suspend fun handleNetworkChange(state: NetworkStateInfo) {
        val wifiOnly = userSettings.wifiOnly.value
        val autoRetry = userSettings.autoRetryOnNetwork.value
        val hasInternet = state.hasInternet && state.type != NetworkConnectionType.NONE
        val isNetworkAllowed = hasInternet && (!wifiOnly || state.type == NetworkConnectionType.WIFI)

        if (!isNetworkAllowed) {
            // Debounce brief Wi-Fi/tower handoffs so active multi-GB downloads don't pause unnecessarily
            networkLossDebounceJob?.cancel()
            networkLossDebounceJob = scope.launch {
                delay(2500L)
                val rechecked = NetworkHelper.getCurrentNetworkState(context)
                val stillDisallowed = !rechecked.hasInternet ||
                    rechecked.type == NetworkConnectionType.NONE ||
                    (userSettings.wifiOnly.value && rechecked.type != NetworkConnectionType.WIFI)
                if (!stillDisallowed) return@launch

                val activeIds = activeJobs.keys.toList()
                if (activeIds.isNotEmpty()) {
                    val reason = if (!rechecked.hasInternet || rechecked.type == NetworkConnectionType.NONE) {
                        "ইন্টারনেট বিচ্ছিন্ন হয়েছে (অটো পজ)"
                    } else {
                        "Wi-Fi সংযোগ প্রয়োজন (Wi-Fi Only সক্রিয়)"
                    }
                    for (id in activeIds) {
                        autoPausedByNetwork.add(id)
                        pauseDownloadInternal(id, reason)
                    }
                    if (userSettings.notificationsEnabled.value) {
                        notificationHelper.showNetworkLostNotification()
                    }
                }
            }
        } else {
            networkLossDebounceJob?.cancel()
            networkLossDebounceJob = null
            // Network restored or Wi-Fi connected! Auto-resume previously paused / interrupted downloads
            var resumedAny = false

            // 1. Resume memory-tracked items
            if (autoPausedByNetwork.isNotEmpty()) {
                val toResume = autoPausedByNetwork.toList()
                autoPausedByNetwork.clear()
                for (id in toResume) {
                    val entity = downloadDao.getDownloadByIdOnce(id)
                    if (entity != null && (entity.status == DownloadStatus.PAUSED || entity.status == DownloadStatus.PENDING || entity.status == DownloadStatus.FAILED)) {
                        downloadDao.updateStatus(id, DownloadStatus.PENDING, null)
                        val current = _liveProgress.value.toMutableMap()
                        current[id]?.let { info ->
                            current[id] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                            _liveProgress.value = current
                        }
                        resumedAny = true
                    }
                }
            }

            // 2. If autoRetry is enabled, scan database for any downloads paused or failed due to network
            if (autoRetry) {
                val queueDownloads = downloadDao.getQueueDownloadsOnce()
                for (item in queueDownloads) {
                    val msg = item.errorMessage ?: ""
                    val isNetworkInterrupted = msg.contains("ইন্টারনেট", ignoreCase = true) ||
                            msg.contains("নেটওয়ার্ক", ignoreCase = true) ||
                            msg.contains("নেটওয়ার্ক", ignoreCase = true) ||
                            msg.contains("Network", ignoreCase = true) ||
                            msg.contains("Socket", ignoreCase = true) ||
                            msg.contains("timeout", ignoreCase = true) ||
                            msg.contains("Wi-Fi", ignoreCase = true) ||
                            msg.contains("অটো পজ", ignoreCase = true) ||
                            msg.contains("offline", ignoreCase = true)

                    if (item.status == DownloadStatus.PAUSED && isNetworkInterrupted) {
                        downloadDao.updateStatus(item.id, DownloadStatus.PENDING, null)
                        val current = _liveProgress.value.toMutableMap()
                        current[item.id]?.let { info ->
                            current[item.id] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                            _liveProgress.value = current
                        }
                        resumedAny = true
                    } else if (item.status == DownloadStatus.FAILED && isNetworkInterrupted) {
                        // Refresh stream links if expired and transition to PENDING
                        refreshStreamUrlsIfNeeded(item)
                        downloadDao.updateStatus(item.id, DownloadStatus.PENDING, null)
                        val current = _liveProgress.value.toMutableMap()
                        current[item.id]?.let { info ->
                            current[item.id] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                            _liveProgress.value = current
                        }
                        resumedAny = true
                    }
                }
            }

            // 3. Check if Wi-Fi connected to auto-resume items with resumeOnWifi = true
            if (state.type == NetworkConnectionType.WIFI && state.hasInternet) {
                val wifiWaitingList = downloadDao.getWifiPendingDownloads()
                for (item in wifiWaitingList) {
                    downloadDao.updateSchedule(item.id, item.scheduledTime, false)
                    downloadDao.updateStatus(item.id, DownloadStatus.PENDING, null)
                    val current = _liveProgress.value.toMutableMap()
                    current[item.id]?.let { info ->
                        current[item.id] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                        _liveProgress.value = current
                    }
                    resumedAny = true
                }
            }

            if (resumedAny) {
                if (userSettings.notificationsEnabled.value) {
                    notificationHelper.showNetworkRestoredNotification()
                }
                scheduleQueueCheck()
            }
        }
    }

    /**
     * Enqueue a new download from selected video format with duplicate task prevention
     */
    suspend fun enqueueDownload(
        video: VideoMetadata,
        selectedOption: MediaQualityOption
    ): Long {
        // 1. Prevent duplicate download tasks if already present in queue or active
        val existing = downloadDao.findExistingDownload(
            url = video.originalUrl,
            quality = selectedOption.quality,
            mediaType = selectedOption.mediaType
        )
        if (existing != null) {
            val existingFile = if (!existing.filePath.isNullOrBlank()) File(existing.filePath) else null
            if (existing.status == DownloadStatus.COMPLETED && existingFile != null && existingFile.exists() && existingFile.length() > 0) {
                updateLiveProgress(
                    DownloadProgressInfo(
                        id = existing.id,
                        downloadedBytes = existingFile.length(),
                        totalBytes = existing.totalBytes.coerceAtLeast(existingFile.length()),
                        progressPercentage = 100,
                        status = DownloadStatus.COMPLETED
                    )
                )
                return existing.id
            }

            // Cancel any old or hung job and clear stale chunk bitmap for clean restart
            activeJobs[existing.id]?.cancel()
            existingFile?.let { smartDownloader.clearChunkState(it) }

            val updated = existing.copy(
                downloadUrl = selectedOption.downloadUrl,
                audioDownloadUrl = selectedOption.audioUrl,
                hasAudioTrack = selectedOption.hasAudio,
                status = DownloadStatus.PENDING,
                downloadedBytes = 0L,
                errorMessage = null
            )
            downloadDao.updateDownload(updated)
            updateLiveProgress(
                DownloadProgressInfo(
                    id = existing.id,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    progressPercentage = 0,
                    status = DownloadStatus.PENDING,
                    errorMessage = null
                )
            )
            startDownloadJobInternal(existing.id)
            return existing.id
        }

        val ext = selectedOption.format.ifBlank {
            if (selectedOption.mediaType == MediaType.AUDIO) "mp3" else "mp4"
        }
        val filename = FileUtils.sanitizeFilename(video.title, ext)
        val downloadDir = FileUtils.getDownloadDirectory(context)
        val targetFile = FileUtils.getUniqueFile(downloadDir, filename)

        val entity = DownloadEntity(
            originalVideoUrl = video.originalUrl,
            downloadUrl = selectedOption.downloadUrl,
            audioDownloadUrl = selectedOption.audioUrl,
            title = video.title,
            thumbnailUrl = video.thumbnailUrl,
            duration = video.duration,
            quality = selectedOption.quality,
            format = ext,
            mediaType = selectedOption.mediaType,
            status = DownloadStatus.PENDING,
            filePath = targetFile.absolutePath,
            hasAudioTrack = selectedOption.hasAudio,
            createdAt = System.currentTimeMillis()
        )

        val id = downloadDao.insertDownload(entity)
        updateLiveProgress(
            DownloadProgressInfo(
                id = id,
                downloadedBytes = 0L,
                totalBytes = 0L,
                progressPercentage = 0,
                status = DownloadStatus.PENDING,
                errorMessage = null
            )
        )
        if (userSettings.hapticFeedbackEnabled.value) {
            HapticFeedbackHelper.performQueueAddedHaptic(context)
        }
        startDownloadJobInternal(id)
        return id
    }

    /**
     * Triggers the queue scheduler to start pending downloads up to maxConcurrentDownloads limit
     */
    fun scheduleQueueCheck() {
        scope.launch {
            queueMutex.withLock {
                val maxConcurrent = userSettings.maxConcurrentDownloads.value.coerceIn(1, 6)
                val currentlyActive = activeJobs.size
                val queueItems = downloadDao.getQueueDownloadsOnce()
                val pendingItems = queueItems.filter { it.status == DownloadStatus.PENDING }

                if (currentlyActive < maxConcurrent) {
                    val slotsAvailable = maxConcurrent - currentlyActive
                    for (i in 0 until min(slotsAvailable, pendingItems.size)) {
                        val item = pendingItems[i]
                        startDownloadJobInternal(item.id)
                    }
                }

                // Update queue notification summary
                if (userSettings.notificationsEnabled.value) {
                    val remainingQueue = queueItems.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING }
                    if (remainingQueue.size > 1) {
                        notificationHelper.showQueueSummaryNotification(remainingQueue.size, activeJobs.size)
                    } else {
                        notificationHelper.dismissQueueSummaryNotification()
                    }
                }
            }
        }
    }

    suspend fun getQueueDownloadsOnceSafe(): List<DownloadEntity> {
        return try {
            downloadDao.getQueueDownloadsOnce()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Starts or resumes a download job for the given download ID
     */
    fun startDownloadJob(downloadId: Long) {
        startDownloadJobInternal(downloadId)
    }

    private fun startDownloadJobInternal(downloadId: Long) {
        activeJobs[downloadId]?.cancel()

        // Trigger Foreground Download Service so persistent progress bar stays visible even in background
        if (userSettings.notificationsEnabled.value) {
            DownloadForegroundService.start(context)
        }

        val job = scope.launch {
            val entity = downloadDao.getDownloadByIdOnce(downloadId) ?: return@launch

            if (userSettings.notificationsEnabled.value) {
                notificationHelper.showStartedNotification(downloadId, entity.title)
            }

            // Check Wi-Fi requirement
            if (userSettings.wifiOnly.value && !NetworkHelper.isWifiConnected(context)) {
                autoPausedByNetwork.add(downloadId)
                val msg = "Wi-Fi Only সক্রিয়। Wi-Fi সংযোগের জন্য অপেক্ষা করা হচ্ছে..."
                downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, msg)
                val current = _liveProgress.value.toMutableMap()
                current[downloadId]?.let { info ->
                    current[downloadId] = info.copy(
                        status = DownloadStatus.PAUSED,
                        speedBytesPerSec = 0L,
                        errorMessage = msg
                    )
                    _liveProgress.value = current
                }
                scheduleQueueCheck()
                return@launch
            }

            // Check Internet connectivity
            if (!NetworkHelper.isNetworkAvailable(context)) {
                autoPausedByNetwork.add(downloadId)
                val msg = "ইন্টারনেট সংযোগ নেই। পুনরায় সংযোগের জন্য অপেক্ষা করা হচ্ছে..."
                downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, msg)
                val current = _liveProgress.value.toMutableMap()
                current[downloadId]?.let { info ->
                    current[downloadId] = info.copy(
                        status = DownloadStatus.PAUSED,
                        speedBytesPerSec = 0L,
                        errorMessage = msg
                    )
                    _liveProgress.value = current
                }
                scheduleQueueCheck()
                return@launch
            }

            try {
                executeOptimizedDownload(downloadId, entity)
            } finally {
                activeJobs.remove(downloadId)
                scheduleQueueCheck()
            }
        }

        activeJobs[downloadId] = job
    }

    /**
     * Main execution pipeline with auto-recovery and fallback support
     */
    private suspend fun executeOptimizedDownload(downloadId: Long, initialEntity: DownloadEntity) = withContext(Dispatchers.IO) {
        var currentEntity = initialEntity
        val targetFile = File(currentEntity.filePath ?: "")
        val parentDir = targetFile.parentFile ?: FileUtils.getDownloadDirectory(context)
        if (!parentDir.exists()) {
            parentDir.mkdirs()
        }

        // Route HLS (.m3u8) video streams through the dedicated HLS segment downloader & remuxer
        val isHlsStream = com.example.data.remote.UniversalVideoExtractor.isHlsUrl(currentEntity.downloadUrl) ||
            currentEntity.format.equals("m3u8", ignoreCase = true)
        if (isHlsStream) {
            downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)
            try {
                var lastNotifTime = System.currentTimeMillis()
                var lastDbTime = System.currentTimeMillis()
                val hlsOutput = hlsDownloader.downloadHlsStream(
                    playlistUrl = currentEntity.downloadUrl,
                    targetFile = targetFile,
                    originalPlatformUrl = currentEntity.originalVideoUrl
                ) { progress ->
                    val statusMsg = if (progress.isRemuxing) "ভিডিও ফাইল প্রস্তুত করা হচ্ছে..." else null
                    updateLiveProgress(
                        DownloadProgressInfo(
                            id = downloadId,
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytesEstimate,
                            progressPercentage = progress.percent,
                            speedBytesPerSec = progress.speedBytesPerSec,
                            remainingSeconds = progress.remainingSeconds,
                            status = DownloadStatus.DOWNLOADING,
                            errorMessage = statusMsg,
                            isMuxing = progress.isRemuxing
                        )
                    )
                    val now = System.currentTimeMillis()
                    if (now - lastDbTime >= 3000L) {
                        lastDbTime = now
                        scope.launch {
                            downloadDao.updateProgress(downloadId, progress.downloadedBytes, progress.totalBytesEstimate)
                        }
                    }
                    if (now - lastNotifTime >= 1000L && userSettings.notificationsEnabled.value) {
                        lastNotifTime = now
                        notificationHelper.showProgressNotification(
                            downloadId = downloadId,
                            title = currentEntity.title,
                            progressPercent = progress.percent,
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytesEstimate,
                            speedBytesPerSec = progress.speedBytesPerSec,
                            remainingSeconds = progress.remainingSeconds,
                            status = DownloadStatus.DOWNLOADING
                        )
                    }
                }
                val resolvedExt = hlsOutput.extension.ifBlank { "mp4" }
                finalizeDownloadCompletion(
                    downloadId = downloadId,
                    entity = currentEntity.copy(format = resolvedExt, filePath = hlsOutput.absolutePath),
                    targetFile = hlsOutput,
                    finalBytes = hlsOutput.length()
                )
            } catch (e: CancellationException) {
                val st = downloadDao.getDownloadByIdOnce(downloadId)?.status
                if (st == DownloadStatus.DOWNLOADING) {
                    downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED)
                }
                if (userSettings.notificationsEnabled.value) {
                    notificationHelper.cancelNotification(downloadId)
                }
            } catch (e: Exception) {
                updateDownloadFailed(
                    downloadId,
                    currentEntity.title,
                    e.message ?: "HLS ভিডিও ডাউনলোড ব্যর্থ হয়েছে।"
                )
            }
            return@withContext
        }

        // Check if this requires dual-stream download and merging (Separate Video & Audio Streams)
        if (!currentEntity.audioDownloadUrl.isNullOrBlank() && currentEntity.mediaType == MediaType.VIDEO) {
            var dualAttempt = 0
            val maxDualAttempts = 4
            while (dualAttempt < maxDualAttempts && coroutineContext.isActive) {
                dualAttempt++
                try {
                    performDualStreamDownloadAndMux(downloadId, currentEntity, targetFile)
                    return@withContext
                } catch (e: CancellationException) {
                    return@withContext
                } catch (e: SmartMultiThreadDownloader.InsufficientStorageException) {
                    updateDownloadFailed(downloadId, currentEntity.title, e.message ?: "ফোনের স্টোরেজে পর্যাপ্ত জায়গা নেই।")
                    return@withContext
                } catch (e: SmartMultiThreadDownloader.UrlExpiredException) {
                    if (dualAttempt < maxDualAttempts) {
                        currentEntity = refreshStreamUrlsIfNeeded(currentEntity)
                        delay(1000L * dualAttempt)
                    } else {
                        break
                    }
                } catch (e: Exception) {
                    if (dualAttempt < maxDualAttempts && NetworkHelper.isNetworkAvailable(context)) {
                        currentEntity = refreshStreamUrlsIfNeeded(currentEntity)
                        delay(1500L * dualAttempt)
                    } else {
                        break
                    }
                }
            }
            // Before dropping to video-only, try 100% on-device yt-dlp + aria2c (16x) + FFmpeg 4K merge
            if (tryOnDeviceYtDlpDownload(downloadId, currentEntity, targetFile)) {
                return@withContext
            }
            // Fallback to single stream only if on-device engine also could not finish
            currentEntity = currentEntity.copy(audioDownloadUrl = null)
        }

        var downloadedBytes = currentEntity.downloadedBytes.coerceAtLeast(0L)
        if (downloadedBytes == 0L && targetFile.exists() && targetFile.length() > 0 && currentEntity.status != DownloadStatus.COMPLETED) {
            smartDownloader.clearChunkState(targetFile)
            targetFile.delete()
        }

        downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)
        updateLiveProgress(
            DownloadProgressInfo(
                id = downloadId,
                downloadedBytes = downloadedBytes,
                totalBytes = currentEntity.totalBytes,
                progressPercentage = if (currentEntity.totalBytes > 0) ((downloadedBytes * 100) / currentEntity.totalBytes).toInt() else 0,
                status = DownloadStatus.DOWNLOADING
            )
        )

        val maxRetries = 8
        var attempt = 0
        var success = false
        var forceSingleStream = false

        while (attempt < maxRetries && !success && coroutineContext.isActive) {
            attempt++
            try {
                // Probe server for Range capabilities and actual Content-Length
                val probeResult = smartDownloader.probeServer(currentEntity.downloadUrl, currentEntity.originalVideoUrl)
                val effectiveUrl = probeResult.effectiveUrl

                val useParallel = !forceSingleStream &&
                    userSettings.downloadAcceleration.value &&
                    probeResult.supportsRange &&
                    probeResult.totalLength > 256 * 1024L // >= 256KB accelerates with up to 16 sockets

                if (useParallel) {
                    try {
                        performParallelRangeDownload(
                            downloadId = downloadId,
                            entity = currentEntity.copy(downloadUrl = effectiveUrl),
                            targetFile = targetFile,
                            totalBytes = probeResult.totalLength,
                            startOffset = downloadedBytes,
                            preferCleanHeaders = probeResult.preferCleanHeaders
                        )
                        success = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: SmartMultiThreadDownloader.InsufficientStorageException) {
                        throw e
                    } catch (e: SmartMultiThreadDownloader.UrlExpiredException) {
                        // Refresh signed YouTube URL and retry directly in parallel mode using .chunks bitmap!
                        currentEntity = refreshStreamUrlsIfNeeded(currentEntity)
                        throw e
                    } catch (e: SmartMultiThreadDownloader.RangeNotSupportedException) {
                        // Only drop to single stream when server genuinely ignores Range headers
                        forceSingleStream = true
                        val verifiedBytes = smartDownloader.getVerifiedCompletedBytes(targetFile, probeResult.totalLength)
                        downloadedBytes = verifiedBytes
                        performSingleStreamDownload(
                            downloadId = downloadId,
                            entity = currentEntity.copy(downloadUrl = effectiveUrl),
                            targetFile = targetFile,
                            initialOffset = verifiedBytes,
                            probeResult = probeResult
                        )
                        success = true
                    }
                } else {
                    performSingleStreamDownload(
                        downloadId = downloadId,
                        entity = currentEntity.copy(downloadUrl = effectiveUrl),
                        targetFile = targetFile,
                        initialOffset = downloadedBytes,
                        probeResult = probeResult
                    )
                    success = true
                }

            } catch (e: SmartMultiThreadDownloader.InsufficientStorageException) {
                updateDownloadFailed(downloadId, currentEntity.title, e.message ?: "ফোনের স্টোরেজে পর্যাপ্ত জায়গা নেই।")
                return@withContext

            } catch (e: CancellationException) {
                // Job paused or cancelled by user
                val currentStatus = downloadDao.getDownloadByIdOnce(downloadId)?.status
                if (currentStatus == DownloadStatus.DOWNLOADING) {
                    downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED)
                }
                if (userSettings.notificationsEnabled.value) {
                    notificationHelper.cancelNotification(downloadId)
                }
                return@withContext

            } catch (e: Exception) {
                val isTrueOffline = !NetworkHelper.isNetworkAvailable(context) || isOfflineNetworkException(e)
                val isUrlExpired = e is SmartMultiThreadDownloader.UrlExpiredException

                // Pause only when the device is ACTUALLY offline (never on transient server EOF/reset/timeout)
                if (isTrueOffline && !NetworkHelper.isNetworkAvailable(context) && userSettings.autoRetryOnNetwork.value && !isUrlExpired) {
                    autoPausedByNetwork.add(downloadId)
                    val pauseMsg = "ইন্টারনেট বিচ্ছিন্ন হয়েছে। সংযোগ ফিরে এলে স্বয়ংক্রিয়ভাবে পুনরায় শুরু হবে..."
                    val savedBytes = getAccurateProgressBytes(targetFile, currentEntity.totalBytes, downloadedBytes)
                    downloadDao.updateProgress(downloadId, savedBytes, currentEntity.totalBytes)
                    downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, pauseMsg)
                    updateLiveProgress(
                        DownloadProgressInfo(
                            id = downloadId,
                            downloadedBytes = savedBytes,
                            totalBytes = currentEntity.totalBytes,
                            progressPercentage = if (currentEntity.totalBytes > 0) ((savedBytes * 100) / currentEntity.totalBytes).toInt() else 0,
                            speedBytesPerSec = 0L,
                            remainingSeconds = 0L,
                            status = DownloadStatus.PAUSED,
                            errorMessage = pauseMsg
                        )
                    )
                    if (userSettings.notificationsEnabled.value) {
                        notificationHelper.showNetworkLostNotification()
                    }
                    return@withContext
                } else if (attempt < maxRetries && coroutineContext.isActive) {
                    // Transient server error, chunk EOF, timeout, or expired link -> retry seamlessly from .chunks bitmap
                    val savedBytes = getAccurateProgressBytes(targetFile, currentEntity.totalBytes, downloadedBytes)
                    val retryMsg = if (isUrlExpired) {
                        "লিংক রিফ্রেশ করে বাকি অংশ ডাউনলোড হচ্ছে (চেষ্টা $attempt/$maxRetries)..."
                    } else {
                        "সংযোগ পুনরুদ্ধার করা হচ্ছে, বাকি অংশ থেকে চলছে (চেষ্টা $attempt/$maxRetries)..."
                    }
                    updateLiveProgress(
                        DownloadProgressInfo(
                            id = downloadId,
                            downloadedBytes = savedBytes,
                            totalBytes = currentEntity.totalBytes,
                            progressPercentage = if (currentEntity.totalBytes > 0) ((savedBytes * 100) / currentEntity.totalBytes).toInt() else 0,
                            speedBytesPerSec = 0L,
                            remainingSeconds = 0L,
                            status = DownloadStatus.DOWNLOADING,
                            errorMessage = retryMsg
                        )
                    )
                    if (isUrlExpired || attempt >= 2) {
                        currentEntity = refreshStreamUrlsIfNeeded(currentEntity)
                    }
                    downloadedBytes = savedBytes
                    delay((1200L * attempt).coerceAtMost(6000L))
                } else {
                    // Final safety net: run 100% on-device yt-dlp + aria2c + FFmpeg directly using phone IP
                    if (tryOnDeviceYtDlpDownload(downloadId, currentEntity, targetFile)) {
                        return@withContext
                    }
                    val errorMsg = when {
                        !NetworkHelper.isNetworkAvailable(context) -> "ইন্টারনেট সংযোগ বিচ্ছিন্ন হয়েছে।"
                        e is SocketTimeoutException -> "ডাউনলোড সংযোগ টাইমআউট হয়েছে। আবার চেষ্টা করলে বাকি অংশ থেকে শুরু হবে।"
                        e is SmartMultiThreadDownloader.UrlExpiredException || e.message?.contains("403") == true ->
                            "সার্ভার স্ট্রিম লিংক মেয়াদোত্তীর্ণ বা ব্লক করেছে (HTTP 403)। আবার চেষ্টা করুন।"
                        else -> "ডাউনলোড ব্যর্থ হয়েছে: ${e.localizedMessage ?: "অজানা সমস্যা"}"
                    }
                    updateDownloadFailed(downloadId, currentEntity.title, errorMsg)
                    return@withContext
                }
            }
        }
    }

    /**
     * Runs 100% on-device yt-dlp + aria2c (16 parallel connections) + FFmpeg lossless merge
     * directly using the phone's own IP address (supports 144p up to 1080p, 2K, 4K, 8K).
     */
    private suspend fun tryOnDeviceYtDlpDownload(
        downloadId: Long,
        entity: DownloadEntity,
        targetFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        val originalUrl = entity.originalVideoUrl.trim()
        if (!originalUrl.startsWith("http://", true) && !originalUrl.startsWith("https://", true)) {
            return@withContext false
        }
        return@withContext try {
            downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)
            var lastDbTime = System.currentTimeMillis()
            var lastNotifTime = System.currentTimeMillis()

            val result = OnDeviceVideoEngine.downloadWithYtDlp(
                context = context,
                url = originalUrl,
                targetFile = targetFile,
                qualityLabel = entity.quality.orEmpty(),
                isAudioOnly = entity.mediaType == MediaType.AUDIO,
                processId = "dl_$downloadId",
                useAria2c = true
            ) { progress ->
                val statusMsg = if (progress.isMerging) "FFmpeg দিয়ে 4K ভিডিও ও অডিও মার্জ হচ্ছে..." else null
                updateLiveProgress(
                    DownloadProgressInfo(
                        id = downloadId,
                        downloadedBytes = progress.downloadedBytes,
                        totalBytes = progress.totalBytes,
                        progressPercentage = progress.percent,
                        speedBytesPerSec = progress.speedBytesPerSec,
                        remainingSeconds = progress.etaSeconds,
                        status = DownloadStatus.DOWNLOADING,
                        errorMessage = statusMsg,
                        isMuxing = progress.isMerging
                    )
                )
                val now = System.currentTimeMillis()
                if (now - lastDbTime >= 3500L && progress.totalBytes > 0L) {
                    lastDbTime = now
                    scope.launch {
                        downloadDao.updateProgress(downloadId, progress.downloadedBytes, progress.totalBytes)
                    }
                }
                if (now - lastNotifTime >= 1000L && userSettings.notificationsEnabled.value) {
                    lastNotifTime = now
                    notificationHelper.showProgressNotification(
                        downloadId = downloadId,
                        title = entity.title,
                        progressPercent = progress.percent,
                        downloadedBytes = progress.downloadedBytes,
                        totalBytes = progress.totalBytes,
                        speedBytesPerSec = progress.speedBytesPerSec,
                        remainingSeconds = progress.etaSeconds,
                        status = DownloadStatus.DOWNLOADING
                    )
                }
            }

            val outFile = result.outputFile
            if (result.success && outFile != null && outFile.exists() && outFile.length() > 0L) {
                val resolvedExt = outFile.extension.ifBlank { entity.format }
                finalizeDownloadCompletion(
                    downloadId = downloadId,
                    entity = entity.copy(format = resolvedExt, filePath = outFile.absolutePath),
                    targetFile = outFile,
                    finalBytes = outFile.length()
                )
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            val st = downloadDao.getDownloadByIdOnce(downloadId)?.status
            if (st == DownloadStatus.DOWNLOADING) {
                downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED)
            }
            if (userSettings.notificationsEnabled.value) {
                notificationHelper.cancelNotification(downloadId)
            }
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Dual-Stream Download & Native Muxing Engine
     * Downloads video stream and companion audio stream in parallel,
     * merges them into the final container using native Android MediaMuxer,
     * and performs track validation.
     */
    private suspend fun performDualStreamDownloadAndMux(
        downloadId: Long,
        entity: DownloadEntity,
        targetFile: File
    ) = withContext(Dispatchers.IO) {
        val parentDir = targetFile.parentFile ?: FileUtils.getDownloadDirectory(context)
        // Deterministic filenames allow retries/resumes to reuse .chunks bitmaps with zero lost progress!
        val tempVideo = File(parentDir, "v_tmp_${downloadId}.mp4")
        val tempAudio = File(parentDir, "a_tmp_${downloadId}.m4a")
        var streamsCompleted = false

        try {
            downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)

            val audioUrl = entity.audioDownloadUrl ?: throw IllegalStateException("Companion audio stream is missing")

            val videoProbe = smartDownloader.probeServer(entity.downloadUrl, entity.originalVideoUrl)
            val audioProbe = smartDownloader.probeServer(audioUrl, entity.originalVideoUrl)
            val estimatedTotalBytes = videoProbe.totalLength + audioProbe.totalLength

            // Persist total size so retry UI reports accurate progress
            if (estimatedTotalBytes > 0L && entity.totalBytes != estimatedTotalBytes) {
                downloadDao.updateProgress(downloadId, smartDownloader.getAnyCompletedBytes(tempVideo, videoProbe.totalLength), estimatedTotalBytes)
            }

            val videoBytesDownloaded = AtomicLong(0L)
            val audioBytesDownloaded = AtomicLong(0L)
            val speedCalc = RollingSpeedCalculator()

            var lastUiUpdate = System.currentTimeMillis()
            var lastNotifUpdate = System.currentTimeMillis()

            val updateProgressCallback: () -> Unit = {
                val currentTotal = videoBytesDownloaded.get() + audioBytesDownloaded.get()
                val now = System.currentTimeMillis()

                if (now - lastUiUpdate >= 250) {
                    lastUiUpdate = now
                    val currentSpeed = speedCalc.getCurrentSpeedBytesPerSec()
                    val percent = if (estimatedTotalBytes > 0) {
                        ((currentTotal * 100) / estimatedTotalBytes).toInt().coerceIn(0, 95)
                    } else 0

                    val eta = if (currentSpeed > 0 && estimatedTotalBytes > currentTotal) {
                        (estimatedTotalBytes - currentTotal) / currentSpeed
                    } else 0L

                    updateLiveProgress(
                        DownloadProgressInfo(
                            id = downloadId,
                            downloadedBytes = currentTotal,
                            totalBytes = estimatedTotalBytes,
                            progressPercentage = percent,
                            speedBytesPerSec = currentSpeed,
                            remainingSeconds = eta,
                            status = DownloadStatus.DOWNLOADING,
                            isMuxing = false
                        )
                    )
                }

                if (now - lastNotifUpdate >= 1000) {
                    lastNotifUpdate = now
                    if (userSettings.notificationsEnabled.value) {
                        val currentSpeed = speedCalc.getCurrentSpeedBytesPerSec()
                        val percent = if (estimatedTotalBytes > 0) {
                            ((currentTotal * 100) / estimatedTotalBytes).toInt().coerceIn(0, 95)
                        } else 0
                        notificationHelper.showProgressNotification(
                            downloadId = downloadId,
                            title = entity.title,
                            progressPercent = percent,
                            downloadedBytes = currentTotal,
                            totalBytes = estimatedTotalBytes,
                            speedBytesPerSec = currentSpeed,
                            remainingSeconds = if (currentSpeed > 0 && estimatedTotalBytes > currentTotal) (estimatedTotalBytes - currentTotal) / currentSpeed else 0L,
                            status = DownloadStatus.DOWNLOADING
                        )
                    }
                }
            }

            // Concurrently download Video Stream and Audio Stream using resilient chunk/stream engine
            coroutineScope {
                val videoDeferred = async {
                    downloadStreamAccelerated(
                        url = videoProbe.effectiveUrl,
                        targetFile = tempVideo,
                        probe = videoProbe,
                        originalPlatformUrl = entity.originalVideoUrl
                    ) { currentAbsolute, delta ->
                        videoBytesDownloaded.set(currentAbsolute)
                        if (delta > 0) speedCalc.addBytes(delta.toLong())
                        updateProgressCallback()
                    }
                }

                val audioDeferred = async {
                    downloadStreamAccelerated(
                        url = audioProbe.effectiveUrl,
                        targetFile = tempAudio,
                        probe = audioProbe,
                        originalPlatformUrl = entity.originalVideoUrl
                    ) { currentAbsolute, delta ->
                        audioBytesDownloaded.set(currentAbsolute)
                        if (delta > 0) speedCalc.addBytes(delta.toLong())
                        updateProgressCallback()
                    }
                }

                videoDeferred.await()
                audioDeferred.await()
            }

            streamsCompleted = true

            // Muxing Phase: Merging Video + Audio
            updateLiveProgress(
                DownloadProgressInfo(
                    id = downloadId,
                    downloadedBytes = estimatedTotalBytes,
                    totalBytes = estimatedTotalBytes,
                    progressPercentage = 98,
                    speedBytesPerSec = 0L,
                    remainingSeconds = 0L,
                    status = DownloadStatus.DOWNLOADING,
                    isMuxing = true
                )
            )

            // Prefer bundled FFmpeg for lossless 1080p / 2K / 4K / VP9 / AV1 / Opus merging,
            // with native Android MediaMuxer as instant backup.
            val ffmpegOutput = OnDeviceVideoEngine.muxWithFfmpeg(context, tempVideo, tempAudio, targetFile)
            val resolvedOutput = if (ffmpegOutput != null && ffmpegOutput.exists() && ffmpegOutput.length() > 0L) {
                ffmpegOutput
            } else {
                val muxSuccess = MediaMuxerHelper.muxVideoAndAudio(tempVideo, tempAudio, targetFile)
                if (!muxSuccess && tempVideo.exists() && tempVideo.length() > 0) {
                    if (targetFile.exists()) targetFile.delete()
                    tempVideo.copyTo(targetFile, overwrite = true)
                }
                targetFile
            }

            val finalExt = resolvedOutput.extension.ifBlank { entity.format }
            val finalLength = if (resolvedOutput.exists() && resolvedOutput.length() > 0) resolvedOutput.length() else estimatedTotalBytes
            finalizeDownloadCompletion(
                downloadId = downloadId,
                entity = entity.copy(format = finalExt, filePath = resolvedOutput.absolutePath),
                targetFile = resolvedOutput,
                finalBytes = finalLength
            )

        } catch (e: CancellationException) {
            val currentStatus = downloadDao.getDownloadByIdOnce(downloadId)?.status
            if (currentStatus == DownloadStatus.DOWNLOADING) {
                downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED)
            }
            if (userSettings.notificationsEnabled.value) {
                notificationHelper.cancelNotification(downloadId)
            }
            throw e
        } finally {
            // Only remove reusable temp files & bitmaps after full completion; preserve them on pause/retry!
            if (streamsCompleted) {
                smartDownloader.clearChunkState(tempVideo)
                smartDownloader.clearChunkState(tempAudio)
                if (tempVideo.exists()) tempVideo.delete()
                if (tempAudio.exists()) tempAudio.delete()
            }
        }
    }

    private suspend fun downloadStreamAccelerated(
        url: String,
        targetFile: File,
        probe: SmartMultiThreadDownloader.ProbeResult,
        originalPlatformUrl: String? = null,
        onBytesUpdate: (currentAbsolute: Long, delta: Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val totalBytes = probe.totalLength
        val supportsRange = probe.supportsRange
        var lastReported = 0L

        if (supportsRange && totalBytes > 256 * 1024L && userSettings.downloadAcceleration.value) {
            try {
                smartDownloader.downloadParallel(
                    url = url,
                    targetFile = targetFile,
                    totalBytes = totalBytes,
                    startOffset = 0L,
                    originalPlatformUrl = originalPlatformUrl,
                    preferCleanHeaders = probe.preferCleanHeaders
                ) { metrics ->
                    val delta = (metrics.downloadedBytes - lastReported).coerceAtLeast(0L)
                    lastReported = max(lastReported, metrics.downloadedBytes)
                    onBytesUpdate(metrics.downloadedBytes, delta.toInt())
                }
                return@withContext
            } catch (e: CancellationException) {
                throw e
            } catch (e: SmartMultiThreadDownloader.InsufficientStorageException) {
                throw e
            } catch (e: SmartMultiThreadDownloader.UrlExpiredException) {
                throw e
            } catch (e: SmartMultiThreadDownloader.RangeNotSupportedException) {
                // Only fall back to continuous stream when server genuinely ignores Range headers
                val verifiedOffset = smartDownloader.getVerifiedCompletedBytes(targetFile, totalBytes)
                lastReported = verifiedOffset
                smartDownloader.downloadContinuousStream(
                    url = url,
                    targetFile = targetFile,
                    initialOffset = verifiedOffset,
                    totalBytes = totalBytes,
                    supportsRange = false,
                    originalPlatformUrl = originalPlatformUrl,
                    preferCleanHeaders = probe.preferCleanHeaders
                ) { metrics ->
                    val delta = (metrics.downloadedBytes - lastReported).coerceAtLeast(0L)
                    lastReported = max(lastReported, metrics.downloadedBytes)
                    onBytesUpdate(metrics.downloadedBytes, delta.toInt())
                }
                return@withContext
            }
        }

        // Direct HTTP/1.1 continuous stream with Range resume & completeness check
        val resumeOffset = if (supportsRange && targetFile.exists()) targetFile.length() else 0L
        lastReported = resumeOffset
        smartDownloader.downloadContinuousStream(
            url = url,
            targetFile = targetFile,
            initialOffset = resumeOffset,
            totalBytes = totalBytes,
            supportsRange = supportsRange,
            originalPlatformUrl = originalPlatformUrl,
            preferCleanHeaders = probe.preferCleanHeaders
        ) { metrics ->
            val delta = (metrics.downloadedBytes - lastReported).coerceAtLeast(0L)
            lastReported = max(lastReported, metrics.downloadedBytes)
            onBytesUpdate(metrics.downloadedBytes, delta.toInt())
        }
    }

    private suspend fun downloadStreamDirectly(
        url: String,
        targetFile: File,
        originalPlatformUrl: String? = null,
        onBytesRead: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val platformHeaders = CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
            .header("Accept", "*/*")
        platformHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }

        var response = okHttpClient.newCall(requestBuilder.build()).execute()

        // If HTTP 403 or 400, retry with clean headers without Referer
        if (response.code == 403 || response.code == 400) {
            response.close()
            val cleanBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
            CentralApiConfig.getCleanHeaders().forEach { (k, v) -> cleanBuilder.header(k, v) }
            response = okHttpClient.newCall(cleanBuilder.build()).execute()

            // If still 403, retry with mobile User-Agent
            if (response.code == 403 || response.code == 400) {
                response.close()
                val retryBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "*/*")
                response = okHttpClient.newCall(retryBuilder.build()).execute()
            }
        }

        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw IllegalStateException("Server returned HTTP $code for stream")
        }

        val body = response.body ?: throw IllegalStateException("Empty stream body")
        val writeBatchSize = (userSettings.bufferSizeKb.value * 1024).coerceIn(256 * 1024, 512 * 1024)
        val inputStream = body.byteStream()
        val randomAccessFile = RandomAccessFile(targetFile, "rw")
        randomAccessFile.setLength(0)

        val stagingBuffer = ByteArray(writeBatchSize)
        var stagedBytes = 0

        try {
            while (true) {
                if (!coroutineContext.isActive) {
                    throw CancellationException("Stream download cancelled")
                }
                val readNow = inputStream.read(
                    stagingBuffer,
                    stagedBytes,
                    min(65536, stagingBuffer.size - stagedBytes)
                )
                if (readNow == -1) {
                    if (stagedBytes > 0) {
                        randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                        stagedBytes = 0
                    }
                    break
                }
                if (readNow > 0) {
                    stagedBytes += readNow
                    onBytesRead(readNow)
                    if (stagedBytes >= writeBatchSize) {
                        randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                        stagedBytes = 0
                    }
                }
            }
        } finally {
            try { randomAccessFile.close() } catch (_: Exception) {}
            try { inputStream.close() } catch (_: Exception) {}
            response.close()
        }
    }

    /**
     * Multi-Threaded Range Download with Dynamic Thread Scaling and Segment Auto-Recovery
     */
    private suspend fun performParallelRangeDownload(
        downloadId: Long,
        entity: DownloadEntity,
        targetFile: File,
        totalBytes: Long,
        startOffset: Long = 0L,
        preferCleanHeaders: Boolean = false
    ) = withContext(Dispatchers.IO) {
        var lastDbUpdateTime = System.currentTimeMillis()
        var lastNotifTime = System.currentTimeMillis()

        smartDownloader.downloadParallel(
            url = entity.downloadUrl,
            targetFile = targetFile,
            totalBytes = totalBytes,
            startOffset = startOffset,
            originalPlatformUrl = entity.originalVideoUrl,
            preferCleanHeaders = preferCleanHeaders
        ) { metrics ->
            updateLiveProgress(
                DownloadProgressInfo(
                    id = downloadId,
                    downloadedBytes = metrics.downloadedBytes,
                    totalBytes = metrics.totalBytes,
                    progressPercentage = metrics.percent,
                    speedBytesPerSec = metrics.speedBytesPerSec,
                    remainingSeconds = metrics.remainingSeconds,
                    status = DownloadStatus.DOWNLOADING
                )
            )

            val now = System.currentTimeMillis()

            if (now - lastDbUpdateTime >= 4000) {
                lastDbUpdateTime = now
                scope.launch {
                    downloadDao.updateProgress(downloadId, metrics.downloadedBytes, metrics.totalBytes)
                }
            }

            if (now - lastNotifTime >= 1000) {
                lastNotifTime = now
                if (userSettings.notificationsEnabled.value) {
                    notificationHelper.showProgressNotification(
                        downloadId = downloadId,
                        title = entity.title,
                        progressPercent = metrics.percent,
                        downloadedBytes = metrics.downloadedBytes,
                        totalBytes = metrics.totalBytes,
                        speedBytesPerSec = metrics.speedBytesPerSec,
                        remainingSeconds = metrics.remainingSeconds,
                        status = DownloadStatus.DOWNLOADING
                    )
                }
            }
        }

        finalizeDownloadCompletion(downloadId, entity, targetFile, totalBytes)
    }

    /**
     * Single-Stream Continuous Download for non-Range servers or low-overhead files.
     * Uses persistent keep-alive connection with staged flash I/O to sustain maximum bandwidth.
     */
    private suspend fun performSingleStreamDownload(
        downloadId: Long,
        entity: DownloadEntity,
        targetFile: File,
        initialOffset: Long,
        probeResult: SmartMultiThreadDownloader.ProbeResult
    ) = withContext(Dispatchers.IO) {
        var lastDbUpdateTime = System.currentTimeMillis()
        var lastNotifTime = System.currentTimeMillis()

        smartDownloader.downloadContinuousStream(
            url = entity.downloadUrl,
            targetFile = targetFile,
            initialOffset = initialOffset,
            totalBytes = probeResult.totalLength,
            supportsRange = probeResult.supportsRange,
            originalPlatformUrl = entity.originalVideoUrl,
            preferCleanHeaders = probeResult.preferCleanHeaders
        ) { metrics ->
            updateLiveProgress(
                DownloadProgressInfo(
                    id = downloadId,
                    downloadedBytes = metrics.downloadedBytes,
                    totalBytes = metrics.totalBytes,
                    progressPercentage = metrics.percent,
                    speedBytesPerSec = metrics.speedBytesPerSec,
                    remainingSeconds = metrics.remainingSeconds,
                    status = DownloadStatus.DOWNLOADING
                )
            )

            val now = System.currentTimeMillis()

            if (now - lastDbUpdateTime >= 4000) {
                lastDbUpdateTime = now
                scope.launch {
                    downloadDao.updateProgress(downloadId, metrics.downloadedBytes, metrics.totalBytes)
                }
            }

            if (now - lastNotifTime >= 1000) {
                lastNotifTime = now
                if (userSettings.notificationsEnabled.value) {
                    notificationHelper.showProgressNotification(
                        downloadId = downloadId,
                        title = entity.title,
                        progressPercent = metrics.percent,
                        downloadedBytes = metrics.downloadedBytes,
                        totalBytes = metrics.totalBytes,
                        speedBytesPerSec = metrics.speedBytesPerSec,
                        remainingSeconds = metrics.remainingSeconds,
                        status = DownloadStatus.DOWNLOADING
                    )
                }
            }
        }

        val finalBytes = if (targetFile.exists() && targetFile.length() > 0) targetFile.length() else probeResult.totalLength
        finalizeDownloadCompletion(downloadId, entity, targetFile, finalBytes)
    }

    /**
     * Finalizes download by registering with Android MediaStore (Movies/Music) and scanning for Gallery visibility
     */
    private suspend fun finalizeDownloadCompletion(
        downloadId: Long,
        entity: DownloadEntity,
        targetFile: File,
        finalBytes: Long
    ) {
        var workingFile = targetFile
        var effectiveFormat = entity.format

        // Enforce Audio Download constraint: Ensure pure audio file with NO video stream
        if (entity.mediaType == MediaType.AUDIO) {
            val initialValidation = MediaValidator.validateMediaFile(workingFile, MediaType.AUDIO)
            if (initialValidation.hasVideoTrack) {
                val pureAudioFile = File(workingFile.parentFile ?: context.cacheDir, "audio_${downloadId}_${System.currentTimeMillis()}.m4a")
                val extracted = MediaMuxerHelper.extractAudioOnly(workingFile, pureAudioFile)
                if (extracted && pureAudioFile.exists() && pureAudioFile.length() > 0) {
                    try { workingFile.delete() } catch (_: Exception) {}
                    workingFile = pureAudioFile
                    effectiveFormat = "m4a"
                }
            }
        }

        val actualBytes = if (workingFile.exists() && workingFile.length() > 0) workingFile.length() else finalBytes

        if (actualBytes <= 0) {
            updateDownloadFailed(downloadId, entity.title, "ডাউনলোড ফাইল পাওয়া যায়নি বা শূন্য বাইট।")
            return
        }

        // Validate media file track integrity (rejects HTML error pages / corrupt tiny files)
        val validation = MediaValidator.validateMediaFile(
            file = workingFile,
            expectedType = entity.mediaType,
            requireAudio = false
        )
        if (!validation.isValid) {
            try { workingFile.delete() } catch (_: Exception) {}
            updateDownloadFailed(
                downloadId,
                entity.title,
                validation.errorMessage ?: "ডাউনলোড করা ফাইলটি সঠিক ভিডিও/অডিও নয়। পুনরায় চেষ্টা করুন।"
            )
            return
        }

        // Save and Register file into Android MediaStore (Movies/SmartDownloader or Music/SmartDownloader)
        smartDownloader.clearChunkState(workingFile)
        val registration = MediaStoreHelper.saveAndRegisterMedia(
            context = context,
            tempFile = workingFile,
            title = entity.title,
            mediaType = entity.mediaType,
            extension = effectiveFormat
        )

        val scanPath = if (registration.success && registration.publicFilePath.isNotBlank()) {
            // If workingFile was in temp cache and exported to public storage, cleanup working copy if distinct
            if (registration.publicFilePath != workingFile.absolutePath && workingFile.exists()) {
                try { workingFile.delete() } catch (ignored: Exception) {}
            }
            registration.publicFilePath
        } else {
            workingFile.absolutePath
        }

        val finalPath = if (registration.success && !File(scanPath).canRead() && registration.mediaStoreUri != null) {
            registration.mediaStoreUri.toString()
        } else {
            scanPath
        }

        val completedEntity = entity.copy(
            id = downloadId,
            status = DownloadStatus.COMPLETED,
            downloadedBytes = actualBytes,
            totalBytes = actualBytes,
            speedBytesPerSec = 0L,
            remainingSeconds = 0L,
            filePath = finalPath,
            format = effectiveFormat,
            hasAudioTrack = validation.hasAudioTrack,
            errorMessage = null,
            completedAt = System.currentTimeMillis()
        )
        downloadDao.updateDownload(completedEntity)

        // Explicitly trigger MediaScanner on public path
        val mime = registration.mimeType
        MediaStoreHelper.triggerMediaScan(context, scanPath, mime)

        updateLiveProgress(
            DownloadProgressInfo(
                id = downloadId,
                downloadedBytes = actualBytes,
                totalBytes = actualBytes,
                progressPercentage = 100,
                status = DownloadStatus.COMPLETED
            )
        )

        if (userSettings.hapticFeedbackEnabled.value) {
            HapticFeedbackHelper.performDownloadCompleteHaptic(context)
        }

        if (userSettings.notificationsEnabled.value) {
            notificationHelper.showCompletedNotification(downloadId, entity.title, finalPath, mime)
        }
    }

    private suspend fun updateDownloadFailed(downloadId: Long, title: String, errorMsg: String) {
        val entity = downloadDao.getDownloadByIdOnce(downloadId)
        val downloaded = entity?.downloadedBytes ?: 0L
        val total = entity?.totalBytes ?: 0L
        downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, errorMsg)
        updateLiveProgress(
            DownloadProgressInfo(
                id = downloadId,
                downloadedBytes = downloaded,
                totalBytes = total,
                status = DownloadStatus.FAILED,
                errorMessage = errorMsg
            )
        )
        if (userSettings.notificationsEnabled.value) {
            val isApiError = errorMsg.contains("API", ignoreCase = true) ||
                    errorMsg.contains("Server", ignoreCase = true) ||
                    errorMsg.contains("HTTP 5", ignoreCase = true)
            notificationHelper.showFailedNotification(downloadId, title, errorMsg, isApiError = isApiError)
        }
    }

    private fun updateLiveProgress(info: DownloadProgressInfo) {
        val current = _liveProgress.value.toMutableMap()
        current[info.id] = info
        _liveProgress.value = current
    }

    private suspend fun pauseDownloadInternal(downloadId: Long, reason: String? = null) {
        cancelOnDeviceProcesses(downloadId)
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)

        val entity = downloadDao.getDownloadByIdOnce(downloadId)
        val currentDownloaded = entity?.downloadedBytes ?: 0L
        val totalBytes = entity?.totalBytes ?: 0L
        downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, reason)
        val current = _liveProgress.value.toMutableMap()
        current[downloadId]?.let { info ->
            current[downloadId] = info.copy(
                status = DownloadStatus.PAUSED,
                speedBytesPerSec = 0L,
                errorMessage = reason
            )
            _liveProgress.value = current
        }
        if (userSettings.notificationsEnabled.value && entity != null) {
            notificationHelper.showPausedNotification(downloadId, entity.title, currentDownloaded, totalBytes)
        }
    }

    /**
     * Pauses an active download
     */
    fun pauseDownload(downloadId: Long) {
        autoPausedByNetwork.remove(downloadId)
        scope.launch {
            pauseDownloadInternal(downloadId, null)
            scheduleQueueCheck()
        }
    }

    /**
     * Resumes a paused download
     */
    fun resumeDownload(downloadId: Long) {
        autoPausedByNetwork.remove(downloadId)
        com.example.receiver.ScheduledDownloadReceiver.cancelDownloadAlarm(context, downloadId)
        scope.launch {
            downloadDao.clearSchedule(downloadId)
            val entity = downloadDao.getDownloadByIdOnce(downloadId)
            downloadDao.updateStatus(downloadId, DownloadStatus.PENDING, null)
            val current = _liveProgress.value.toMutableMap()
            current[downloadId]?.let { info ->
                current[downloadId] = info.copy(
                    status = DownloadStatus.PENDING,
                    errorMessage = null
                )
                _liveProgress.value = current
            }
            if (userSettings.notificationsEnabled.value && entity != null) {
                notificationHelper.showResumedNotification(downloadId, entity.title)
            }
            scheduleQueueCheck()
        }
    }

    /**
     * Schedules a download to automatically resume at a specific time or when on Wi-Fi
     */
    fun scheduleDownload(downloadId: Long, scheduledTimeMillis: Long?, resumeOnWifi: Boolean) {
        autoPausedByNetwork.remove(downloadId)
        scope.launch {
            // First pause the download if active
            pauseDownloadInternal(downloadId, if (resumeOnWifi) "Wi-Fi সংযোগে শুরু হবে" else "নির্ধারিত সময়ে শুরু হবে")
            downloadDao.updateSchedule(downloadId, scheduledTimeMillis, resumeOnWifi)

            if (scheduledTimeMillis != null && scheduledTimeMillis > System.currentTimeMillis()) {
                com.example.receiver.ScheduledDownloadReceiver.scheduleDownloadAlarm(context, downloadId, scheduledTimeMillis)
            } else {
                com.example.receiver.ScheduledDownloadReceiver.cancelDownloadAlarm(context, downloadId)
            }

            // If resumeOnWifi is requested and we are already on Wi-Fi with internet, resume immediately
            if (resumeOnWifi && NetworkHelper.isWifiConnected(context) && NetworkHelper.isNetworkAvailable(context)) {
                resumeDownload(downloadId)
            }
        }
    }

    /**
     * Cancels any schedule for a download
     */
    fun cancelSchedule(downloadId: Long) {
        com.example.receiver.ScheduledDownloadReceiver.cancelDownloadAlarm(context, downloadId)
        scope.launch {
            downloadDao.clearSchedule(downloadId)
        }
    }

    /**
     * Called when a scheduled download alarm triggers
     */
    fun handleScheduledDownloadTrigger(downloadId: Long) {
        scope.launch {
            val entity = downloadDao.getDownloadByIdOnce(downloadId)
            if (entity != null && (entity.status == DownloadStatus.PAUSED || entity.status == DownloadStatus.PENDING)) {
                downloadDao.clearSchedule(downloadId)
                downloadDao.updateStatus(downloadId, DownloadStatus.PENDING, null)
                val current = _liveProgress.value.toMutableMap()
                current[downloadId]?.let { info ->
                    current[downloadId] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                    _liveProgress.value = current
                }
                scheduleQueueCheck()
            }
        }
    }

    /**
     * Checks all pending/paused downloads that have due scheduled timestamps
     */
    fun checkAndTriggerScheduledDownloads() {
        scope.launch {
            val dueItems = downloadDao.getDueScheduledDownloads()
            for (item in dueItems) {
                downloadDao.clearSchedule(item.id)
                downloadDao.updateStatus(item.id, DownloadStatus.PENDING, null)
                val current = _liveProgress.value.toMutableMap()
                current[item.id]?.let { info ->
                    current[item.id] = info.copy(status = DownloadStatus.PENDING, errorMessage = null)
                    _liveProgress.value = current
                }
            }
            if (dueItems.isNotEmpty()) {
                scheduleQueueCheck()
            }
        }
    }

    /**
     * Cancels and deletes a download
     */
    fun cancelDownload(downloadId: Long, deleteFile: Boolean = true) {
        cancelOnDeviceProcesses(downloadId)
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)

        scope.launch {
            val entity = downloadDao.getDownloadByIdOnce(downloadId)
            if (entity != null) {
                cleanupTempArtifacts(downloadId, entity.filePath, deleteTargetFile = deleteFile)
                downloadDao.deleteDownload(entity)
            }

            val current = _liveProgress.value.toMutableMap()
            current.remove(downloadId)
            _liveProgress.value = current

            if (userSettings.notificationsEnabled.value && entity != null) {
                notificationHelper.showCancelledNotification(downloadId, entity.title)
            } else {
                notificationHelper.cancelNotification(downloadId)
            }

            scheduleQueueCheck()
        }
    }

    /**
     * Retries a failed download, automatically refreshing streaming URLs if expired
     */
    fun retryDownload(downloadId: Long) {
        scope.launch {
            val entity = downloadDao.getDownloadByIdOnce(downloadId)
            if (entity != null && (entity.downloadedBytes == 0L || entity.status == DownloadStatus.FAILED)) {
                val updated = refreshStreamUrlsIfNeeded(entity)
                downloadDao.updateDownload(updated.copy(status = DownloadStatus.PENDING, errorMessage = null))
            } else {
                downloadDao.updateStatus(downloadId, DownloadStatus.PENDING, null)
            }
            scheduleQueueCheck()
        }
    }

    /**
     * Pause all active downloads
     */
    fun pauseAll() {
        val activeIds = activeJobs.keys.toList()
        for (id in activeIds) {
            pauseDownload(id)
        }
    }

    /**
     * Resume all paused downloads
     */
    fun resumeAll() {
        scope.launch {
            val queueItems = downloadDao.getQueueDownloadsOnce()
            val paused = queueItems.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }
            for (item in paused) {
                downloadDao.updateStatus(item.id, DownloadStatus.PENDING)
            }
            scheduleQueueCheck()
        }
    }

    /**
     * Cancel all queued downloads and clean up temporary files
     */
    fun cancelAll() {
        scope.launch {
            val queueItems = downloadDao.getQueueDownloadsOnce()
            for (item in queueItems) {
                cancelOnDeviceProcesses(item.id)
                activeJobs[item.id]?.cancel()
                activeJobs.remove(item.id)
                cleanupTempArtifacts(item.id, item.filePath, deleteTargetFile = true)
                downloadDao.deleteDownload(item)
                notificationHelper.cancelNotification(item.id)
            }
            _liveProgress.value = emptyMap()
            notificationHelper.dismissQueueSummaryNotification()
            scheduleQueueCheck()
        }
    }

    /**
     * Retry all failed downloads in the queue or history
     */
    fun retryAllFailed() {
        scope.launch {
            val queueItems = downloadDao.getQueueDownloadsOnce()
            val failedInQueue = queueItems.filter { it.status == DownloadStatus.FAILED }
            for (item in failedInQueue) {
                refreshStreamUrlsIfNeeded(item)
                downloadDao.updateStatus(item.id, DownloadStatus.PENDING, null)
            }
            scheduleQueueCheck()
        }
    }

    /**
     * Returns a Flow of queue items
     */
    fun getQueueDownloads(): Flow<List<DownloadEntity>> {
        return downloadDao.getQueueDownloads()
    }

    /**
     * Returns a Flow of completed history items
     */
    fun getCompletedDownloads(): Flow<List<DownloadEntity>> {
        return downloadDao.getCompletedDownloads()
    }

    /**
     * Fetches a single download record directly from Room database.
     */
    suspend fun getDownloadByIdOnce(downloadId: Long): DownloadEntity? = withContext(Dispatchers.IO) {
        downloadDao.getDownloadByIdOnce(downloadId)
    }

    /**
     * Returns a Flow of favorited downloads
     */
    fun getFavoriteDownloads(): Flow<List<DownloadEntity>> {
        return downloadDao.getFavoriteDownloads()
    }

    /**
     * Toggles favorite status for a download record
     */
    suspend fun toggleFavorite(downloadId: Long) {
        downloadDao.toggleFavorite(downloadId)
    }

    /**
     * Sets favorite status for a download record
     */
    suspend fun setFavorite(downloadId: Long, isFavorite: Boolean) {
        downloadDao.updateFavoriteStatus(downloadId, isFavorite)
    }

    /**
     * Delete an item from history (optionally deleting file)
     */
    suspend fun deleteHistoryItem(entity: DownloadEntity, deleteFile: Boolean) {
        if (deleteFile && !entity.filePath.isNullOrBlank()) {
            val file = File(entity.filePath)
            if (file.exists()) file.delete()
        }
        downloadDao.deleteDownload(entity)
    }

    suspend fun deleteDownloadRecord(entity: DownloadEntity, deleteFile: Boolean) {
        deleteHistoryItem(entity, deleteFile)
    }

    suspend fun renameDownloadFile(entity: DownloadEntity, newTitle: String) {
        val oldFile = if (!entity.filePath.isNullOrBlank()) File(entity.filePath) else null
        var newPath = entity.filePath
        if (oldFile != null && oldFile.exists()) {
            val ext = oldFile.extension.ifBlank { entity.format }
            val newFilename = FileUtils.sanitizeFilename(newTitle, ext)
            val newFile = File(oldFile.parentFile, newFilename)
            if (oldFile.renameTo(newFile)) {
                newPath = newFile.absolutePath
            }
        }
        val updated = entity.copy(title = newTitle, filePath = newPath)
        downloadDao.updateDownload(updated)
    }

    /**
     * Clear all completed history
     */
    suspend fun clearHistory() {
        downloadDao.clearCompletedHistory()
    }

    private fun getAccurateProgressBytes(targetFile: File, knownTotalBytes: Long, fallbackBytes: Long): Long {
        val fromBitmap = smartDownloader.getAnyCompletedBytes(targetFile, knownTotalBytes)
        return when {
            fromBitmap > 0L -> fromBitmap
            fallbackBytes > 0L && (knownTotalBytes <= 0L || fallbackBytes < knownTotalBytes) -> fallbackBytes
            targetFile.exists() && (knownTotalBytes <= 0L || targetFile.length() < knownTotalBytes) -> targetFile.length()
            else -> fallbackBytes.coerceAtLeast(0L)
        }
    }

    private fun cleanupTempArtifacts(downloadId: Long, filePath: String?, deleteTargetFile: Boolean) {
        val targetFile = if (!filePath.isNullOrBlank()) File(filePath) else null
        val parentDir = targetFile?.parentFile ?: FileUtils.getDownloadDirectory(context)
        val tempVideo = File(parentDir, "v_tmp_${downloadId}.mp4")
        val tempAudio = File(parentDir, "a_tmp_${downloadId}.m4a")
        smartDownloader.clearChunkState(tempVideo)
        smartDownloader.clearChunkState(tempAudio)
        if (tempVideo.exists()) tempVideo.delete()
        if (tempAudio.exists()) tempAudio.delete()
        if (targetFile != null) {
            smartDownloader.clearChunkState(targetFile)
            if (deleteTargetFile && targetFile.exists()) targetFile.delete()
        }
    }

    private fun cancelOnDeviceProcesses(downloadId: Long) {
        OnDeviceVideoEngine.cancelProcess("dl_$downloadId")
        OnDeviceVideoEngine.cancelProcess("dl_${downloadId}_std")
        OnDeviceVideoEngine.cancelProcess("dl_${downloadId}_fallback")
    }

    private fun isOfflineNetworkException(e: Throwable): Boolean {
        return e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.net.NoRouteToHostException
    }
}

/**
 * Rolling Window Speed Calculator for accurate, flicker-free MB/s and KB/s throughput.
 * Uses a zero-allocation ring buffer to prevent GC pause spikes during high-throughput downloads.
 */
class RollingSpeedCalculator(private val windowDurationMs: Long = 1200L) {
    private val maxBuckets = 12
    private val bucketDurationMs = max(1L, windowDurationMs / maxBuckets)
    private val bucketTimes = LongArray(maxBuckets)
    private val bucketBytes = LongArray(maxBuckets)
    private var currentIndex = 0

    @Synchronized
    fun addBytes(bytes: Long) {
        val now = System.currentTimeMillis()
        val currentBucketTime = bucketTimes[currentIndex]
        if (now - currentBucketTime < bucketDurationMs && currentBucketTime != 0L) {
            bucketBytes[currentIndex] += bytes
        } else {
            currentIndex = (currentIndex + 1) % maxBuckets
            bucketTimes[currentIndex] = now
            bucketBytes[currentIndex] = bytes
        }
    }

    @Synchronized
    fun getCurrentSpeedBytesPerSec(): Long {
        val now = System.currentTimeMillis()
        var totalBytes = 0L
        var oldestTime = now
        var validCount = 0

        for (i in 0 until maxBuckets) {
            val t = bucketTimes[i]
            if (t > 0 && now - t <= windowDurationMs) {
                totalBytes += bucketBytes[i]
                if (t < oldestTime) oldestTime = t
                validCount++
            }
        }

        if (validCount == 0 || totalBytes == 0L) return 0L
        val timeSpan = max(1L, now - oldestTime)
        return (totalBytes * 1000L) / max(timeSpan, 200L)
    }
}
