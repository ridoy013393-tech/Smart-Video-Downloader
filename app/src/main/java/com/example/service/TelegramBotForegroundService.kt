package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.SmartDownloaderApplication

/**
 * Foreground Service that keeps the Telegram Bot Polling loop alive in the background
 * so incoming YouTube and TikTok links sent to the bot are downloaded even when the app is closed.
 */
class TelegramBotForegroundService : Service() {

    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        acquireWakeLock()

        val notification = buildForegroundNotification()
        startForegroundCompat(notification)

        val app = applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
        app.telegramBotManager.startPolling()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SmartDownloader::TelegramBotWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(24 * 60 * 60 * 1000L) // 24 hours max safeguard
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val app = applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
                app.telegramBotManager.stopPolling()
                try {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    notificationManager.cancel(NOTIFICATION_ID)
                } catch (_: Exception) {}
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val notification = buildForegroundNotification()
                startForegroundCompat(notification)
                val app = applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
                app.telegramBotManager.startPolling()
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Telegram Downloader Bot",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Telegram bot active to download video links sent via Telegram"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            2001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TelegramBotForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            2002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("🤖 Telegram Bot Active • Dev @ridoy4215")
            .setContentText("Listening for video download links from bot")
            .setSubText("@ridoy4215")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("🤖 Telegram Bot Active • Dev @ridoy4215")
                    .setSummaryText("Smart Downloader • @ridoy4215")
                    .bigText("Listening for YouTube & TikTok video links from @Permission51_bot\n👨‍💻 Developer: @ridoy4215")
            )
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Bot", stopPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(false)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseWakeLock()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
            notificationManager.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {}
        val app = applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
        app.telegramBotManager.stopPolling()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "telegram_bot_service_channel"
        const val NOTIFICATION_ID = 9912
        const val ACTION_START = "com.example.service.START_TELEGRAM_BOT"
        const val ACTION_STOP = "com.example.service.STOP_TELEGRAM_BOT"

        fun start(context: Context) {
            val intent = Intent(context, TelegramBotForegroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TelegramBotForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
