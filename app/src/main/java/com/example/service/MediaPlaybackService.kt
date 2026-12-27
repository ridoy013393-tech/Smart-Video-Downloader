package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.MainActivity
import com.example.R
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import com.example.data.model.MediaType
import com.example.media.AudioEffectsController
import com.example.media.MediaTrack
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SelectableMediaTrack(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean
)

data class StreamMetadata(
    val resolutionLabel: String = "",
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val fpsLabel: String? = null,
    val bitrateLabel: String? = null,
    val sampleRateLabel: String? = null,
    val audioChannels: Int = 0
)

/**
 * AndroidX Media3 MediaSessionService providing continuous background media playback.
 * Continues audio playback when:
 * - Screen is turned off / locked (WAKE_LOCK acquired)
 * - User navigates away or presses home button
 * - Video is running but screen is locked -> audio continues playing seamlessly
 * - Bluetooth / Headset controls (Play, Pause, Next, Prev, Headset unplug pause) are handled.
 */
@OptIn(UnstableApi::class)
class MediaPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var sleepTimerJob: Job? = null

    val audioEffectsController = AudioEffectsController()

    private var currentArtworkBitmap: Bitmap? = null

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                // When screen turns off:
                // If background playback is enabled, allow audio to continue playing
                val userSettings = com.example.SmartDownloaderApplication.instance.userSettings
                val track = _currentTrack.value
                if (track?.mediaType == MediaType.VIDEO && !userSettings.backgroundPlayback.value) {
                    pause()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        createNotificationChannel()

        val screenFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            screenFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SmartDownloader::MediaPlaybackWakeLock"
        )?.apply {
            setReferenceCounted(false)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 1_000,
                /* bufferForPlaybackAfterRebufferMs = */ 2_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            .setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(PlayerEventListener())
        this.exoPlayer = player

        audioEffectsController.initAudioEffects(player.audioSessionId)

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            1001,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .build()

        pendingTrackToPlay?.let { track ->
            playTrack(track, pendingPlaylistToPlay ?: listOf(track))
            pendingTrackToPlay = null
            pendingPlaylistToPlay = null
        }

        // Initial foreground notification to satisfy Android Service lifecycle
        updateNotification()

        // Continuous progress & A-B loop updater
        serviceScope.launch {
            while (isActive) {
                exoPlayer?.let { p ->
                    if (p.playbackState != Player.STATE_IDLE) {
                        val pos = p.currentPosition.coerceAtLeast(0L)
                        _currentPositionMs.value = pos
                        _durationMs.value = p.duration.coerceAtLeast(0L)
                        _bufferedPositionMs.value = p.bufferedPosition.coerceAtLeast(0L)

                        val loopA = _abLoopStartMs.value
                        val loopB = _abLoopEndMs.value
                        if (loopA != null && loopB != null && loopB > loopA + 500L && pos >= loopB) {
                            p.seekTo(loopA)
                            _currentPositionMs.value = loopA
                        }
                    }
                }
                delay(200)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> resume()
            ACTION_PAUSE -> pause()
            ACTION_PREVIOUS -> skipToPrevious()
            ACTION_NEXT -> skipToNext()
            ACTION_STOP -> stopPlayback()
        }
        updateNotification()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    fun getPlayer(): ExoPlayer? = exoPlayer

    fun updateNotification() {
        val session = mediaSession ?: return
        val track = _currentTrack.value
        val isPlaying = _isPlayingState.value

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prevIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_PREVIOUS },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, MediaPlaybackService::class.java).apply {
                action = if (isPlaying) ACTION_PAUSE else ACTION_PLAY
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val nextIntent = PendingIntent.getService(
            this,
            103,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            104,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val mediaStyle = MediaStyleNotificationHelper.MediaStyle(session)
            .setShowActionsInCompactView(0, 1, 2)

        val notificationTitle = track?.title?.ifBlank { "Media Player" } ?: "Media Player"
        val notificationArtist = track?.artist?.ifBlank { "Smart Downloader" } ?: "Smart Downloader"
        val subText = if (track?.mediaType == MediaType.AUDIO) "Hi-Res Audio" else "HD Video"

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setStyle(mediaStyle)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(notificationTitle)
            .setContentText(notificationArtist)
            .setSubText(subText)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(stopIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(false)
            .addAction(
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    "Previous",
                    prevIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (isPlaying) "Pause" else "Play",
                    playPauseIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_next,
                    "Next",
                    nextIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Close",
                    stopIntent
                ).build()
            )

        currentArtworkBitmap?.let {
            notificationBuilder.setLargeIcon(it)
        }

        val notification = notificationBuilder.build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            try {
                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                notificationManager?.notify(NOTIFICATION_ID, notification)
            } catch (_: Exception) {}
        }
    }

    private fun loadArtworkBitmap(uri: Uri?) {
        if (uri == null) {
            currentArtworkBitmap = null
            updateNotification()
            return
        }
        serviceScope.launch(Dispatchers.IO) {
            try {
                val bitmap = if (uri.scheme == "content" || uri.scheme == "file") {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOpts)
                    }
                    var sampleSize = 1
                    val targetSize = 512
                    while (boundsOpts.outWidth / sampleSize > targetSize * 2 || boundsOpts.outHeight / sampleSize > targetSize * 2) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    }
                } else null
                if (bitmap != null) {
                    currentArtworkBitmap = bitmap
                    withContext(Dispatchers.Main) {
                        updateNotification()
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun playTrack(track: MediaTrack, playlist: List<MediaTrack> = listOf(track)) {
        val player = exoPlayer ?: return
        _playlistState.value = playlist
        _currentTrack.value = track

        val items = playlist.map { t ->
            val metadata = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setAlbumTitle(t.album)
                .setArtworkUri(t.artworkUri)
                .build()

            MediaItem.Builder()
                .setMediaId(t.id)
                .setUri(t.mediaUri)
                .setMediaMetadata(metadata)
                .build()
        }

        val targetIndex = playlist.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        player.setMediaItems(items, targetIndex, 0L)

        // Ensure audio track is enabled and volume is at 100%
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .build()

        _isMuted.value = false
        player.volume = 1.0f

        // Ensure device media volume is not muted
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (currentVol == 0 && maxVol > 0) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * 0.6f).toInt(), 0)
                }
            }
        } catch (_: Exception) {}

        _abLoopStartMs.value = null
        _abLoopEndMs.value = null
        player.prepare()
        player.play()

        refreshTrackLists()
        loadArtworkBitmap(track.artworkUri)
        updateNotification()
    }

    fun pause() {
        exoPlayer?.pause()
        updateNotification()
    }

    fun resume() {
        exoPlayer?.play()
        updateNotification()
    }

    fun stopPlayback() {
        serviceScope.launch(Dispatchers.Main) {
            try {
                exoPlayer?.stop()
                exoPlayer?.clearMediaItems()
            } catch (_: Exception) {}
            _currentTrack.value = null
            _isPlayingState.value = false
            _isBufferingState.value = false
            _currentPositionMs.value = 0L
            _durationMs.value = 0L
            _playlistState.value = emptyList()
            currentArtworkBitmap = null
            try {
                if (wakeLock?.isHeld == true) wakeLock?.release()
            } catch (_: Exception) {}
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIFICATION_ID)
            } catch (_: Exception) {}
            stopSelf()
        }
    }

    fun seekTo(positionMs: Long) {
        val total = exoPlayer?.duration?.coerceAtLeast(0L) ?: 0L
        val target = if (total > 0L) positionMs.coerceIn(0L, total) else positionMs.coerceAtLeast(0L)
        _currentPositionMs.value = target
        exoPlayer?.seekTo(target)
    }

    fun seekForward(ms: Long = 10000L) {
        val current = exoPlayer?.currentPosition ?: 0L
        val total = exoPlayer?.duration ?: 0L
        val target = if (total > 0L) (current + ms).coerceAtMost(total) else (current + ms)
        _currentPositionMs.value = target
        exoPlayer?.seekTo(target)
    }

    fun seekBackward(ms: Long = 10000L) {
        val current = exoPlayer?.currentPosition ?: 0L
        val target = (current - ms).coerceAtLeast(0L)
        _currentPositionMs.value = target
        exoPlayer?.seekTo(target)
    }

    fun skipToNext() {
        if (exoPlayer?.hasNextMediaItem() == true) {
            exoPlayer?.seekToNextMediaItem()
        }
    }

    fun skipToPrevious() {
        if (exoPlayer?.hasPreviousMediaItem() == true) {
            exoPlayer?.seekToPreviousMediaItem()
        } else {
            exoPlayer?.seekTo(0L)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        exoPlayer?.playbackParameters = PlaybackParameters(speed)
    }

    fun setRepeatMode(mode: Int) {
        _repeatMode.value = mode
        exoPlayer?.repeatMode = mode
    }

    fun setShuffleMode(enabled: Boolean) {
        _shuffleMode.value = enabled
        exoPlayer?.shuffleModeEnabled = enabled
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _sleepTimerRemainingMinutes.value = minutes
        if (minutes <= 0) return

        sleepTimerJob = serviceScope.launch {
            var remaining = minutes
            while (remaining > 0 && isActive) {
                delay(60000)
                remaining--
                _sleepTimerRemainingMinutes.value = remaining
            }
            if (isActive) {
                pause()
                _sleepTimerRemainingMinutes.value = 0
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerRemainingMinutes.value = 0
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        exoPlayer?.volume = if (next) 0f else 1f
    }

    fun setMute(muted: Boolean) {
        _isMuted.value = muted
        exoPlayer?.volume = if (muted) 0f else 1f
    }

    fun setAbLoopStart(posMs: Long?) {
        _abLoopStartMs.value = posMs
        val end = _abLoopEndMs.value
        if (posMs != null && end != null && end <= posMs + 500L) {
            _abLoopEndMs.value = null
        }
    }

    fun setAbLoopEnd(posMs: Long?) {
        val start = _abLoopStartMs.value
        if (posMs != null && start != null && posMs > start + 500L) {
            _abLoopEndMs.value = posMs
        } else if (posMs == null) {
            _abLoopEndMs.value = null
        }
    }

    fun clearAbLoop() {
        _abLoopStartMs.value = null
        _abLoopEndMs.value = null
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        val player = exoPlayer ?: return
        _subtitlesEnabled.value = enabled
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
        refreshTrackLists()
    }

    fun selectSubtitleTrack(trackInfo: SelectableMediaTrack?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (trackInfo == null) {
            _subtitlesEnabled.value = false
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = player.currentTracks.groups.getOrNull(trackInfo.groupIndex)
            if (group != null && trackInfo.trackIndex in 0 until group.length) {
                _subtitlesEnabled.value = true
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackInfo.trackIndex))
            }
        }
        player.trackSelectionParameters = builder.build()
        refreshTrackLists()
    }

    fun selectAudioTrack(trackInfo: SelectableMediaTrack) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(trackInfo.groupIndex) ?: return
        if (trackInfo.trackIndex !in 0 until group.length) return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackInfo.trackIndex))
            .build()
        refreshTrackLists()
    }

    fun selectSubtitleLanguage(language: String?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (language == null) {
            _subtitlesEnabled.value = false
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            _subtitlesEnabled.value = true
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(language)
        }
        player.trackSelectionParameters = builder.build()
        refreshTrackLists()
    }

    fun selectAudioLanguage(language: String?) {
        val player = exoPlayer ?: return
        if (language != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setPreferredAudioLanguage(language)
                .build()
            refreshTrackLists()
        }
    }

    fun attachExternalSubtitle(subtitleUri: Uri) {
        val player = exoPlayer ?: return
        val currentTrk = _currentTrack.value ?: return
        val currentPos = player.currentPosition
        val wasPlaying = player.isPlaying
        val currentIndex = player.currentMediaItemIndex

        val uriStr = subtitleUri.toString().lowercase(java.util.Locale.ROOT)
        val mime = when {
            uriStr.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            uriStr.endsWith(".ass") || uriStr.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }

        val displayName = try {
            contentResolver.query(subtitleUri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) { null } ?: "External Subtitle"

        val subConfig = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
            .setMimeType(mime)
            .setLanguage("custom")
            .setLabel(displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val metadata = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(currentTrk.title)
            .setArtist(currentTrk.artist)
            .setAlbumTitle(currentTrk.album)
            .setArtworkUri(currentTrk.artworkUri)
            .build()

        val updatedItem = MediaItem.Builder()
            .setUri(currentTrk.mediaUri)
            .setMediaId(currentTrk.id)
            .setMediaMetadata(metadata)
            .setSubtitleConfigurations(listOf(subConfig))
            .build()

        if (currentIndex in 0 until player.mediaItemCount) {
            player.replaceMediaItem(currentIndex, updatedItem)
            player.seekTo(currentIndex, currentPos)
        } else {
            player.setMediaItem(updatedItem, currentPos)
        }
        player.prepare()
        _subtitlesEnabled.value = true
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        if (wasPlaying) player.play()
        refreshTrackLists()
    }

    fun refreshTrackLists() {
        val player = exoPlayer ?: return
        val tracks = player.currentTracks
        val audioList = mutableListOf<SelectableMediaTrack>()
        val subList = mutableListOf<SelectableMediaTrack>()

        tracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val format = group.getTrackFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        val langName = format.language?.let { code ->
                            try { java.util.Locale.forLanguageTag(code).getDisplayLanguage(java.util.Locale.ENGLISH).ifBlank { code } } catch (_: Exception) { code }
                        }
                        val label = format.label ?: langName ?: "Track ${audioList.size + 1}"
                        val ch = when {
                            format.channelCount >= 6 -> "5.1"
                            format.channelCount == 2 -> "Stereo"
                            format.channelCount == 1 -> "Mono"
                            else -> ""
                        }
                        val rate = if (format.sampleRate > 0) "${format.sampleRate / 1000} kHz" else ""
                        val detail = listOf(ch, rate).filter { it.isNotBlank() }.joinToString(" • ")
                        audioList.add(
                            SelectableMediaTrack(
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                label = label,
                                detail = detail.ifBlank { "Audio" },
                                isSelected = selected
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val langName = format.language?.let { code ->
                            if (code == "custom") null else {
                                try { java.util.Locale.forLanguageTag(code).getDisplayLanguage(java.util.Locale.ENGLISH).ifBlank { code } } catch (_: Exception) { code }
                            }
                        }
                        val label = format.label ?: langName ?: "Subtitle ${subList.size + 1}"
                        subList.add(
                            SelectableMediaTrack(
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                label = label,
                                detail = format.language?.uppercase() ?: "CC",
                                isSelected = selected && _subtitlesEnabled.value
                            )
                        )
                    }
                }
            }
        }

        _availableAudioTracks.value = audioList
        _availableSubtitleTracks.value = subList

        // Update technical stream telemetry
        val vFmt = player.videoFormat
        val aFmt = player.audioFormat
        val vCodec = vFmt?.sampleMimeType?.substringAfterLast("/")?.uppercase()?.replace("AVC", "H.264")?.replace("HEVC", "H.265")
        val aCodec = aFmt?.sampleMimeType?.substringAfterLast("/")?.uppercase()
        val fps = if (vFmt != null && vFmt.frameRate > 0f) String.format(java.util.Locale.US, "%.0f fps", vFmt.frameRate) else null
        val bitrateMbps = when {
            vFmt != null && vFmt.bitrate > 0 -> String.format(java.util.Locale.US, "%.1f Mbps", vFmt.bitrate / 1_000_000f)
            aFmt != null && aFmt.bitrate > 0 -> "${aFmt.bitrate / 1000} kbps"
            else -> null
        }
        val res = if (vFmt != null && vFmt.width > 0 && vFmt.height > 0) "${vFmt.width}×${vFmt.height}" else ""
        val sampleRateKhz = if (aFmt != null && aFmt.sampleRate > 0) String.format(java.util.Locale.US, "%.1f kHz", aFmt.sampleRate / 1000f) else null

        _streamMetadata.value = StreamMetadata(
            resolutionLabel = res,
            videoCodec = vCodec,
            audioCodec = aCodec,
            fpsLabel = fps,
            bitrateLabel = bitrateMbps,
            sampleRateLabel = sampleRateKhz,
            audioChannels = aFmt?.channelCount ?: 0
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.media_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.media_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private inner class PlayerEventListener : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlayingState.value = isPlaying
            if (isPlaying) {
                // Only acquire partial wakeLock for audio files.
                // Video playback will safely stop when screen turns off.
                if (_currentTrack.value?.mediaType == MediaType.AUDIO) {
                    try {
                        wakeLock?.acquire(10 * 60 * 1000L) // Safe partial wakelock for background audio
                    } catch (_: Exception) {}
                }
            } else {
                try {
                    if (wakeLock?.isHeld == true) wakeLock?.release()
                } catch (_: Exception) {}
            }
            updateNotification()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            if (id != null) {
                val found = _playlistState.value.find { it.id == id }
                if (found != null) {
                    _currentTrack.value = found
                    _abLoopStartMs.value = null
                    _abLoopEndMs.value = null
                    loadArtworkBitmap(found.artworkUri)
                }
            }
            refreshTrackLists()
            updateNotification()
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTrackLists()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _videoAspectRatio.value = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
            }
            refreshTrackLists()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBufferingState.value = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                _durationMs.value = exoPlayer?.duration?.coerceAtLeast(0L) ?: 0L
                refreshTrackLists()
            }
            updateNotification()
        }
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        serviceScope.cancel()
        instance = null
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {}
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {}
        audioEffectsController.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "media_playback_channel"
        const val NOTIFICATION_ID = 1002

        const val ACTION_PLAY = "com.example.action.MEDIA_PLAY"
        const val ACTION_PAUSE = "com.example.action.MEDIA_PAUSE"
        const val ACTION_PREVIOUS = "com.example.action.MEDIA_PREVIOUS"
        const val ACTION_NEXT = "com.example.action.MEDIA_NEXT"
        const val ACTION_STOP = "com.example.action.MEDIA_STOP"

        var instance: MediaPlaybackService? = null
            private set

        private val _currentTrack = MutableStateFlow<MediaTrack?>(null)
        val currentTrack = _currentTrack.asStateFlow()

        private val _isPlayingState = MutableStateFlow(false)
        val isPlayingState = _isPlayingState.asStateFlow()

        private val _isBufferingState = MutableStateFlow(false)
        val isBufferingState = _isBufferingState.asStateFlow()

        private val _currentPositionMs = MutableStateFlow(0L)
        val currentPositionMs = _currentPositionMs.asStateFlow()

        private val _durationMs = MutableStateFlow(0L)
        val durationMs = _durationMs.asStateFlow()

        private val _bufferedPositionMs = MutableStateFlow(0L)
        val bufferedPositionMs = _bufferedPositionMs.asStateFlow()

        private val _playlistState = MutableStateFlow<List<MediaTrack>>(emptyList())
        val playlistState = _playlistState.asStateFlow()

        private val _playbackSpeed = MutableStateFlow(1.0f)
        val playbackSpeed = _playbackSpeed.asStateFlow()

        private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
        val repeatMode = _repeatMode.asStateFlow()

        private val _shuffleMode = MutableStateFlow(false)
        val shuffleMode = _shuffleMode.asStateFlow()

        private val _sleepTimerRemainingMinutes = MutableStateFlow(0)
        val sleepTimerRemainingMinutes = _sleepTimerRemainingMinutes.asStateFlow()

        private val _isMuted = MutableStateFlow(false)
        val isMuted = _isMuted.asStateFlow()

        private val _subtitlesEnabled = MutableStateFlow(true)
        val subtitlesEnabled = _subtitlesEnabled.asStateFlow()

        private val _availableAudioTracks = MutableStateFlow<List<SelectableMediaTrack>>(emptyList())
        val availableAudioTracks = _availableAudioTracks.asStateFlow()

        private val _availableSubtitleTracks = MutableStateFlow<List<SelectableMediaTrack>>(emptyList())
        val availableSubtitleTracks = _availableSubtitleTracks.asStateFlow()

        private val _videoAspectRatio = MutableStateFlow(16f / 9f)
        val videoAspectRatio = _videoAspectRatio.asStateFlow()

        private val _streamMetadata = MutableStateFlow(StreamMetadata())
        val streamMetadata = _streamMetadata.asStateFlow()

        private val _abLoopStartMs = MutableStateFlow<Long?>(null)
        val abLoopStartMs = _abLoopStartMs.asStateFlow()

        private val _abLoopEndMs = MutableStateFlow<Long?>(null)
        val abLoopEndMs = _abLoopEndMs.asStateFlow()

        private var pendingTrackToPlay: MediaTrack? = null
        private var pendingPlaylistToPlay: List<MediaTrack>? = null

        fun startServiceAndPlay(context: Context, track: MediaTrack, playlist: List<MediaTrack> = listOf(track)) {
            val intent = Intent(context, MediaPlaybackService::class.java)
            if (instance != null) {
                instance?.playTrack(track, playlist)
            } else {
                pendingTrackToPlay = track
                pendingPlaylistToPlay = playlist
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                try {
                    context.startService(intent)
                } catch (_: Exception) {}
            }
        }

        fun stopPlaybackService(context: Context) {
            instance?.stopPlayback()
            _currentTrack.value = null
            _isPlayingState.value = false
            _isBufferingState.value = false
            _currentPositionMs.value = 0L
            _durationMs.value = 0L
            _playlistState.value = emptyList()
            try {
                context.stopService(Intent(context, MediaPlaybackService::class.java))
            } catch (_: Exception) {}
        }
    }
}
