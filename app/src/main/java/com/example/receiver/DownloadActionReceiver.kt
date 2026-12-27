package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.SmartDownloaderApplication
import com.example.data.downloader.NotificationHelper
import java.io.File

/**
 * Universal Action BroadcastReceiver for Download Notifications
 *
 * Handles background user actions:
 * - PAUSE: Pauses download in progress
 * - RESUME: Resumes paused download
 * - CANCEL: Cancels download and cleans up
 * - RETRY: Retries a failed download
 * - OPEN: Directly launches the video or audio file with user's preferred player
 * - SHARE: Opens system share sheet for downloaded file
 * - RESUME_ALL: Resumes all paused/pending downloads when network is restored
 */
class DownloadActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? SmartDownloaderApplication ?: SmartDownloaderApplication.instance
        val repository = app.downloadRepository

        when (action) {
            NotificationHelper.ACTION_PAUSE -> {
                val downloadId = intent.getLongExtra(NotificationHelper.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != -1L) {
                    repository.pauseDownload(downloadId)
                }
            }

            NotificationHelper.ACTION_RESUME -> {
                val downloadId = intent.getLongExtra(NotificationHelper.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != -1L) {
                    repository.resumeDownload(downloadId)
                }
            }

            NotificationHelper.ACTION_CANCEL -> {
                val downloadId = intent.getLongExtra(NotificationHelper.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != -1L) {
                    repository.cancelDownload(downloadId, deleteFile = true)
                }
            }

            NotificationHelper.ACTION_RETRY -> {
                val downloadId = intent.getLongExtra(NotificationHelper.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != -1L) {
                    repository.retryDownload(downloadId)
                }
            }

            NotificationHelper.ACTION_RESUME_ALL -> {
                repository.resumeAll()
                repository.notificationHelper.dismissNetworkNotification()
            }

            NotificationHelper.ACTION_RETRY_ALL_FAILED -> {
                repository.retryAllFailed()
                repository.notificationHelper.dismissBatchCompleteNotification()
            }

            NotificationHelper.ACTION_OPEN -> {
                val filePath = intent.getStringExtra(NotificationHelper.EXTRA_FILE_PATH)
                val mimeType = intent.getStringExtra(NotificationHelper.EXTRA_MIME_TYPE) ?: "video/*"
                if (!filePath.isNullOrBlank()) {
                    openMediaFile(context, filePath, mimeType)
                }
            }

            NotificationHelper.ACTION_SHARE -> {
                val filePath = intent.getStringExtra(NotificationHelper.EXTRA_FILE_PATH)
                val mimeType = intent.getStringExtra(NotificationHelper.EXTRA_MIME_TYPE) ?: "video/*"
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: "Share Video"
                if (!filePath.isNullOrBlank()) {
                    shareMediaFile(context, filePath, mimeType, title)
                }
            }
        }
    }

    private fun openMediaFile(context: Context, filePath: String, mimeType: String) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0) {
            Toast.makeText(context, "ফাইলটি খুঁজে পাওয়া যায়নি।", Toast.LENGTH_SHORT).show()
            // Launch main app
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            context.startActivity(appIntent)
            return
        }

        try {
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mimeType)
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }

            val chooser = Intent.createChooser(viewIntent, "Open with").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "প্লেয়ার খুলতে সমস্যা হয়েছে।", Toast.LENGTH_SHORT).show()
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            try {
                context.startActivity(appIntent)
            } catch (_: Exception) {}
        }
    }

    private fun shareMediaFile(context: Context, filePath: String, mimeType: String, title: String) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0) {
            Toast.makeText(context, "ফাইলটি খুঁজে পাওয়া যায়নি।", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }

            val chooser = Intent.createChooser(shareIntent, "Share with").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "শেয়ার করতে সমস্যা হয়েছে।", Toast.LENGTH_SHORT).show()
        }
    }
}
