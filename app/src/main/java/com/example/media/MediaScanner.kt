package com.example.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Scans device storage using Android MediaStore and app's internal download directories
 * to index all available Audio and Video files automatically.
 */
object MediaScanner {

    suspend fun scanDeviceMedia(context: Context): Pair<List<MediaTrack>, List<MediaTrack>> = withContext(Dispatchers.IO) {
        val audioList = mutableListOf<MediaTrack>()
        val videoList = mutableListOf<MediaTrack>()

        // 1. Scan device Audio via MediaStore
        try {
            val audioUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val audioProjection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATE_ADDED
            )

            context.contentResolver.query(
                audioUri,
                audioProjection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 1000 OR ${MediaStore.Audio.Media.SIZE} > 4096",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Audio Track"
                    val artist = cursor.getString(artistCol) ?: "Unknown Artist"
                    val album = cursor.getString(albumCol) ?: "Music"
                    val duration = cursor.getLong(durCol)
                    val dataPath = cursor.getString(dataCol)
                    val size = cursor.getLong(sizeCol)
                    val dateAdded = cursor.getLong(dateCol) * 1000

                    val contentUri = ContentUris.withAppendedId(audioUri, id)
                    val folder = dataPath?.let { File(it).parentFile?.name } ?: "Music"

                    audioList.add(
                        MediaTrack(
                            id = "audio_$id",
                            title = title,
                            artist = if (artist.contains("<unknown>", true)) "Audio Track" else artist,
                            album = album,
                            mediaUri = contentUri,
                            filePath = dataPath,
                            durationMs = duration,
                            mediaType = MediaType.AUDIO,
                            folderName = folder,
                            sizeBytes = size,
                            dateAdded = dateAdded
                        )
                    )
                }
            }
        } catch (_: Exception) {}

        // 2. Scan device Video via MediaStore
        try {
            val videoUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val videoProjection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED
            )

            context.contentResolver.query(
                videoUri,
                videoProjection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Video File"
                    val duration = cursor.getLong(durCol)
                    val dataPath = cursor.getString(dataCol)
                    val size = cursor.getLong(sizeCol)
                    val dateAdded = cursor.getLong(dateCol) * 1000

                    val contentUri = ContentUris.withAppendedId(videoUri, id)
                    val folder = dataPath?.let { File(it).parentFile?.name } ?: "Videos"

                    videoList.add(
                        MediaTrack(
                            id = "video_$id",
                            title = title,
                            artist = folder,
                            album = "Videos",
                            mediaUri = contentUri,
                            filePath = dataPath,
                            durationMs = duration,
                            mediaType = MediaType.VIDEO,
                            folderName = folder,
                            sizeBytes = size,
                            dateAdded = dateAdded
                        )
                    )
                }
            }
        } catch (_: Exception) {}

        // 3. Scan app's internal downloads directory if not yet indexed
        try {
            val appDirs = listOfNotNull(
                context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
                context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES),
                context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC),
                File(context.filesDir, "downloads")
            )

            for (dir in appDirs) {
                if (!dir.exists() || !dir.isDirectory) continue
                dir.walkTopDown().maxDepth(3).forEach { file ->
                    val nameLower = file.name.lowercase()
                    val isTempFile = nameLower.startsWith("v_tmp_") ||
                        nameLower.startsWith("a_tmp_") ||
                        nameLower.startsWith("mux_tmp_") ||
                        nameLower.startsWith("transcoded_") ||
                        nameLower.endsWith(".part") ||
                        nameLower.endsWith(".tmp")
                    if (file.isFile && !isTempFile && file.length() > 1024) {
                        val path = file.absolutePath
                        val isVideo = path.endsWith(".mp4", true) || path.endsWith(".mkv", true) || path.endsWith(".webm", true) || path.endsWith(".m4v", true) || path.endsWith(".3gp", true)
                        val isAudio = path.endsWith(".mp3", true) || path.endsWith(".m4a", true) || path.endsWith(".aac", true) ||
                                path.endsWith(".wav", true) || path.endsWith(".ogg", true) || path.endsWith(".flac", true) || path.endsWith(".opus", true)

                        if (isVideo && videoList.none { it.filePath == path }) {
                            videoList.add(
                                MediaTrack(
                                    id = "local_vid_${file.name.hashCode()}",
                                    title = file.nameWithoutExtension,
                                    artist = dir.name,
                                    album = "Downloaded Videos",
                                    mediaUri = Uri.fromFile(file),
                                    filePath = path,
                                    durationMs = 0L,
                                    mediaType = MediaType.VIDEO,
                                    folderName = dir.name,
                                    sizeBytes = file.length(),
                                    dateAdded = file.lastModified()
                                )
                            )
                        } else if (isAudio && audioList.none { it.filePath == path }) {
                            audioList.add(
                                MediaTrack(
                                    id = "local_aud_${file.name.hashCode()}",
                                    title = file.nameWithoutExtension,
                                    artist = dir.name,
                                    album = "Downloaded Audio",
                                    mediaUri = Uri.fromFile(file),
                                    filePath = path,
                                    durationMs = 0L,
                                    mediaType = MediaType.AUDIO,
                                    folderName = dir.name,
                                    sizeBytes = file.length(),
                                    dateAdded = file.lastModified()
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        Pair(audioList, videoList)
    }
}
