package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.SmartDownloaderApplication

/**
 * BroadcastReceiver triggered by AlarmManager when a scheduled download time arrives.
 */
class ScheduledDownloadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
        val repository = app.downloadRepository

        when (action) {
            ACTION_SCHEDULED_DOWNLOAD -> {
                val downloadId = intent.getLongExtra(EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != -1L) {
                    repository.handleScheduledDownloadTrigger(downloadId)
                } else {
                    repository.checkAndTriggerScheduledDownloads()
                }
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                repository.checkAndTriggerScheduledDownloads()
            }
        }
    }

    companion object {
        const val ACTION_SCHEDULED_DOWNLOAD = "com.example.action.SCHEDULED_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "extra_scheduled_download_id"

        /**
         * Sets an exact or inexact alarm using AlarmManager to resume the download at the given timestamp.
         */
        fun scheduleDownloadAlarm(context: Context, downloadId: Long, triggerAtMillis: Long) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ScheduledDownloadReceiver::class.java).apply {
                action = ACTION_SCHEDULED_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                downloadId.toInt() * 100 + 7,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } catch (e: SecurityException) {
                // If exact alarm permission not granted or restricted on Android 12+, fallback to normal set()
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        /**
         * Cancels any scheduled alarm for the given download ID.
         */
        fun cancelDownloadAlarm(context: Context, downloadId: Long) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ScheduledDownloadReceiver::class.java).apply {
                action = ACTION_SCHEDULED_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                downloadId.toInt() * 100 + 7,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }
}
