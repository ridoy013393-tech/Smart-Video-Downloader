package com.example.util

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.MediaType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileUtils {

    /**
     * Sanitizes video title into a valid filename on Android storage
     */
    fun sanitizeFilename(title: String, extension: String): String {
        // Strip illegal filesystem characters: \ / : * ? " < > | and control chars
        var clean = title.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
            .trim()
            .replace(Regex("\\s+"), " ")

        if (clean.isBlank()) {
            clean = "Video_${System.currentTimeMillis()}"
        }

        // Limit length to avoid exceeding filesystem path limits
        if (clean.length > 80) {
            clean = clean.take(80).trim()
        }

        val cleanExt = extension.trim().removePrefix(".").lowercase(Locale.ROOT)
        return "$clean.$cleanExt"
    }

    /**
     * Gets the destination directory for temporary working files and streams
     */
    fun getDownloadDirectory(context: Context): File {
        // Working directory in external cache/files
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.cacheDir
        val workDir = File(baseDir, "SmartDownloaderTemp")
        if (!workDir.exists()) workDir.mkdirs()
        return workDir
    }

    /**
     * Gets the public media destination directory
     */
    fun getPublicMediaDirectory(mediaType: MediaType): File {
        val targetType = when (mediaType) {
            MediaType.AUDIO -> Environment.DIRECTORY_MUSIC
            MediaType.VIDEO -> Environment.DIRECTORY_MOVIES
            MediaType.OTHER -> Environment.DIRECTORY_PICTURES
        }
        val publicDir = Environment.getExternalStoragePublicDirectory(targetType)
        val appFolder = File(publicDir, "SmartDownloader")
        if (!appFolder.exists()) appFolder.mkdirs()
        return appFolder
    }

    /**
     * Creates a unique file, appending (1), (2) if the file already exists
     */
    fun getUniqueFile(directory: File, filename: String): File {
        var file = File(directory, filename)
        if (!file.exists()) return file

        val nameWithoutExt = filename.substringBeforeLast(".")
        val ext = filename.substringAfterLast(".", "")
        var count = 1
        while (file.exists()) {
            val newName = if (ext.isNotEmpty()) "$nameWithoutExt ($count).$ext" else "$nameWithoutExt ($count)"
            file = File(directory, newName)
            count++
        }
        return file
    }

    /**
     * Scans the file with MediaStore so it appears instantly in Phone Gallery & Media Players
     */
    fun scanMediaFile(context: Context, file: File, mimeType: String? = null) {
        try {
            val resolvedMime = mimeType ?: if (file.name.endsWith(".mp3", ignoreCase = true) || file.name.endsWith(".m4a", ignoreCase = true)) "audio/*" else "video/*"
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(file.absolutePath),
                arrayOf(resolvedMime)
            ) { path, uri ->
                // Media scan complete and indexed
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Formats bytes to human readable string: B, KB, MB, GB
     */
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, 4)
        return String.format(
            Locale.getDefault(),
            "%.1f %s",
            bytes / Math.pow(1024.0, digitGroups.toDouble()),
            units[digitGroups]
        )
    }

    fun formatFileSize(bytes: Long): String = formatBytes(bytes)

    /**
     * Formats download speed in KB/s or MB/s
     */
    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0) return "0 KB/s"
        return if (bytesPerSec >= 1024 * 1024) {
            String.format(Locale.getDefault(), "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        } else {
            String.format(Locale.getDefault(), "%.0f KB/s", bytesPerSec / 1024.0)
        }
    }

    /**
     * Formats ETA seconds into mm:ss or hh:mm:ss
     */
    fun formatEta(seconds: Long): String {
        if (seconds <= 0) return "--"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.getDefault(), "%dh %02dm", hrs, mins)
        } else if (mins > 0) {
            String.format(Locale.getDefault(), "%dm %02ds", mins, secs)
        } else {
            String.format(Locale.getDefault(), "%ds", secs)
        }
    }

    /**
     * Formats timestamp into date time string
     */
    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    /**
     * Opens downloaded file with an external player (supports file paths & content:// URIs)
     */
    fun openFile(context: Context, filePath: String?, mediaType: MediaType) {
        if (filePath.isNullOrBlank()) {
            Toast.makeText(context, "File path not available", Toast.LENGTH_SHORT).show()
            return
        }

        val uri: Uri? = if (filePath.startsWith("content://", ignoreCase = true)) {
            Uri.parse(filePath)
        } else {
            val file = File(filePath)
            if (file.exists() && file.length() > 0L) {
                try {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } catch (_: Exception) {
                    MediaStoreHelper.lookupMediaStoreUri(context, filePath, mediaType)
                }
            } else {
                MediaStoreHelper.lookupMediaStoreUri(context, filePath, mediaType)
            }
        }

        if (uri == null) {
            Toast.makeText(context, "File not found on device storage", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val mimeType = when (mediaType) {
                MediaType.VIDEO -> "video/*"
                MediaType.AUDIO -> "audio/*"
                MediaType.OTHER -> "*/*"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "No app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Shares downloaded file via Android Share Sheet (supports file paths & content:// URIs)
     */
    fun shareFile(context: Context, filePath: String?, title: String, mediaType: MediaType) {
        if (filePath.isNullOrBlank()) {
            Toast.makeText(context, "File path not available", Toast.LENGTH_SHORT).show()
            return
        }

        val uri: Uri? = if (filePath.startsWith("content://", ignoreCase = true)) {
            Uri.parse(filePath)
        } else {
            val file = File(filePath)
            if (file.exists() && file.length() > 0L) {
                try {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } catch (_: Exception) {
                    MediaStoreHelper.lookupMediaStoreUri(context, filePath, mediaType)
                }
            } else {
                MediaStoreHelper.lookupMediaStoreUri(context, filePath, mediaType)
            }
        }

        if (uri == null) {
            Toast.makeText(context, "File not found to share", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val mimeType = when (mediaType) {
                MediaType.VIDEO -> "video/*"
                MediaType.AUDIO -> "audio/*"
                MediaType.OTHER -> "*/*"
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Shared from Smart Video Downloader: $title")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open share dialog: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Exports / Shares the current installed APK file to user's downloads or via share sheet
     */
    fun exportApk(context: Context): Boolean {
        return try {
            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists()) {
                Toast.makeText(context, "APK file not found on device", Toast.LENGTH_SHORT).show()
                return false
            }

            val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.cacheDir
            val exportedApk = File(targetDir, "SmartVideoDownloader_v${AppConfig.getDisplayVersion(context)}.apk")
            sourceApk.copyTo(exportedApk, overwrite = true)

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportedApk
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, apkUri)
                putExtra(Intent.EXTRA_SUBJECT, "Smart Video Downloader APK")
                putExtra(Intent.EXTRA_TEXT, "Here is the Smart Video Downloader installation APK (v${AppConfig.getDisplayVersion(context)})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(shareIntent, "Export / Save APK via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(context, "Exporting APK: ${exportedApk.name}", Toast.LENGTH_SHORT).show()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to export APK: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            false
        }
    }

    /**
     * Copies the installed APK off the main thread before opening the share sheet.
     */
    suspend fun exportApkAsync(context: Context): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists()) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Toast.makeText(context, "APK file not found on device", Toast.LENGTH_SHORT).show()
                }
                return@withContext false
            }

            val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.cacheDir
            val version = AppConfig.getDisplayVersion(context)
            val exportedApk = File(targetDir, "SmartVideoDownloader_v$version.apk")
            sourceApk.copyTo(exportedApk, overwrite = true)

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportedApk
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, apkUri)
                putExtra(Intent.EXTRA_SUBJECT, "Smart Video Downloader APK")
                putExtra(Intent.EXTRA_TEXT, "Here is the Smart Video Downloader installation APK (v$version)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(shareIntent, "Export / Save APK via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                context.startActivity(chooser)
                Toast.makeText(context, "Exporting APK: ${exportedApk.name}", Toast.LENGTH_SHORT).show()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                Toast.makeText(context, "Failed to export APK: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
            false
        }
    }
}
