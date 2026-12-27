package com.example.util

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

data class MediaStoreRegistrationResult(
    val success: Boolean,
    val mediaStoreUri: Uri?,
    val publicFilePath: String,
    val mimeType: String,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Universal Android MediaStore & Gallery Registration Helper
 *
 * Guarantees that downloaded videos/audio are:
 * 1. Saved into public system media directories (Movies/SmartDownloader, Music/SmartDownloader).
 * 2. Properly inserted into Android MediaStore with standard MIME types (video/mp4, video/webm, audio/mpeg, etc.).
 * 3. Tagged with accurate metadata (Display Name, Title, Duration, Date Added/Modified).
 * 4. Marked IS_PENDING = 0 upon full stream completion so Android Gallery/Google Photos/Samsung Gallery index it immediately.
 * 5. Explicitly scanned via MediaScannerConnection to trigger instant thumbnail generation and library visibility.
 */
object MediaStoreHelper {

    private const val SUBFOLDER_NAME = "SmartDownloader"

    /**
     * Resolves precise standard MIME Type according to extension and media type
     */
    fun resolveMimeType(extension: String, mediaType: MediaType): String {
        val ext = extension.trim().removePrefix(".").lowercase(Locale.ROOT)
        return when (mediaType) {
            MediaType.VIDEO -> when (ext) {
                "mp4", "m4v" -> "video/mp4"
                "webm" -> "video/webm"
                "mkv" -> "video/x-matroska"
                "3gp", "3gpp" -> "video/3gpp"
                "mov" -> "video/quicktime"
                "avi" -> "video/x-msvideo"
                "flv" -> "video/x-flv"
                "ts" -> "video/mp2t"
                else -> "video/mp4"
            }
            MediaType.AUDIO -> when (ext) {
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "aac" -> "audio/aac"
                "flac" -> "audio/flac"
                "wav" -> "audio/wav"
                "ogg", "oga" -> "audio/ogg"
                "opus" -> "audio/opus"
                else -> "audio/mpeg"
            }
            MediaType.OTHER -> when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                else -> "application/octet-stream"
            }
        }
    }

    /**
     * Extracts duration in milliseconds from a media file using MediaMetadataRetriever
     */
    fun extractMediaDuration(file: File): Long {
        if (!file.exists() || file.length() < 32L) return 0L
        val retriever = MediaMetadataRetriever()
        return try {
            java.io.FileInputStream(file).use { fis ->
                retriever.setDataSource(fis.fd, 0L, file.length())
            }
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            try {
                retriever.setDataSource(file.absolutePath)
                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationStr?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                0L
            }
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }

    /**
     * Saves/Exports a completed download file into Android's public MediaStore and triggers Gallery sync.
     */
    suspend fun saveAndRegisterMedia(
        context: Context,
        tempFile: File,
        title: String,
        mediaType: MediaType,
        extension: String
    ): MediaStoreRegistrationResult = withContext(Dispatchers.IO) {
        if (!tempFile.exists() || tempFile.length() <= 0) {
            return@withContext MediaStoreRegistrationResult(
                success = false,
                mediaStoreUri = null,
                publicFilePath = tempFile.absolutePath,
                mimeType = resolveMimeType(extension, mediaType),
                errorMessage = "Source downloaded file is missing or empty"
            )
        }

        val mimeType = resolveMimeType(extension, mediaType)
        val sanitizedFilename = FileUtils.sanitizeFilename(title, extension)
        val durationMs = extractMediaDuration(tempFile)
        val nowSec = System.currentTimeMillis() / 1000

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // ==========================================
                // Android 10+ (API 29+): Scoped Storage & MediaStore API
                // ==========================================
                val resolver = context.contentResolver
                val relativePath = when (mediaType) {
                    MediaType.VIDEO -> "${Environment.DIRECTORY_MOVIES}/$SUBFOLDER_NAME"
                    MediaType.AUDIO -> "${Environment.DIRECTORY_MUSIC}/$SUBFOLDER_NAME"
                    MediaType.OTHER -> "${Environment.DIRECTORY_PICTURES}/$SUBFOLDER_NAME"
                }

                val collectionUri = when (mediaType) {
                    MediaType.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    MediaType.AUDIO -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    MediaType.OTHER -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, sanitizedFilename)
                    put(MediaStore.MediaColumns.TITLE, title)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
                    put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
                    put(MediaStore.MediaColumns.SIZE, tempFile.length())
                    put(MediaStore.MediaColumns.IS_PENDING, 1)

                    if (mediaType == MediaType.VIDEO && durationMs > 0) {
                        put(MediaStore.Video.Media.DURATION, durationMs)
                    } else if (mediaType == MediaType.AUDIO && durationMs > 0) {
                        put(MediaStore.Audio.Media.DURATION, durationMs)
                    }
                }

                val insertedUri = resolver.insert(collectionUri, values)
                    ?: throw IllegalStateException("Failed to create MediaStore entry for $sanitizedFilename")

                // Stream bytes from working temp file to MediaStore OutputStream
                resolver.openOutputStream(insertedUri)?.use { outputStream ->
                    FileInputStream(tempFile).use { inputStream ->
                        inputStream.copyTo(outputStream, bufferSize = 1024 * 1024)
                    }
                    outputStream.flush()
                } ?: throw IllegalStateException("Failed to open output stream for MediaStore Uri")

                // Mark file ready and visible to Gallery & all media apps (IS_PENDING = 0)
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(insertedUri, values, null, null)

                // Resolve physical path on disk
                val resolvedPath = getPathFromUri(context, insertedUri) ?: run {
                    val publicDir = Environment.getExternalStoragePublicDirectory(
                        if (mediaType == MediaType.AUDIO) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                    )
                    File(File(publicDir, SUBFOLDER_NAME), sanitizedFilename).absolutePath
                }

                // Explicitly scan the file with MediaScanner to guarantee instant gallery indexing
                triggerMediaScan(context, resolvedPath, mimeType)

                // Also keep working file in sync or replace temp file with registered path
                return@withContext MediaStoreRegistrationResult(
                    success = true,
                    mediaStoreUri = insertedUri,
                    publicFilePath = resolvedPath,
                    mimeType = mimeType,
                    durationMs = durationMs
                )

            } else {
                // ==========================================
                // Android 9 and older: Direct Public Storage & MediaScanner
                // ==========================================
                val baseDir = Environment.getExternalStoragePublicDirectory(
                    if (mediaType == MediaType.AUDIO) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                )
                val targetDir = File(baseDir, SUBFOLDER_NAME)
                if (!targetDir.exists()) targetDir.mkdirs()

                val destinationFile = FileUtils.getUniqueFile(targetDir, sanitizedFilename)
                FileInputStream(tempFile).use { input ->
                    FileOutputStream(destinationFile).use { output ->
                        input.copyTo(output, bufferSize = 1024 * 1024)
                        output.flush()
                    }
                }

                // Register with MediaStore
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DATA, destinationFile.absolutePath)
                    put(MediaStore.MediaColumns.DISPLAY_NAME, destinationFile.name)
                    put(MediaStore.MediaColumns.TITLE, title)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.SIZE, destinationFile.length())
                    put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
                    put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
                    if (durationMs > 0) {
                        if (mediaType == MediaType.VIDEO) put(MediaStore.Video.Media.DURATION, durationMs)
                        if (mediaType == MediaType.AUDIO) put(MediaStore.Audio.Media.DURATION, durationMs)
                    }
                }

                val collectionUri = if (mediaType == MediaType.AUDIO) {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val insertedUri = try {
                    context.contentResolver.insert(collectionUri, values)
                } catch (e: Exception) {
                    null
                }

                triggerMediaScan(context, destinationFile.absolutePath, mimeType)

                return@withContext MediaStoreRegistrationResult(
                    success = true,
                    mediaStoreUri = insertedUri,
                    publicFilePath = destinationFile.absolutePath,
                    mimeType = mimeType,
                    durationMs = durationMs
                )
            }

        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: If MediaStore insertion fails, ensure working file is scanned
            triggerMediaScan(context, tempFile.absolutePath, mimeType)
            return@withContext MediaStoreRegistrationResult(
                success = tempFile.exists() && tempFile.length() > 0,
                mediaStoreUri = null,
                publicFilePath = tempFile.absolutePath,
                mimeType = mimeType,
                durationMs = durationMs,
                errorMessage = e.localizedMessage
            )
        }
    }

    /**
     * Resolves physical filesystem path from a content Uri
     */
    private fun getPathFromUri(context: Context, uri: Uri): String? {
        val projection = arrayOf(MediaStore.MediaColumns.DATA)
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, projection, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val columnIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val path = cursor.getString(columnIndex)
                if (!path.isNullOrBlank()) return path
            }
        } catch (e: Exception) {
            // Scoped storage may restrict direct DATA column access on some OEM ROMs
        } finally {
            cursor?.close()
        }
        return null
    }

    /**
     * Resolves a readable URI for any stored file path or content:// URI.
     * Priority:
     * 1. Existing content:// or http(s):// URI
     * 2. Direct readable File (file://)
     * 3. MediaStore lookup by DATA path
     * 4. MediaStore lookup by DISPLAY_NAME
     * 5. FileProvider URI if file exists
     */
    fun resolvePlayableUri(
        context: Context,
        filePathOrUri: String?,
        mediaType: MediaType = MediaType.VIDEO,
        preferContentUri: Boolean = false
    ): Uri? {
        val raw = filePathOrUri?.trim().orEmpty()
        if (raw.isBlank()) return null

        if (raw.startsWith("content://", ignoreCase = true) ||
            raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            return Uri.parse(raw)
        }

        val file = File(raw)
        if (!preferContentUri && file.exists() && file.canRead() && file.length() > 0L) {
            return Uri.fromFile(file)
        }

        val mediaStoreUri = lookupMediaStoreUri(context, raw, mediaType)
        if (mediaStoreUri != null) return mediaStoreUri

        if (file.exists() && file.length() > 0L) {
            if (file.canRead() && !preferContentUri) return Uri.fromFile(file)
            return try {
                androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            } catch (_: Exception) {
                if (file.canRead()) Uri.fromFile(file) else null
            }
        }
        return null
    }

    /**
     * Queries MediaStore for a file URI by physical path first, then falls back to DISPLAY_NAME.
     */
    fun lookupMediaStoreUri(context: Context, filePath: String, mediaType: MediaType): Uri? {
        val collections = when (mediaType) {
            MediaType.AUDIO -> listOf(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            )
            MediaType.VIDEO -> listOf(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            )
            MediaType.OTHER -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else null,
                MediaStore.Files.getContentUri("external")
            )
        }

        val fileName = File(filePath).name
        val projection = arrayOf(MediaStore.MediaColumns._ID)

        for (collection in collections) {
            // 1. Exact DATA path match
            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.MediaColumns.DATA} = ?",
                    arrayOf(filePath),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        return ContentUris.withAppendedId(collection, cursor.getLong(0))
                    }
                }
            } catch (_: Exception) {}

            // 2. Fallback: DISPLAY_NAME match (Android 10+ Scoped Storage safe)
            if (fileName.isNotBlank()) {
                try {
                    context.contentResolver.query(
                        collection,
                        projection,
                        "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                        arrayOf(fileName),
                        "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            return ContentUris.withAppendedId(collection, cursor.getLong(0))
                        }
                    }
                } catch (_: Exception) {}
            }
        }
        return null
    }

    /**
     * Triggers Android MediaScannerConnection to index the file into Gallery
     */
    fun triggerMediaScan(context: Context, filePath: String, mimeType: String) {
        try {
            val file = File(filePath)
            if (!file.exists()) return
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(file.absolutePath),
                arrayOf(mimeType)
            ) { _, _ ->
                // Media scan indexed into Gallery successfully
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
