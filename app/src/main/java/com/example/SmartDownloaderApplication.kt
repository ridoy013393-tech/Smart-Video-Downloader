package com.example

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.downloader.DownloadManagerRepository
import com.example.data.downloader.NotificationHelper
import com.example.data.local.AppDatabase
import com.example.data.local.UserSettings
import com.example.data.model.DownloadStatus
import com.example.util.NetworkHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class SmartDownloaderApplication : Application(), ImageLoaderFactory {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    val userSettings: UserSettings by lazy { UserSettings(this) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(this) }
    val downloadRepository: DownloadManagerRepository by lazy {
        DownloadManagerRepository(this, database.downloadDao(), userSettings)
    }
    val telegramBotManager: com.example.telegram.TelegramBotManager by lazy {
        com.example.telegram.TelegramBotManager(this, userSettings, downloadRepository)
    }
    val workDownloadManager: com.example.work.DownloadManager by lazy {
        com.example.work.DownloadManager(this, database.downloadDao())
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        notificationHelper.setupNotificationChannels()
        notificationHelper.cleanStaleNotifications()

        // Start Telegram Bot Service if configured and enabled
        if (userSettings.telegramBotEnabled.value && userSettings.telegramRunInBackground.value) {
            com.example.service.TelegramBotForegroundService.start(this)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: SmartDownloaderApplication
            private set
    }
}
