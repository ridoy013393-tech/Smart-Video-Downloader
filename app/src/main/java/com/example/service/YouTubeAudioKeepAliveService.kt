package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

/**
 * Full MediaSession + mediaPlayback foreground service for YouTube Audio Mode.
 * Displays rich lock-screen & notification-shade media controls with artwork,
 * Previous, Play/Pause, Next, and Close actions — working even when the screen is off.
 */
class YouTubeAudioKeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var mediaSession: MediaSession? = null
    private var artworkJob: Job? = null

    private var currentTitle: String = "YouTube Audio"
    private var currentAuthor: String = "Background Audio"
    private var currentThumbnailUrl: String = ""
    private var currentArtwork: Bitmap? = null
    private var currentIsPlaying: Boolean = true
    private var currentDurationMs: Long = 0L
    private var currentPositionMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        initMediaSession()
        acquireLocks()
    }

    private fun initMediaSession() {
        try {
            mediaSession = MediaSession(this, "YouTubeAudioSession").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() {
                        if (!currentIsPlaying) {
                            controlListener?.onTogglePlayPause()
                        }
                    }

                    override fun onPause() {
                        if (currentIsPlaying) {
                            controlListener?.onTogglePlayPause()
                        }
                    }

                    override fun onSkipToNext() {
                        controlListener?.onNext()
                    }

                    override fun onSkipToPrevious() {
                        controlListener?.onPrevious()
                    }

                    override fun onStop() {
                        isAudioModePreferred = false
                        controlListener?.onClose()
                        stopSelf()
                    }
                })
                isActive = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize MediaSession: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                controlListener?.onTogglePlayPause()
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                controlListener?.onNext()
                return START_NOT_STICKY
            }
            ACTION_PREV -> {
                controlListener?.onPrevious()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                isAudioModePreferred = false
                controlListener?.onClose()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: currentTitle
        val author = intent?.getStringExtra(EXTRA_AUTHOR)?.takeIf { it.isNotBlank() } ?: currentAuthor
        val thumbUrl = intent?.getStringExtra(EXTRA_THUMB_URL).orEmpty()
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, currentIsPlaying) ?: currentIsPlaying
        val durationMs = intent?.getLongExtra(EXTRA_DURATION_MS, currentDurationMs) ?: currentDurationMs
        val positionMs = intent?.getLongExtra(EXTRA_POSITION_MS, currentPositionMs) ?: currentPositionMs

        val thumbChanged = thumbUrl.isNotBlank() && thumbUrl != currentThumbnailUrl
        currentTitle = title
        currentAuthor = author
        currentIsPlaying = isPlaying
        currentDurationMs = durationMs.coerceAtLeast(0L)
        currentPositionMs = positionMs.coerceAtLeast(0L)
        if (thumbChanged) {
            currentThumbnailUrl = thumbUrl
            currentArtwork = null
            loadArtworkAsync(thumbUrl)
        }

        if (isPlaying) {
            acquireLocks()
        } else {
            releaseWifiLockOnly()
        }

        updateMediaSessionState()
        val notification = buildMediaNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start foreground YouTube audio service: ${e.message}")
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun loadArtworkAsync(urlStr: String) {
        artworkJob?.cancel()
        artworkJob = serviceScope.launch {
            val bmp = runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    doInput = true
                }
                conn.inputStream.use { input -> BitmapFactory.decodeStream(input) }
            }.getOrNull()

            if (bmp != null && urlStr == currentThumbnailUrl) {
                currentArtwork = bmp
                updateMediaSessionState()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(NOTIFICATION_ID, buildMediaNotification())
            }
        }
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        try {
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_STOP

            val state = PlaybackState.Builder()
                .setActions(actions)
                .setState(
                    if (currentIsPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    currentPositionMs,
                    if (currentIsPlaying) 1.0f else 0.0f
                )
                .build()
            session.setPlaybackState(state)

            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, currentAuthor)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, currentTitle)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, currentAuthor)

            if (currentDurationMs > 0L) {
                metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, currentDurationMs)
            }
            currentArtwork?.let { bmp ->
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
            }
            session.setMetadata(metaBuilder.build())
            session.isActive = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update MediaSession state: ${e.message}")
        }
    }

    private fun buildMediaNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            3001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = servicePendingIntent(3004, ACTION_PREV)
        val togglePending = servicePendingIntent(3002, ACTION_TOGGLE_PLAY_PAUSE)
        val nextPending = servicePendingIntent(3005, ACTION_NEXT)
        val stopPending = servicePendingIntent(3003, ACTION_STOP)

        val toggleLabel = if (currentIsPlaying) "Pause" else "Play"
        val toggleIcon = if (currentIsPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(currentTitle)
            .setContentText(currentAuthor)
            .setSubText(if (currentIsPlaying) "Audio Mode" else "Paused")
            .setContentIntent(openPending)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOngoing(currentIsPlaying)
            .setOnlyAlertOnce(true)
            .setStyle(mediaStyle)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", prevPending).build())
            .addAction(Notification.Action.Builder(toggleIcon, toggleLabel, togglePending).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", nextPending).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Close", stopPending).build())

        currentArtwork?.let { bmp ->
            builder.setLargeIcon(bmp)
        }

        return builder.build()
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, YouTubeAudioKeepAliveService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        artworkJob?.cancel()
        serviceScope.cancel()
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {
        }
        mediaSession = null
        releaseLocks()
        super.onDestroy()
    }

    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "SmartVideoDownloader::YouTubeAudioWakeLock"
                )?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "WakeLock acquire failed: ${e.message}")
        }

        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "SmartVideoDownloader::YouTubeAudioWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "WifiLock acquire failed: ${e.message}")
        }
    }

    private fun releaseWifiLockOnly() {
        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {
        }
    }

    private fun releaseLocks() {
        releaseWifiLockOnly()
        wifiLock = null
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Background Audio Player",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Lock-screen & shade media controls for YouTube Audio Mode"
                    setShowBadge(false)
                    setSound(null, null)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    interface ControlListener {
        fun onTogglePlayPause()
        fun onNext() {}
        fun onPrevious() {}
        fun onClose()
    }

    companion object {
        private const val TAG = "YtAudioKeepAlive"
        private const val CHANNEL_ID = "yt_audio_media_channel"
        private const val NOTIFICATION_ID = 7081

        private const val ACTION_START_OR_UPDATE = "com.example.action.YT_AUDIO_UPDATE"
        private const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.YT_AUDIO_TOGGLE"
        private const val ACTION_NEXT = "com.example.action.YT_AUDIO_NEXT"
        private const val ACTION_PREV = "com.example.action.YT_AUDIO_PREV"
        private const val ACTION_STOP = "com.example.action.YT_AUDIO_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_AUTHOR = "extra_author"
        private const val EXTRA_THUMB_URL = "extra_thumb_url"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_DURATION_MS = "extra_duration_ms"
        private const val EXTRA_POSITION_MS = "extra_position_ms"

        @Volatile
        var controlListener: ControlListener? = null

        @Volatile
        var isAudioModePreferred: Boolean = false

        fun startOrUpdate(
            context: Context,
            title: String,
            author: String,
            isPlaying: Boolean,
            thumbnailUrl: String = "",
            durationMs: Long = 0L,
            positionMs: Long = 0L
        ) {
            isAudioModePreferred = true
            val intent = Intent(context, YouTubeAudioKeepAliveService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_AUTHOR, author)
                putExtra(EXTRA_THUMB_URL, thumbnailUrl)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_DURATION_MS, durationMs)
                putExtra(EXTRA_POSITION_MS, positionMs)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to start/update keep-alive service: ${e.message}")
            }
        }

        fun stop(context: Context) {
            isAudioModePreferred = false
            try {
                context.stopService(Intent(context, YouTubeAudioKeepAliveService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
