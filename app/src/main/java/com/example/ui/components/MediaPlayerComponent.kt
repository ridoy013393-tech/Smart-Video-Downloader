package com.example.ui.components

import androidx.compose.runtime.Composable
import com.example.data.model.MediaType
import com.example.media.MediaTrack
import java.io.File

/**
 * Backward-compatible bridge for existing components that invoke FullscreenMediaPlayerDialog.
 * Routes directly to the new professional background-service-powered player.
 */
@Composable
fun FullscreenMediaPlayerDialog(
    mediaFile: File,
    title: String,
    mediaType: MediaType,
    onDismiss: () -> Unit,
    onShare: () -> Unit = {},
    onOpenExternal: () -> Unit = {}
) {
    val track = MediaTrack(
        id = "local_${mediaFile.name.hashCode()}",
        title = title,
        artist = "Downloads",
        album = if (mediaType == MediaType.AUDIO) "Audio Downloads" else "Video Downloads",
        mediaUri = android.net.Uri.fromFile(mediaFile),
        filePath = mediaFile.absolutePath,
        durationMs = 0L,
        mediaType = mediaType,
        folderName = "Downloads",
        sizeBytes = mediaFile.length(),
        dateAdded = mediaFile.lastModified()
    )

    if (mediaType == MediaType.AUDIO) {
        FullscreenAudioPlayerSheet(
            track = track,
            onDismiss = onDismiss
        )
    } else {
        FullscreenVideoPlayerDialog(
            track = track,
            onDismiss = onDismiss,
            onShare = onShare
        )
    }
}
