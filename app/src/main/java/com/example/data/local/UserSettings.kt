package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UserSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("smart_downloader_prefs", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(loadTheme())
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, false))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _autoDetectClipboard = MutableStateFlow(prefs.getBoolean(KEY_AUTO_CLIPBOARD, true))
    val autoDetectClipboard: StateFlow<Boolean> = _autoDetectClipboard.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _hapticFeedbackEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true))
    val hapticFeedbackEnabled: StateFlow<Boolean> = _hapticFeedbackEnabled.asStateFlow()

    private val _autoRetryOnNetwork = MutableStateFlow(prefs.getBoolean(KEY_AUTO_RETRY_NETWORK, true))
    val autoRetryOnNetwork: StateFlow<Boolean> = _autoRetryOnNetwork.asStateFlow()

    private val _autoStartDownload = MutableStateFlow(prefs.getBoolean(KEY_AUTO_START, false))
    val autoStartDownload: StateFlow<Boolean> = _autoStartDownload.asStateFlow()

    private val _language = MutableStateFlow(prefs.getString(KEY_LANGUAGE, "en") ?: "en")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _maxConcurrentDownloads = MutableStateFlow(prefs.getInt(KEY_MAX_CONCURRENT, 3))
    val maxConcurrentDownloads: StateFlow<Int> = _maxConcurrentDownloads.asStateFlow()

    private val _downloadAcceleration = MutableStateFlow(prefs.getBoolean(KEY_ACCELERATION, true))
    val downloadAcceleration: StateFlow<Boolean> = _downloadAcceleration.asStateFlow()

    private val _bufferSizeKb = MutableStateFlow(prefs.getInt(KEY_BUFFER_SIZE, 512))
    val bufferSizeKb: StateFlow<Int> = _bufferSizeKb.asStateFlow()

    private val _autoScanMedia = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SCAN_MEDIA, true))
    val autoScanMedia: StateFlow<Boolean> = _autoScanMedia.asStateFlow()

    private val _defaultVideoQuality = MutableStateFlow(prefs.getString(KEY_DEFAULT_VIDEO_QUALITY, "1080p (Full HD)") ?: "1080p (Full HD)")
    val defaultVideoQuality: StateFlow<String> = _defaultVideoQuality.asStateFlow()

    private val _defaultAudioQuality = MutableStateFlow(prefs.getString(KEY_DEFAULT_AUDIO_QUALITY, "320 kbps (High)") ?: "320 kbps (High)")
    val defaultAudioQuality: StateFlow<String> = _defaultAudioQuality.asStateFlow()

    private val _defaultDownloadFormat = MutableStateFlow(prefs.getString(KEY_DEFAULT_DOWNLOAD_FORMAT, "Video (MP4)") ?: "Video (MP4)")
    val defaultDownloadFormat: StateFlow<String> = _defaultDownloadFormat.asStateFlow()

    private val _backgroundPlayback = MutableStateFlow(prefs.getBoolean(KEY_BG_PLAYBACK, true))
    val backgroundPlayback: StateFlow<Boolean> = _backgroundPlayback.asStateFlow()

    private val _screenOffPlayback = MutableStateFlow(prefs.getBoolean(KEY_SCREEN_OFF_PLAYBACK, true))
    val screenOffPlayback: StateFlow<Boolean> = _screenOffPlayback.asStateFlow()

    private val _lockScreenControls = MutableStateFlow(prefs.getBoolean(KEY_LOCKSCREEN_CONTROLS, true))
    val lockScreenControls: StateFlow<Boolean> = _lockScreenControls.asStateFlow()

    private val _notificationControls = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATION_CONTROLS, true))
    val notificationControls: StateFlow<Boolean> = _notificationControls.asStateFlow()

    private val _gestureControls = MutableStateFlow(prefs.getBoolean(KEY_GESTURE_CONTROLS, true))
    val gestureControls: StateFlow<Boolean> = _gestureControls.asStateFlow()

    private val _pipEnabled = MutableStateFlow(prefs.getBoolean(KEY_PIP_ENABLED, true))
    val pipEnabled: StateFlow<Boolean> = _pipEnabled.asStateFlow()

    private val _defaultPlaybackSpeed = MutableStateFlow(prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f))
    val defaultPlaybackSpeed: StateFlow<Float> = _defaultPlaybackSpeed.asStateFlow()

    private val _resumePlaybackOnLaunch = MutableStateFlow(prefs.getBoolean(KEY_RESUME_PLAYBACK, true))
    val resumePlaybackOnLaunch: StateFlow<Boolean> = _resumePlaybackOnLaunch.asStateFlow()

    private val _allowMobileData = MutableStateFlow(prefs.getBoolean(KEY_ALLOW_MOBILE_DATA, true))
    val allowMobileData: StateFlow<Boolean> = _allowMobileData.asStateFlow()

    private val _volumeGestureEnabled = MutableStateFlow(prefs.getBoolean(KEY_VOLUME_GESTURE, true))
    val volumeGestureEnabled: StateFlow<Boolean> = _volumeGestureEnabled.asStateFlow()

    private val _autoSubtitles = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SUBTITLES, true))
    val autoSubtitles: StateFlow<Boolean> = _autoSubtitles.asStateFlow()

    private val _defaultAudioTrack = MutableStateFlow(prefs.getString(KEY_DEFAULT_AUDIO_TRACK, "Original (Default)") ?: "Original (Default)")
    val defaultAudioTrack: StateFlow<String> = _defaultAudioTrack.asStateFlow()

    private val _repeatModePref = MutableStateFlow(prefs.getString(KEY_REPEAT_MODE_PREF, "Off") ?: "Off")
    val repeatModePref: StateFlow<String> = _repeatModePref.asStateFlow()

    private val _shuffleModePref = MutableStateFlow(prefs.getBoolean(KEY_SHUFFLE_MODE_PREF, false))
    val shuffleModePref: StateFlow<Boolean> = _shuffleModePref.asStateFlow()

    private val _defaultSleepTimerMinutes = MutableStateFlow(prefs.getInt(KEY_DEFAULT_SLEEP_TIMER, 0))
    val defaultSleepTimerMinutes: StateFlow<Int> = _defaultSleepTimerMinutes.asStateFlow()

    // Telegram Bot Integration Preferences
    private val _telegramBotToken = MutableStateFlow(
        prefs.getString(KEY_TELEGRAM_BOT_TOKEN, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_TELEGRAM_BOT_TOKEN
    )
    val telegramBotToken: StateFlow<String> = _telegramBotToken.asStateFlow()

    private val _telegramChatId = MutableStateFlow(
        prefs.getString(KEY_TELEGRAM_CHAT_ID, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_TELEGRAM_CHAT_ID
    )
    val telegramChatId: StateFlow<String> = _telegramChatId.asStateFlow()

    private val _telegramBotEnabled = MutableStateFlow(prefs.getBoolean(KEY_TELEGRAM_BOT_ENABLED, true))
    val telegramBotEnabled: StateFlow<Boolean> = _telegramBotEnabled.asStateFlow()

    private val _telegramSendVideoBack = MutableStateFlow(prefs.getBoolean(KEY_TELEGRAM_SEND_VIDEO_BACK, true))
    val telegramSendVideoBack: StateFlow<Boolean> = _telegramSendVideoBack.asStateFlow()

    private val _telegramRunInBackground = MutableStateFlow(prefs.getBoolean(KEY_TELEGRAM_RUN_BACKGROUND, true))
    val telegramRunInBackground: StateFlow<Boolean> = _telegramRunInBackground.asStateFlow()

    private val _telegramAutoDownload = MutableStateFlow(prefs.getBoolean(KEY_TELEGRAM_AUTO_DOWNLOAD, false))
    val telegramAutoDownload: StateFlow<Boolean> = _telegramAutoDownload.asStateFlow()

    private val _telegramDefaultQuality = MutableStateFlow(prefs.getString(KEY_TELEGRAM_DEFAULT_QUALITY, "Best Available (HD)") ?: "Best Available (HD)")
    val telegramDefaultQuality: StateFlow<String> = _telegramDefaultQuality.asStateFlow()

    private val _telegramAudioOnlyMode = MutableStateFlow(prefs.getBoolean(KEY_TELEGRAM_AUDIO_ONLY_MODE, false))
    val telegramAudioOnlyMode: StateFlow<Boolean> = _telegramAudioOnlyMode.asStateFlow()

    private val _showTelegramInNav = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TELEGRAM_IN_NAV, false))
    val showTelegramInNav: StateFlow<Boolean> = _showTelegramInNav.asStateFlow()

    private fun loadTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, AppTheme.SYSTEM.name) ?: AppTheme.SYSTEM.name
        return try {
            AppTheme.valueOf(name)
        } catch (e: Exception) {
            AppTheme.SYSTEM
        }
    }

    fun setTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _theme.value = theme
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _wifiOnly.value = enabled
    }

    fun setAutoDetectClipboard(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CLIPBOARD, enabled).apply()
        _autoDetectClipboard.value = enabled
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _notificationsEnabled.value = enabled
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, enabled).apply()
        _hapticFeedbackEnabled.value = enabled
    }

    fun setAutoRetryOnNetwork(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RETRY_NETWORK, enabled).apply()
        _autoRetryOnNetwork.value = enabled
    }

    fun setAutoStartDownload(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START, enabled).apply()
        _autoStartDownload.value = enabled
    }

    fun setLanguage(lang: String) {
        prefs.edit().putString(KEY_LANGUAGE, lang).apply()
        _language.value = lang
    }

    fun setMaxConcurrentDownloads(count: Int) {
        prefs.edit().putInt(KEY_MAX_CONCURRENT, count.coerceIn(1, 6)).apply()
        _maxConcurrentDownloads.value = count.coerceIn(1, 6)
    }

    fun setDownloadAcceleration(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACCELERATION, enabled).apply()
        _downloadAcceleration.value = enabled
    }

    fun setBufferSizeKb(sizeKb: Int) {
        prefs.edit().putInt(KEY_BUFFER_SIZE, sizeKb.coerceIn(128, 1024)).apply()
        _bufferSizeKb.value = sizeKb.coerceIn(128, 1024)
    }

    fun setAutoScanMedia(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SCAN_MEDIA, enabled).apply()
        _autoScanMedia.value = enabled
    }

    fun setDefaultVideoQuality(quality: String) {
        prefs.edit().putString(KEY_DEFAULT_VIDEO_QUALITY, quality).apply()
        _defaultVideoQuality.value = quality
    }

    fun setDefaultAudioQuality(quality: String) {
        prefs.edit().putString(KEY_DEFAULT_AUDIO_QUALITY, quality).apply()
        _defaultAudioQuality.value = quality
    }

    fun setDefaultDownloadFormat(format: String) {
        prefs.edit().putString(KEY_DEFAULT_DOWNLOAD_FORMAT, format).apply()
        _defaultDownloadFormat.value = format
    }

    fun setBackgroundPlayback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_PLAYBACK, enabled).apply()
        _backgroundPlayback.value = enabled
    }

    fun setScreenOffPlayback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_OFF_PLAYBACK, enabled).apply()
        _screenOffPlayback.value = enabled
    }

    fun setLockScreenControls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCKSCREEN_CONTROLS, enabled).apply()
        _lockScreenControls.value = enabled
    }

    fun setNotificationControls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATION_CONTROLS, enabled).apply()
        _notificationControls.value = enabled
    }

    fun setGestureControls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GESTURE_CONTROLS, enabled).apply()
        _gestureControls.value = enabled
    }

    fun setPipEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PIP_ENABLED, enabled).apply()
        _pipEnabled.value = enabled
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, speed).apply()
        _defaultPlaybackSpeed.value = speed
    }

    fun setResumePlaybackOnLaunch(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RESUME_PLAYBACK, enabled).apply()
        _resumePlaybackOnLaunch.value = enabled
    }

    fun setAllowMobileData(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_MOBILE_DATA, enabled).apply()
        _allowMobileData.value = enabled
    }

    fun setVolumeGestureEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLUME_GESTURE, enabled).apply()
        _volumeGestureEnabled.value = enabled
    }

    fun setAutoSubtitles(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SUBTITLES, enabled).apply()
        _autoSubtitles.value = enabled
    }

    fun setDefaultAudioTrack(track: String) {
        prefs.edit().putString(KEY_DEFAULT_AUDIO_TRACK, track).apply()
        _defaultAudioTrack.value = track
    }

    fun setRepeatModePref(mode: String) {
        prefs.edit().putString(KEY_REPEAT_MODE_PREF, mode).apply()
        _repeatModePref.value = mode
    }

    fun setShuffleModePref(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHUFFLE_MODE_PREF, enabled).apply()
        _shuffleModePref.value = enabled
    }

    fun setDefaultSleepTimerMinutes(mins: Int) {
        prefs.edit().putInt(KEY_DEFAULT_SLEEP_TIMER, mins).apply()
        _defaultSleepTimerMinutes.value = mins
    }

    fun setTelegramBotToken(token: String) {
        prefs.edit().putString(KEY_TELEGRAM_BOT_TOKEN, token).apply()
        _telegramBotToken.value = token
    }

    fun setTelegramChatId(chatId: String) {
        prefs.edit().putString(KEY_TELEGRAM_CHAT_ID, chatId).apply()
        _telegramChatId.value = chatId
    }

    fun setTelegramBotEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_BOT_ENABLED, enabled).apply()
        _telegramBotEnabled.value = enabled
    }

    fun setTelegramSendVideoBack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_SEND_VIDEO_BACK, enabled).apply()
        _telegramSendVideoBack.value = enabled
    }

    fun setTelegramRunInBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_RUN_BACKGROUND, enabled).apply()
        _telegramRunInBackground.value = enabled
    }

    fun setTelegramAutoDownload(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_AUTO_DOWNLOAD, enabled).apply()
        _telegramAutoDownload.value = enabled
    }

    fun setTelegramDefaultQuality(quality: String) {
        prefs.edit().putString(KEY_TELEGRAM_DEFAULT_QUALITY, quality).apply()
        _telegramDefaultQuality.value = quality
    }

    fun setTelegramAudioOnlyMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_AUDIO_ONLY_MODE, enabled).apply()
        _telegramAudioOnlyMode.value = enabled
    }

    fun resetTelegramToDefaults() {
        setTelegramBotToken(DEFAULT_TELEGRAM_BOT_TOKEN)
        setTelegramChatId(DEFAULT_TELEGRAM_CHAT_ID)
        setTelegramBotEnabled(true)
        setTelegramSendVideoBack(true)
        setTelegramRunInBackground(true)
        setTelegramAutoDownload(false)
        setTelegramDefaultQuality("Best Available (HD)")
        setTelegramAudioOnlyMode(false)
    }

    fun setShowTelegramInNav(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_TELEGRAM_IN_NAV, show).apply()
        _showTelegramInNav.value = show
    }

    fun getTelegramLastUpdateOffset(): Long = prefs.getLong(KEY_TELEGRAM_LAST_OFFSET, 0L)

    fun setTelegramLastUpdateOffset(offset: Long) {
        prefs.edit().putLong(KEY_TELEGRAM_LAST_OFFSET, offset).apply()
    }

    fun saveVideoPlaybackPosition(key: String, positionMs: Long) {
        if (key.isNotBlank()) {
            prefs.edit().putLong("vid_pos_${key.hashCode()}", positionMs).apply()
        }
    }

    fun getVideoPlaybackPosition(key: String): Long {
        return if (key.isNotBlank()) {
            prefs.getLong("vid_pos_${key.hashCode()}", 0L)
        } else 0L
    }

    companion object {
        private const val KEY_THEME = "app_theme"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_AUTO_CLIPBOARD = "auto_clipboard"
        private const val KEY_NOTIFICATIONS = "notifications"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback_enabled"
        private const val KEY_AUTO_RETRY_NETWORK = "auto_retry_network"
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_MAX_CONCURRENT = "max_concurrent_downloads"
        private const val KEY_ACCELERATION = "download_acceleration"
        private const val KEY_BUFFER_SIZE = "chunk_buffer_size_kb"
        private const val KEY_AUTO_SCAN_MEDIA = "auto_scan_media"
        private const val KEY_DEFAULT_VIDEO_QUALITY = "default_video_quality"
        private const val KEY_DEFAULT_AUDIO_QUALITY = "default_audio_quality"
        private const val KEY_DEFAULT_DOWNLOAD_FORMAT = "default_download_format"
        private const val KEY_BG_PLAYBACK = "background_playback_enabled"
        private const val KEY_SCREEN_OFF_PLAYBACK = "screen_off_playback_enabled"
        private const val KEY_LOCKSCREEN_CONTROLS = "lock_screen_controls_enabled"
        private const val KEY_NOTIFICATION_CONTROLS = "notification_controls_enabled"
        private const val KEY_GESTURE_CONTROLS = "gesture_controls_enabled"
        private const val KEY_PIP_ENABLED = "pip_enabled"
        private const val KEY_PLAYBACK_SPEED = "default_playback_speed"
        private const val KEY_RESUME_PLAYBACK = "resume_playback_on_launch"
        private const val KEY_ALLOW_MOBILE_DATA = "allow_mobile_data"
        private const val KEY_VOLUME_GESTURE = "volume_gesture_enabled"
        private const val KEY_AUTO_SUBTITLES = "auto_subtitles"
        private const val KEY_DEFAULT_AUDIO_TRACK = "default_audio_track"
        private const val KEY_REPEAT_MODE_PREF = "repeat_mode_pref"
        private const val KEY_SHUFFLE_MODE_PREF = "shuffle_mode_pref"
        private const val KEY_DEFAULT_SLEEP_TIMER = "default_sleep_timer_minutes"

        const val DEFAULT_TELEGRAM_BOT_TOKEN = "8708449899:AAHw8uLbf6f6iDMQBHKAy8gL50p59KWgCws"
        const val DEFAULT_TELEGRAM_CHAT_ID = "6027251089"
        private const val KEY_TELEGRAM_BOT_TOKEN = "telegram_bot_token"
        private const val KEY_TELEGRAM_CHAT_ID = "telegram_chat_id"
        private const val KEY_TELEGRAM_BOT_ENABLED = "telegram_bot_enabled"
        private const val KEY_TELEGRAM_SEND_VIDEO_BACK = "telegram_send_video_back"
        private const val KEY_TELEGRAM_RUN_BACKGROUND = "telegram_run_background"
        private const val KEY_TELEGRAM_AUTO_DOWNLOAD = "telegram_auto_download"
        private const val KEY_TELEGRAM_DEFAULT_QUALITY = "telegram_default_quality"
        private const val KEY_TELEGRAM_AUDIO_ONLY_MODE = "telegram_audio_only_mode"
        private const val KEY_SHOW_TELEGRAM_IN_NAV = "show_telegram_in_nav"
        private const val KEY_TELEGRAM_LAST_OFFSET = "telegram_last_update_offset"
    }
}
