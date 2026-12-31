package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppTheme
import com.example.data.remote.FeedVideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class CustomShortcut(
    val id: String,
    val label: String,
    val url: String,
    val colorHex: Long = 0xFF7C3AED
)

data class PrivateLinkItem(
    val id: String,
    val title: String,
    val url: String,
    val category: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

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

    private val _autoPlayNext = MutableStateFlow(prefs.getBoolean(KEY_AUTO_PLAY_NEXT, true))
    val autoPlayNext: StateFlow<Boolean> = _autoPlayNext.asStateFlow()

    private val _wifiStreamQuality = MutableStateFlow(prefs.getString(KEY_WIFI_STREAM_QUALITY, "auto") ?: "auto")
    val wifiStreamQuality: StateFlow<String> = _wifiStreamQuality.asStateFlow()

    private val _mobileStreamQuality = MutableStateFlow(prefs.getString(KEY_MOBILE_STREAM_QUALITY, "medium") ?: "medium")
    val mobileStreamQuality: StateFlow<String> = _mobileStreamQuality.asStateFlow()

    private val _watchHistory = MutableStateFlow(loadFeedItemList(KEY_WATCH_HISTORY))
    val watchHistory: StateFlow<List<FeedVideoItem>> = _watchHistory.asStateFlow()

    private val _favoriteVideos = MutableStateFlow(loadFeedItemList(KEY_FAVORITE_VIDEOS))
    val favoriteVideos: StateFlow<List<FeedVideoItem>> = _favoriteVideos.asStateFlow()

    private val _searchHistory = MutableStateFlow(loadStringList(KEY_SEARCH_HISTORY))
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _vaultPinHash = MutableStateFlow(prefs.getString(KEY_VAULT_PIN_HASH, "").orEmpty())
    val vaultPinHash: StateFlow<String> = _vaultPinHash.asStateFlow()

    private val _vaultedFilePaths = MutableStateFlow(loadStringSet(KEY_VAULTED_FILES))
    val vaultedFilePaths: StateFlow<Set<String>> = _vaultedFilePaths.asStateFlow()

    private val _customShortcuts = MutableStateFlow(loadCustomShortcuts())
    val customShortcuts: StateFlow<List<CustomShortcut>> = _customShortcuts.asStateFlow()

    private val _privateLinks = MutableStateFlow(loadPrivateLinks())
    val privateLinks: StateFlow<List<PrivateLinkItem>> = _privateLinks.asStateFlow()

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

    fun setAutoPlayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PLAY_NEXT, enabled).apply()
        _autoPlayNext.value = enabled
    }

    fun setWifiStreamQuality(qualityCode: String) {
        val clean = qualityCode.trim().ifBlank { "auto" }
        prefs.edit().putString(KEY_WIFI_STREAM_QUALITY, clean).apply()
        _wifiStreamQuality.value = clean
    }

    fun setMobileStreamQuality(qualityCode: String) {
        val clean = qualityCode.trim().ifBlank { "medium" }
        prefs.edit().putString(KEY_MOBILE_STREAM_QUALITY, clean).apply()
        _mobileStreamQuality.value = clean
    }

    fun recordWatchHistory(item: FeedVideoItem) {
        if (item.videoId.isBlank()) return
        val existing = _watchHistory.value
        val existingSame = existing.firstOrNull { it.videoId == item.videoId }
        val merged = if (existingSame != null) {
            item.copy(
                title = item.title.ifBlank { existingSame.title },
                author = item.author.ifBlank { existingSame.author },
                durationText = item.durationText.ifBlank { existingSame.durationText },
                viewCountText = item.viewCountText.ifBlank { existingSame.viewCountText },
                publishedText = item.publishedText.ifBlank { existingSame.publishedText },
                thumbnailUrl = item.thumbnailUrl.ifBlank { existingSame.thumbnailUrl },
                likeCountText = item.likeCountText.ifBlank { existingSame.likeCountText },
                commentCountText = item.commentCountText.ifBlank { existingSame.commentCountText },
                description = item.description.ifBlank { existingSame.description }
            )
        } else {
            item
        }
        val updated = (listOf(merged) + existing.filterNot { it.videoId == item.videoId })
            .take(MAX_WATCH_HISTORY)
        _watchHistory.value = updated
        saveFeedItemList(KEY_WATCH_HISTORY, updated)
    }

    fun removeWatchHistoryItem(videoId: String) {
        val updated = _watchHistory.value.filterNot { it.videoId == videoId }
        _watchHistory.value = updated
        saveFeedItemList(KEY_WATCH_HISTORY, updated)
    }

    fun clearWatchHistory() {
        _watchHistory.value = emptyList()
        prefs.edit().remove(KEY_WATCH_HISTORY).apply()
    }

    fun toggleFavoriteVideo(item: FeedVideoItem): Boolean {
        if (item.videoId.isBlank()) return false
        val current = _favoriteVideos.value
        val exists = current.any { it.videoId == item.videoId }
        val updated = if (exists) {
            current.filterNot { it.videoId == item.videoId }
        } else {
            listOf(item) + current
        }
        _favoriteVideos.value = updated
        saveFeedItemList(KEY_FAVORITE_VIDEOS, updated)
        return !exists
    }

    fun removeFavoriteVideo(videoId: String) {
        val updated = _favoriteVideos.value.filterNot { it.videoId == videoId }
        _favoriteVideos.value = updated
        saveFeedItemList(KEY_FAVORITE_VIDEOS, updated)
    }

    fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _searchHistory.value.filterNot { it.equals(clean, ignoreCase = true) })
            .take(MAX_SEARCH_HISTORY)
        _searchHistory.value = updated
        saveStringList(KEY_SEARCH_HISTORY, updated)
    }

    fun removeSearchHistory(query: String) {
        val updated = _searchHistory.value.filterNot { it.equals(query, ignoreCase = true) }
        _searchHistory.value = updated
        saveStringList(KEY_SEARCH_HISTORY, updated)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun hasVaultPin(): Boolean = _vaultPinHash.value.isNotBlank()

    fun setVaultPin(pin: String) {
        val hash = sha256(pin.trim())
        prefs.edit().putString(KEY_VAULT_PIN_HASH, hash).apply()
        _vaultPinHash.value = hash
    }

    fun verifyVaultPin(pin: String): Boolean {
        val saved = _vaultPinHash.value
        if (saved.isBlank()) return false
        return saved == sha256(pin.trim())
    }

    fun addFileToVault(path: String) {
        val clean = path.trim()
        if (clean.isBlank()) return
        val updated = _vaultedFilePaths.value + clean
        _vaultedFilePaths.value = updated
        saveStringSet(KEY_VAULTED_FILES, updated)
    }

    fun removeFileFromVault(path: String) {
        val clean = path.trim()
        if (clean.isBlank()) return
        val updated = _vaultedFilePaths.value - clean
        _vaultedFilePaths.value = updated
        saveStringSet(KEY_VAULTED_FILES, updated)
    }

    fun addCustomShortcut(label: String, url: String, colorHex: Long = 0xFF7C3AED): Boolean {
        val cleanLabel = label.trim().take(18)
        val cleanUrl = url.trim()
        if (cleanLabel.isBlank() || cleanUrl.isBlank()) return false
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val current = _customShortcuts.value
        val existingFiltered = current.filterNot { it.url.equals(cleanUrl, ignoreCase = true) }
        val newShortcut = CustomShortcut(
            id = "custom_${System.currentTimeMillis()}_${existingFiltered.size}",
            label = cleanLabel,
            url = cleanUrl,
            colorHex = colorHex
        )
        val updated = (existingFiltered + newShortcut).takeLast(MAX_CUSTOM_SHORTCUTS)
        _customShortcuts.value = updated
        saveCustomShortcuts(updated)
        return true
    }

    fun removeCustomShortcut(id: String) {
        val updated = _customShortcuts.value.filterNot { it.id == id }
        _customShortcuts.value = updated
        saveCustomShortcuts(updated)
    }

    private fun saveCustomShortcuts(items: List<CustomShortcut>) {
        try {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("label", item.label)
                        put("url", item.url)
                        put("colorHex", item.colorHex)
                    }
                )
            }
            prefs.edit().putString(KEY_CUSTOM_SHORTCUTS, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadCustomShortcuts(): List<CustomShortcut> {
        val raw = prefs.getString(KEY_CUSTOM_SHORTCUTS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val label = obj.optString("label").trim()
                    val url = obj.optString("url").trim()
                    val colorHex = obj.optLong("colorHex", 0xFF7C3AED)
                    if (id.isNotBlank() && label.isNotBlank() && url.isNotBlank()) {
                        add(CustomShortcut(id = id, label = label, url = url, colorHex = colorHex))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addPrivateLink(title: String, url: String, category: String = ""): Boolean {
        val cleanTitle = title.trim().take(48)
        val cleanUrl = url.trim()
        val cleanCategory = category.trim().take(20)
        if (cleanTitle.isBlank() || cleanUrl.isBlank()) return false
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val current = _privateLinks.value
        val newItem = PrivateLinkItem(
            id = "plink_${System.currentTimeMillis()}_${current.size}",
            title = cleanTitle,
            url = cleanUrl,
            category = cleanCategory,
            addedAtMs = System.currentTimeMillis()
        )
        val updated = current + newItem
        _privateLinks.value = updated
        savePrivateLinks(updated)
        return true
    }

    fun removePrivateLink(id: String) {
        val updated = _privateLinks.value.filterNot { it.id == id }
        _privateLinks.value = updated
        savePrivateLinks(updated)
    }

    fun movePrivateLink(id: String, moveUp: Boolean) {
        val list = _privateLinks.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in list.indices) return
        val item = list.removeAt(idx)
        list.add(targetIdx, item)
        _privateLinks.value = list
        savePrivateLinks(list)
    }

    private fun savePrivateLinks(items: List<PrivateLinkItem>) {
        try {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("url", item.url)
                        put("category", item.category)
                        put("addedAtMs", item.addedAtMs)
                    }
                )
            }
            prefs.edit().putString(KEY_PRIVATE_LINKS, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadPrivateLinks(): List<PrivateLinkItem> {
        val raw = prefs.getString(KEY_PRIVATE_LINKS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    val url = obj.optString("url").trim()
                    val category = obj.optString("category").trim()
                    val addedAtMs = obj.optLong("addedAtMs", 0L)
                    if (id.isNotBlank() && title.isNotBlank() && url.isNotBlank()) {
                        add(PrivateLinkItem(id = id, title = title, url = url, category = category, addedAtMs = addedAtMs))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun saveStringList(key: String, items: List<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveStringSet(key: String, items: Set<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun loadStringSet(key: String): Set<String> {
        return loadStringList(key).toSet()
    }

    private fun saveFeedItemList(key: String, items: List<FeedVideoItem>) {
        try {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("videoId", item.videoId)
                        put("title", item.title)
                        put("author", item.author)
                        put("durationText", item.durationText)
                        put("viewCountText", item.viewCountText)
                        put("publishedText", item.publishedText)
                        put("thumbnailUrl", item.thumbnailUrl)
                        put("likeCountText", item.likeCountText)
                        put("commentCountText", item.commentCountText)
                        put("description", item.description)
                    }
                )
            }
            prefs.edit().putString(key, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadFeedItemList(key: String): List<FeedVideoItem> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val videoId = obj.optString("videoId").trim()
                    if (videoId.isBlank()) continue
                    add(
                        FeedVideoItem(
                            videoId = videoId,
                            title = obj.optString("title"),
                            author = obj.optString("author"),
                            durationText = obj.optString("durationText"),
                            viewCountText = obj.optString("viewCountText"),
                            publishedText = obj.optString("publishedText"),
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            likeCountText = obj.optString("likeCountText"),
                            commentCountText = obj.optString("commentCountText"),
                            description = obj.optString("description")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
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
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next_enabled"
        private const val KEY_WIFI_STREAM_QUALITY = "wifi_stream_quality"
        private const val KEY_MOBILE_STREAM_QUALITY = "mobile_stream_quality"
        private const val KEY_WATCH_HISTORY = "watch_history_json"
        private const val KEY_FAVORITE_VIDEOS = "favorite_videos_json"
        private const val KEY_SEARCH_HISTORY = "search_history_json"
        private const val KEY_VAULT_PIN_HASH = "vault_pin_sha256"
        private const val KEY_VAULTED_FILES = "vaulted_file_paths_json"
        private const val KEY_CUSTOM_SHORTCUTS = "custom_shortcuts_json"
        private const val KEY_PRIVATE_LINKS = "private_vault_links_json"
        private const val MAX_WATCH_HISTORY = 50
        private const val MAX_SEARCH_HISTORY = 12
        private const val MAX_CUSTOM_SHORTCUTS = 16
    }
}
