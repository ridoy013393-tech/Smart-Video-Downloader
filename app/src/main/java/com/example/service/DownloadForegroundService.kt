package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.SmartDownloaderApplication
import com.example.data.downloader.NotificationHelper
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground Service that manages persistent download notifications with real-time progress bars.
 * Keeps downloading tasks alive when the app is in the background or minimized.
 */
class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null

    private fun acquireDownloadLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                wakeLock = pm?.newWakeLock(
                    android.os.PowerManager.PARTIAL_WAKE_LOCK,
                    "SmartDownloader::LargeDownloadWakeLock"
                )?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld != true) {
                wakeLock?.acquire(6 * 60 * 60 * 1000L) // Up to 6 hours safety cap
            }
        } catch (_: Exception) {}

        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "SmartDownloader::LargeDownloadWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld != true) {
                wifiLock?.acquire()
            }
        } catch (_: Exception) {}
    }

    private fun releaseDownloadLocks() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {}
        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {}
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper = NotificationHelper(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationHelper.setupNotificationChannels()

        // Immediately start in foreground to satisfy Android O+ and Android 14+ background execution policies
        val initialNotification = notificationHelper.buildInitialForegroundNotification()
        startForegroundCompat(initialNotification)
        acquireDownloadLocks()

        observeActiveDownloads()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                releaseDownloadLocks()
                try {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    notificationManager.cancel(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                // Ensure foreground notification is present
                val initialNotification = notificationHelper.buildInitialForegroundNotification()
                startForegroundCompat(initialNotification)
                acquireDownloadLocks()
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE, notification)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
        }
    }

    private fun safeNotify(id: Int, notification: Notification) {
        try {
            notificationManager.notify(id, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun observeActiveDownloads() {
        val app = applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
        val repository = app.downloadRepository

        serviceScope.launch {
            repository.liveProgress.collectLatest { progressMap ->
                if (progressMap.isNotEmpty()) {
                    val activeList = progressMap.values.filter {
                        it.status == DownloadStatus.DOWNLOADING || it.isMuxing
                    }

                    if (activeList.isEmpty()) {
                        // Check if all downloads finished or paused
                        checkIfShouldStop(repository)
                    } else if (activeList.size == 1) {
                        acquireDownloadLocks()
                        val singleItem = activeList.first()
                        val title = withContext(Dispatchers.IO) {
                            app.database.downloadDao().getDownloadByIdOnce(singleItem.id)?.title ?: "Downloading Video"
                        }
                        val notification = notificationHelper.buildProgressNotification(
                            downloadId = singleItem.id,
                            title = title,
                            progressPercent = singleItem.progressPercentage,
                            downloadedBytes = singleItem.downloadedBytes,
                            totalBytes = singleItem.totalBytes,
                            speedBytesPerSec = singleItem.speedBytesPerSec,
                            remainingSeconds = singleItem.remainingSeconds,
                            status = singleItem.status,
                            isMuxing = singleItem.isMuxing,
                            isForegroundService = true
                        )
                        safeNotify(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE, notification)
                    } else {
                        acquireDownloadLocks()
                        // Multiple downloads in progress: create an aggregate notification
                        val totalDownloaded = activeList.sumOf { it.downloadedBytes }
                        val totalSize = activeList.sumOf { if (it.totalBytes > 0) it.totalBytes else 0L }
                        val totalSpeed = activeList.sumOf { it.speedBytesPerSec }
                        val avgProgress = if (totalSize > 0) {
                            ((totalDownloaded * 100) / totalSize).toInt().coerceIn(0, 99)
                        } else {
                            activeList.map { it.progressPercentage }.average().toInt().coerceIn(0, 99)
                        }

                        val notification = notificationHelper.buildMultiDownloadNotification(
                            activeCount = activeList.size,
                            progressPercent = avgProgress,
                            downloadedBytes = totalDownloaded,
                            totalBytes = totalSize,
                            speedBytesPerSec = totalSpeed
                        )
                        safeNotify(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE, notification)
                    }
                } else {
                    checkIfShouldStop(repository)
                }
            }
        }
    }

    private suspend fun checkIfShouldStop(repository: com.example.data.downloader.DownloadManagerRepository) {
        delay(600) // Grace period before stopping
        val hasActiveDownloads = withContext(Dispatchers.IO) {
            try {
                val items = repository.getQueueDownloadsOnceSafe()
                items.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING }
            } catch (e: Exception) {
                false
            }
        }

        val hasActiveInLiveProgress = repository.liveProgress.value.values.any {
            it.status == DownloadStatus.DOWNLOADING || it.isMuxing || it.status == DownloadStatus.PENDING
        }

        if (!hasActiveDownloads && !hasActiveInLiveProgress) {
            releaseDownloadLocks()
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
                notificationManager.cancel(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseDownloadLocks()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
            notificationManager.cancel(NotificationHelper.NOTIFICATION_ID_FOREGROUND_SERVICE)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_SERVICE = "com.example.service.START_DOWNLOAD_SERVICE"
        const val ACTION_STOP_SERVICE = "com.example.service.STOP_DOWNLOAD_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START_SERVICE
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // Catch any background start restrictions gracefully
                e.printStackTrace()
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
