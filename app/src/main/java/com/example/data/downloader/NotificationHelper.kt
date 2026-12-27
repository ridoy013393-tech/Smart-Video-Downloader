package com.example.data.downloader

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.receiver.DownloadActionReceiver
import com.example.util.FileUtils

/**
 * Universal and Reliable Download Notification System
 *
 * Implements full Android lifecycle notifications for:
 * - ⬇️ Download Started
 * - 📊 Download Progress (Percentage, Downloaded / Total Size, Speed, ETA, Pause & Cancel actions)
 * - ✅ Download Complete (Direct OPEN and SHARE actions)
 * - ⏸️ Download Paused (RESUME & CANCEL actions)
 * - ▶️ Download Resumed
 * - 🛑 Download Cancelled
 * - ❌ Download Failed (with cause & RETRY action)
 * - ⚠️ Server / API Error (with RETRY action)
 * - 📡 Connection Lost
 * - 🌐 Connection Restored (with RESUME action)
 * - ⚠️ Stream / Audio Issue Alert
 * - 📥 Queue Summary Notification
 * - 🎬 Video Link Ready (Clipboard detection)
 */
class NotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /**
     * Notification Channel initialization
     */
    fun setupNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 1. Progress channel (Low importance for smooth, silent live progress updates)
            val progressChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.download_channel_desc)
                setShowBadge(false)
            }

            // 2. Alert & Completion channel (Default/High importance for sounds/vibrations on completion)
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                context.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.alert_channel_desc)
                setShowBadge(true)
                enableVibration(true)
            }

            // 3. Link Detection channel
            val linkChannel = NotificationChannel(
                LINK_CHANNEL_ID,
                context.getString(R.string.link_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.link_channel_desc)
                setShowBadge(true)
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(progressChannel)
            notificationManager.createNotificationChannel(alertChannel)
            notificationManager.createNotificationChannel(linkChannel)
        }
    }

    /**
     * 1. ⬇️ Download Started Notification
     */
    fun showStartedNotification(downloadId: Long, title: String) {
        if (!hasNotificationPermission()) return

        val contentIntent = createContentPendingIntent(downloadId)
        val cancelAction = createCancelAction(downloadId)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("⬇️ Download Started")
            .setContentText("Your video download has started: $title")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("⬇️ Download Started")
                    .bigText("Your video download has started:\n$title")
            )
            .setContentIntent(contentIntent)
            .addAction(cancelAction)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, 0, true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * Builds the initial persistent notification when Foreground Service starts
     */
    fun buildInitialForegroundNotification(): android.app.Notification {
        val contentIntent = createContentPendingIntent(0L)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("⬇️ Video Downloader Active")
            .setContentText("Preparing downloads...")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, 0, true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /**
     * Builds persistent progress notification with interactive controls for a single download
     */
    fun buildProgressNotification(
        downloadId: Long,
        title: String,
        progressPercent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        remainingSeconds: Long = 0L,
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        isMuxing: Boolean = false,
        isForegroundService: Boolean = false
    ): android.app.Notification {
        val contentIntent = createContentPendingIntent(downloadId)
        val pauseAction = createPauseAction(downloadId)
        val cancelAction = createCancelAction(downloadId)

        val speedStr = FileUtils.formatSpeed(speedBytesPerSec)
        val downloadedStr = FileUtils.formatBytes(downloadedBytes)
        val totalStr = if (totalBytes > 0) FileUtils.formatBytes(totalBytes) else "--"

        val titleText = if (isMuxing) {
            "🔄 Merging Audio & Video..."
        } else {
            "Downloading Video — $progressPercent%"
        }

        val shortText = if (isMuxing) {
            "Processing final video file..."
        } else {
            "$downloadedStr / $totalStr • $speedStr"
        }

        val etaText = if (remainingSeconds > 0) " • ETA: ${remainingSeconds}s" else ""
        val detailedText = "$title\n$downloadedStr of $totalStr • Speed: $speedStr$etaText"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(titleText)
            .setContentText(shortText)
            .setSubText("@ridoy4215 • High Speed")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(titleText)
                    .setSummaryText("Smart Downloader • @ridoy4215")
                    .bigText(if (isMuxing) "$title\nঅডিও এবং ভিডিও ট্র্যাক মার্জ করা হচ্ছে..." else detailedText)
            )
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isMuxing) {
            builder.setProgress(100, 99, true)
        } else if (totalBytes > 0) {
            builder.setProgress(100, progressPercent.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, true)
        }

        if (!isMuxing) {
            builder.addAction(pauseAction)
        }
        builder.addAction(cancelAction)

        return builder.build()
    }

    /**
     * Builds an aggregate progress notification when multiple items are downloading simultaneously
     */
    fun buildMultiDownloadNotification(
        activeCount: Int,
        progressPercent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long
    ): android.app.Notification {
        val contentIntent = createContentPendingIntent(0L)
        val speedStr = FileUtils.formatSpeed(speedBytesPerSec)
        val downloadedStr = FileUtils.formatBytes(downloadedBytes)
        val totalStr = if (totalBytes > 0) FileUtils.formatBytes(totalBytes) else "--"

        val titleText = "⬇️ Downloading $activeCount files ($progressPercent%)"
        val text = "$downloadedStr / $totalStr • $speedStr"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(titleText)
            .setContentText(text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(titleText)
                    .bigText("$text\n$activeCount tasks actively running in background")
            )
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /**
     * 2. 📊 Download Progress Notification (Live Updating)
     * Displays: Progress %, Downloaded Size, Total Size, Speed, ETA, and Pause/Cancel buttons.
     */
    fun showProgressNotification(
        downloadId: Long,
        title: String,
        progressPercent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        remainingSeconds: Long = 0L,
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        isMuxing: Boolean = false
    ) {
        if (!hasNotificationPermission()) return

        val notification = buildProgressNotification(
            downloadId = downloadId,
            title = title,
            progressPercent = progressPercent,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            remainingSeconds = remainingSeconds,
            status = status,
            isMuxing = isMuxing
        )

        notifySafe(downloadId.toInt(), notification)
    }

    /**
     * Helper to compute unique completion notification ID so it is completely distinct from progress notification
     */
    fun getCompletedNotificationId(downloadId: Long): Int {
        return (downloadId.toInt() % 10000) + 20000
    }

    /**
     * 3. ✅ Download Complete Notification
     * Includes direct "OPEN" and "SHARE" actions.
     * Automatically dismisses previous "Downloading..." notification before showing.
     */
    fun showCompletedNotification(
        downloadId: Long,
        title: String,
        filePath: String?,
        mimeType: String = "video/*"
    ) {
        if (!hasNotificationPermission()) return

        // 1. Immediately remove the ongoing "Downloading..." notification
        cancelNotification(downloadId)

        val contentIntent = if (!filePath.isNullOrBlank()) {
            createPlayInAppPendingIntent(downloadId, filePath, title, mimeType)
        } else {
            createContentPendingIntent(downloadId)
        }

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("✅ Download Complete • Dev: @ridoy4215")
            .setContentText("$title — Saved to Gallery")
            .setSubText("@ridoy4215")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("✅ Download Complete")
                    .setSummaryText("Smart Downloader • @ridoy4215")
                    .bigText("Download completed successfully:\n$title\n📁 Saved to Gallery\n👨‍💻 Developer: @ridoy4215")
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        if (!filePath.isNullOrBlank()) {
            val openAction = createOpenAction(downloadId, filePath, mimeType, title)
            val shareAction = createShareAction(filePath, mimeType, title)
            builder.addAction(openAction)
            builder.addAction(shareAction)
        }

        // Post to distinct completion notification ID so it never conflicts with progress notifications
        val completeNotifId = getCompletedNotificationId(downloadId)
        notifySafe(completeNotifId, builder.build())
    }

    /**
     * 4. ⏸️ Download Paused Notification
     */
    fun showPausedNotification(
        downloadId: Long,
        title: String,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        if (!hasNotificationPermission()) return

        // Remove active downloading progress notification
        cancelNotification(downloadId)

        val contentIntent = createContentPendingIntent(downloadId)
        val resumeAction = createResumeAction(downloadId)
        val cancelAction = createCancelAction(downloadId)

        val downloadedStr = FileUtils.formatBytes(downloadedBytes)
        val totalStr = if (totalBytes > 0) FileUtils.formatBytes(totalBytes) else "--"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_pause)
            .setContentTitle("⏸️ Download Paused")
            .setContentText("$title ($downloadedStr / $totalStr)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("⏸️ Download Paused")
                    .bigText("ডাউনলোড সাময়িকভাবে বিরতিতে আছে:\n$title\nসংগৃহীত: $downloadedStr / $totalStr")
            )
            .setContentIntent(contentIntent)
            .addAction(resumeAction)
            .addAction(cancelAction)
            .setAutoCancel(false)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * 5. ▶️ Download Resumed Notification
     */
    fun showResumedNotification(downloadId: Long, title: String) {
        if (!hasNotificationPermission()) return

        // Clear paused notification
        cancelNotification(downloadId)

        val contentIntent = createContentPendingIntent(downloadId)
        val pauseAction = createPauseAction(downloadId)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("▶️ Download Resumed")
            .setContentText("Resuming: $title")
            .setContentIntent(contentIntent)
            .addAction(pauseAction)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * 6. 🛑 Download Cancelled Notification
     */
    fun showCancelledNotification(downloadId: Long, title: String) {
        if (!hasNotificationPermission()) return

        // Clean up any progress or completion notification
        cancelNotification(downloadId)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_close_clear_cancel)
            .setContentTitle("🛑 Download Cancelled")
            .setContentText("$title download was cancelled.")
            .setAutoCancel(true)
            .setOngoing(false)
            .setTimeoutAfter(4000)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * 7. ❌ Download Failed Notification & API Error
     */
    fun showFailedNotification(
        downloadId: Long,
        title: String,
        errorMessage: String?,
        isApiError: Boolean = false
    ) {
        if (!hasNotificationPermission()) return

        val contentIntent = createContentPendingIntent(downloadId)
        val retryAction = createRetryAction(downloadId)

        val header = if (isApiError) "⚠️ Server/API Error" else "❌ Download Failed"
        val desc = errorMessage ?: "ডাউনলোড প্রক্রিয়াটিতে ত্রুটি দেখা দিয়েছে।"

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(header)
            .setContentText(desc)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(header)
                    .bigText("$header: $title\n$desc")
            )
            .setContentIntent(contentIntent)
            .addAction(retryAction)
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * 8. 📡 Connection Lost Notification
     */
    fun showNetworkLostNotification() {
        if (!hasNotificationPermission()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_NETWORK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("📡 Connection Lost")
            .setContentText("ইন্টারনেট সংযোগ বিচ্ছিন্ন হয়েছে। নেটওয়ার্কের জন্য অপেক্ষা করা হচ্ছে...")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notifySafe(NOTIFICATION_ID_NETWORK, builder.build())
    }

    /**
     * 9. 🌐 Connection Restored Notification
     */
    fun showNetworkRestoredNotification() {
        if (!hasNotificationPermission()) return

        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_RESUME_ALL
        }
        val resumeAllPendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID_NETWORK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resumeAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_media_play,
            "RESUME DOWNLOADS",
            resumeAllPendingIntent
        ).build()

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("🌐 Connection Restored")
            .setContentText("ইন্টারনেট সংযোগ ফিরে এসেছে। ডাউনলোড পুনরায় চালু করুন।")
            .addAction(resumeAction)
            .setAutoCancel(true)
            .setOngoing(false)
            .setTimeoutAfter(10000)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notifySafe(NOTIFICATION_ID_NETWORK, builder.build())
    }

    /**
     * 10. ⚠️ Stream Issue Alert Notification
     */
    fun showStreamIssueNotification(downloadId: Long, title: String, issueDetail: String) {
        if (!hasNotificationPermission()) return

        val contentIntent = createContentPendingIntent(downloadId)
        val retryAction = createRetryAction(downloadId)

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("⚠️ Download Issue")
            .setContentText(issueDetail)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("⚠️ Download Issue")
                    .bigText("Download Issue: $title\n$issueDetail")
            )
            .setContentIntent(contentIntent)
            .addAction(retryAction)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notifySafe(downloadId.toInt(), builder.build())
    }

    /**
     * 11. 📥 Queue Summary Notification (When multiple downloads are active/queued)
     */
    fun showQueueSummaryNotification(queueCount: Int, activeCount: Int) {
        if (!hasNotificationPermission() || queueCount <= 1) {
            dismissQueueSummaryNotification()
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_QUEUE_SUMMARY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("📥 $queueCount Downloads in Queue")
            .setContentText("$activeCount active downloading, ${queueCount - activeCount} waiting")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        notifySafe(NOTIFICATION_ID_QUEUE_SUMMARY, builder.build())
    }

    fun dismissQueueSummaryNotification() {
        cancelNotification(NOTIFICATION_ID_QUEUE_SUMMARY.toLong())
    }

    fun dismissNetworkNotification() {
        cancelNotification(NOTIFICATION_ID_NETWORK.toLong())
    }

    /**
     * 12. 🎉 Batch Download Complete Notification
     */
    fun showBatchCompleteNotification(totalCount: Int, successfulCount: Int, failedCount: Int) {
        if (!hasNotificationPermission()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BATCH_COMPLETE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title: String
        val text: String
        val isAllSuccess = failedCount == 0

        if (isAllSuccess) {
            title = "✅ Batch Download Complete"
            text = "$successfulCount / $totalCount Videos Downloaded Successfully"
        } else {
            title = "⚠️ Batch Download Finished"
            text = "$successfulCount / $totalCount Completed • $failedCount Failed"
        }

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(if (isAllSuccess) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\nAll downloaded media have been verified and saved to Gallery."))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (failedCount > 0) {
            val retryIntent = Intent(context, DownloadActionReceiver::class.java).apply {
                action = ACTION_RETRY_ALL_FAILED
            }
            val retryPendingIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID_BATCH_COMPLETE + 1,
                retryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_menu_rotate,
                "RETRY FAILED",
                retryPendingIntent
            )
        }

        notifySafe(NOTIFICATION_ID_BATCH_COMPLETE, builder.build())
    }

    fun dismissBatchCompleteNotification() {
        cancelNotification(NOTIFICATION_ID_BATCH_COMPLETE.toLong())
    }

    /**
     * 12. 🎬 Detected Link Notification (Universal Clipboard Detection)
     */
    fun showDetectedLinkNotification(url: String) {
        if (!hasNotificationPermission()) return

        val targetIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DETECTED_URL, url)
            putExtra(EXTRA_AUTO_ANALYZE, true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_DETECTED_LINK,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val downloadAction = NotificationCompat.Action.Builder(
            android.R.drawable.stat_sys_download,
            "DOWNLOAD NOW",
            pendingIntent
        ).build()

        val builder = NotificationCompat.Builder(context, LINK_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("🎬 Video Link Ready")
            .setContentText("আপনার কপি করা ভিডিও লিংক Download করার জন্য প্রস্তুত।")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("🎬 Video Link Ready")
                    .bigText("আপনার কপি করা ভিডিও লিংক Download করার জন্য প্রস্তুত।\n$url")
            )
            .setContentIntent(pendingIntent)
            .addAction(downloadAction)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notifySafe(NOTIFICATION_ID_DETECTED_LINK, builder.build())
    }

    fun dismissDetectedLinkNotification() {
        cancelNotification(NOTIFICATION_ID_DETECTED_LINK.toLong())
    }

    fun cancelNotification(downloadId: Long) {
        try {
            val progressId = downloadId.toInt()
            val completeId = getCompletedNotificationId(downloadId)
            notificationManager.cancel(progressId)
            notificationManager.cancel(completeId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cancelForegroundNotification() {
        try {
            notificationManager.cancel(NOTIFICATION_ID_FOREGROUND_SERVICE)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Cleans up any lingering/orphaned progress or alert notifications from terminated or crashed sessions.
     */
    fun cleanStaleNotifications() {
        try {
            notificationManager.cancel(NOTIFICATION_ID_FOREGROUND_SERVICE)
            notificationManager.cancel(NOTIFICATION_ID_NETWORK)
            notificationManager.cancel(NOTIFICATION_ID_QUEUE_SUMMARY)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- Action & PendingIntent Builders ---

    private fun createContentPendingIntent(downloadId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            downloadId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createPauseAction(downloadId: Long): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_PAUSE
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            downloadId.toInt() * 10 + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_media_pause,
            "PAUSE",
            pendingIntent
        ).build()
    }

    private fun createResumeAction(downloadId: Long): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_RESUME
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            downloadId.toInt() * 10 + 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_media_play,
            "RESUME",
            pendingIntent
        ).build()
    }

    private fun createCancelAction(downloadId: Long): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            downloadId.toInt() * 10 + 3,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "CANCEL",
            pendingIntent
        ).build()
    }

    private fun createRetryAction(downloadId: Long): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_RETRY
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            downloadId.toInt() * 10 + 4,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_rotate,
            "RETRY",
            pendingIntent
        ).build()
    }

    private fun createPlayInAppPendingIntent(
        downloadId: Long,
        filePath: String,
        title: String,
        mimeType: String
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_PLAY_FILE_PATH, filePath)
            putExtra(EXTRA_PLAY_TITLE, title)
            putExtra(EXTRA_PLAY_MEDIA_TYPE, if (mimeType.startsWith("audio/", ignoreCase = true)) "AUDIO" else "VIDEO")
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        return PendingIntent.getActivity(
            context,
            getCompletedNotificationId(downloadId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenAction(
        downloadId: Long,
        filePath: String,
        mimeType: String,
        title: String
    ): NotificationCompat.Action {
        val pendingIntent = createPlayInAppPendingIntent(downloadId, filePath, title, mimeType)
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_media_play,
            "PLAY",
            pendingIntent
        ).build()
    }

    private fun createShareAction(filePath: String, mimeType: String, title: String): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = ACTION_SHARE
            putExtra(EXTRA_FILE_PATH, filePath)
            putExtra(EXTRA_MIME_TYPE, mimeType)
            putExtra(EXTRA_TITLE, title)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            filePath.hashCode() + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_share,
            "SHARE",
            pendingIntent
        ).build()
    }

    private fun notifySafe(notificationId: Int, notification: android.app.Notification) {
        try {
            notificationManager.notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Notification permission revoked
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        const val CHANNEL_ID = "smart_video_downloads_channel"
        const val ALERT_CHANNEL_ID = "smart_video_alerts_channel"
        const val LINK_CHANNEL_ID = "smart_video_link_channel"

        const val NOTIFICATION_ID_FOREGROUND_SERVICE = 10001
        const val NOTIFICATION_ID_DETECTED_LINK = 9999
        const val NOTIFICATION_ID_NETWORK = 9998
        const val NOTIFICATION_ID_QUEUE_SUMMARY = 9997
        const val NOTIFICATION_ID_BATCH_COMPLETE = 9996

        const val EXTRA_DETECTED_URL = "extra_detected_url"
        const val EXTRA_AUTO_ANALYZE = "extra_auto_analyze"

        const val ACTION_PAUSE = "com.example.action.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.example.action.RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "com.example.action.CANCEL_DOWNLOAD"
        const val ACTION_RETRY = "com.example.action.RETRY_DOWNLOAD"
        const val ACTION_OPEN = "com.example.action.OPEN_DOWNLOAD"
        const val ACTION_SHARE = "com.example.action.SHARE_DOWNLOAD"
        const val ACTION_RESUME_ALL = "com.example.action.RESUME_ALL"
        const val ACTION_RETRY_ALL_FAILED = "com.example.action.RETRY_ALL_FAILED"

        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_MIME_TYPE = "extra_mime_type"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PLAY_FILE_PATH = "extra_play_file_path"
        const val EXTRA_PLAY_TITLE = "extra_play_title"
        const val EXTRA_PLAY_MEDIA_TYPE = "extra_play_media_type"
    }
}
