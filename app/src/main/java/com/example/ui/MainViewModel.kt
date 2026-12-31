package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SmartDownloaderApplication
import com.example.data.downloader.DownloadManagerRepository
import com.example.data.downloader.NotificationHelper
import com.example.data.local.DownloadEntity
import com.example.data.model.AppTheme
import com.example.data.model.AppUpdateInfo
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchQualityPreset
import com.example.data.model.BatchUrlItem
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.UpdateCheckState
import com.example.data.model.UpdateDownloadState
import com.example.data.model.VideoMetadata
import com.example.data.remote.AiAssistantRepository
import com.example.data.remote.AiImageRepository
import com.example.data.remote.AiResult
import com.example.data.remote.AiVideoSummary
import com.example.data.remote.FeedCategory
import com.example.data.remote.FeedUiState
import com.example.data.remote.FeedVideoItem
import com.example.data.remote.UpdateRepository
import com.example.data.remote.VideoAnalysisResult
import com.example.data.remote.VideoComment
import com.example.data.remote.VideoDetails
import com.example.data.remote.VideoInfoRepository
import com.example.data.remote.YouTubeFeedRepository
import com.example.ui.components.AiChatMessage
import com.example.ui.components.QuickDownloadUiState
import com.example.util.ClipboardHelper
import com.example.util.NetworkConnectionType
import com.example.util.NetworkHelper
import com.example.util.NetworkStateInfo
import com.example.util.SmartInputIntent
import com.example.util.SmartInputRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

sealed class AnalysisUiState {
    object Idle : AnalysisUiState()
    object Loading : AnalysisUiState()
    data class Success(val metadata: VideoMetadata) : AnalysisUiState()
    data class Error(val message: String, val detail: String? = null) : AnalysisUiState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SmartDownloaderApplication
    private val videoRepo = VideoInfoRepository()
    private val feedRepo = YouTubeFeedRepository(application)
    val aiRepo = AiAssistantRepository(application)
    val aiImageRepo = AiImageRepository
    private val downloadManager = app.downloadRepository
    val workDownloadManager = app.workDownloadManager

    // AI Summary & Assistant State
    private val _aiSummary = MutableStateFlow<AiVideoSummary?>(null)
    val aiSummary: StateFlow<AiVideoSummary?> = _aiSummary.asStateFlow()

    private val _isAiSummaryLoading = MutableStateFlow(false)
    val isAiSummaryLoading: StateFlow<Boolean> = _isAiSummaryLoading.asStateFlow()

    private val _aiSummaryError = MutableStateFlow<String?>(null)
    val aiSummaryError: StateFlow<String?> = _aiSummaryError.asStateFlow()

    private val _isAiTitleCleaning = MutableStateFlow(false)
    val isAiTitleCleaning: StateFlow<Boolean> = _isAiTitleCleaning.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

    private val _isAiChatLoading = MutableStateFlow(false)
    val isAiChatLoading: StateFlow<Boolean> = _isAiChatLoading.asStateFlow()

    // User input state
    private val _inputUrl = MutableStateFlow("")
    val inputUrl: StateFlow<String> = _inputUrl.asStateFlow()

    // Analysis State
    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    // Detected Clipboard URL
    private val _detectedClipboardUrl = MutableStateFlow<String?>(null)
    val detectedClipboardUrl: StateFlow<String?> = _detectedClipboardUrl.asStateFlow()

    // In-App Browser Overlay State (VidMate-style)
    private val _browserUrl = MutableStateFlow<String?>(null)
    val browserUrl: StateFlow<String?> = _browserUrl.asStateFlow()

    private val _browserLaunchToken = MutableStateFlow(0L)
    val browserLaunchToken: StateFlow<Long> = _browserLaunchToken.asStateFlow()

    // Distraction-free YouTube IFrame Player Overlay State
    private val _youtubePlayerUrl = MutableStateFlow<String?>(null)
    val youtubePlayerUrl: StateFlow<String?> = _youtubePlayerUrl.asStateFlow()

    private val _youtubePlayerInitialItem = MutableStateFlow<FeedVideoItem?>(null)
    val youtubePlayerInitialItem: StateFlow<FeedVideoItem?> = _youtubePlayerInitialItem.asStateFlow()

    // Clean YouTube-style Quick Resolution Download Sheet State (works over player & Home)
    private val _quickDownloadState = MutableStateFlow<QuickDownloadUiState>(QuickDownloadUiState.Hidden)
    val quickDownloadState: StateFlow<QuickDownloadUiState> = _quickDownloadState.asStateFlow()
    private var quickDownloadJob: Job? = null

    // Scrollable Home YouTube Video Feed State
    private val _selectedFeedCategory = MutableStateFlow(FeedCategory.TRENDING)
    val selectedFeedCategory: StateFlow<FeedCategory> = _selectedFeedCategory.asStateFlow()

    private val _feedState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val feedState: StateFlow<FeedUiState> = _feedState.asStateFlow()

    private val _isFeedRefreshing = MutableStateFlow(false)
    val isFeedRefreshing: StateFlow<Boolean> = _isFeedRefreshing.asStateFlow()

    private var feedRefreshSeed: Int = kotlin.random.Random.nextInt(0, 100)
    private var lastFeedLoadedAtMs: Long = 0L
    private val seenFeedVideoIds = mutableSetOf<String>()

    private val _feedCustomQuery = MutableStateFlow<String?>(null)
    val feedCustomQuery: StateFlow<String?> = _feedCustomQuery.asStateFlow()

    private var feedLoadJob: Job? = null
    private var hasInitializedFeed = false

    // Live Search Auto-Suggestions (YouTube Bengali/English autocomplete)
    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()
    private var searchSuggestJob: Job? = null

    // Network Connectivity State
    val isOnline: StateFlow<Boolean> = NetworkHelper.observeNetworkState(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val networkState: StateFlow<NetworkStateInfo> = downloadManager.networkState

    // User Settings
    val theme: StateFlow<AppTheme> = app.userSettings.theme
    val wifiOnly: StateFlow<Boolean> = app.userSettings.wifiOnly
    val autoDetectClipboard: StateFlow<Boolean> = app.userSettings.autoDetectClipboard
    val notificationsEnabled: StateFlow<Boolean> = app.userSettings.notificationsEnabled
    val hapticFeedbackEnabled: StateFlow<Boolean> = app.userSettings.hapticFeedbackEnabled
    val autoStartDownload: StateFlow<Boolean> = app.userSettings.autoStartDownload
    val autoRetryOnNetwork: StateFlow<Boolean> = app.userSettings.autoRetryOnNetwork
    val language: StateFlow<String> = app.userSettings.language
    val maxConcurrentDownloads: StateFlow<Int> = app.userSettings.maxConcurrentDownloads
    val downloadAcceleration: StateFlow<Boolean> = app.userSettings.downloadAcceleration
    val bufferSizeKb: StateFlow<Int> = app.userSettings.bufferSizeKb
    val autoScanMedia: StateFlow<Boolean> = app.userSettings.autoScanMedia
    val defaultVideoQuality: StateFlow<String> = app.userSettings.defaultVideoQuality
    val defaultAudioQuality: StateFlow<String> = app.userSettings.defaultAudioQuality
    val defaultDownloadFormat: StateFlow<String> = app.userSettings.defaultDownloadFormat
    val backgroundPlayback: StateFlow<Boolean> = app.userSettings.backgroundPlayback
    val screenOffPlayback: StateFlow<Boolean> = app.userSettings.screenOffPlayback
    val lockScreenControls: StateFlow<Boolean> = app.userSettings.lockScreenControls
    val lockscreenControls: StateFlow<Boolean> = app.userSettings.lockScreenControls
    val notificationControls: StateFlow<Boolean> = app.userSettings.notificationControls
    val gestureControls: StateFlow<Boolean> = app.userSettings.gestureControls
    val gestureControlsEnabled: StateFlow<Boolean> = app.userSettings.gestureControls
    val pipEnabled: StateFlow<Boolean> = app.userSettings.pipEnabled
    val defaultPlaybackSpeed: StateFlow<Float> = app.userSettings.defaultPlaybackSpeed
    val resumePlaybackOnLaunch: StateFlow<Boolean> = app.userSettings.resumePlaybackOnLaunch
    val allowMobileData: StateFlow<Boolean> = app.userSettings.allowMobileData
    val volumeGestureEnabled: StateFlow<Boolean> = app.userSettings.volumeGestureEnabled
    val autoSubtitles: StateFlow<Boolean> = app.userSettings.autoSubtitles
    val defaultAudioTrack: StateFlow<String> = app.userSettings.defaultAudioTrack
    val repeatModePref: StateFlow<String> = app.userSettings.repeatModePref
    val shuffleModePref: StateFlow<Boolean> = app.userSettings.shuffleModePref
    val defaultSleepTimerMinutes: StateFlow<Int> = app.userSettings.defaultSleepTimerMinutes
    val autoPlayNext: StateFlow<Boolean> = app.userSettings.autoPlayNext
    val wifiStreamQuality: StateFlow<String> = app.userSettings.wifiStreamQuality
    val mobileStreamQuality: StateFlow<String> = app.userSettings.mobileStreamQuality
    val watchHistory: StateFlow<List<FeedVideoItem>> = app.userSettings.watchHistory
    val favoriteVideos: StateFlow<List<FeedVideoItem>> = app.userSettings.favoriteVideos
    val searchHistory: StateFlow<List<String>> = app.userSettings.searchHistory
    val vaultedFilePaths: StateFlow<Set<String>> = app.userSettings.vaultedFilePaths
    val customShortcuts: StateFlow<List<com.example.data.local.CustomShortcut>> = app.userSettings.customShortcuts
    val privateLinks: StateFlow<List<com.example.data.local.PrivateLinkItem>> = app.userSettings.privateLinks

    // Vertical Shorts Feed State
    private val _shortsFeedState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val shortsFeedState: StateFlow<FeedUiState> = _shortsFeedState.asStateFlow()
    private var shortsFeedLoaded = false

    // Flying Download Pulse Event Token (triggers Queue badge bounce + dot flight)
    private val _downloadLaunchPulseToken = MutableStateFlow(0L)
    val downloadLaunchPulseToken: StateFlow<Long> = _downloadLaunchPulseToken.asStateFlow()

    // App Launcher Shortcut Pending Trigger
    private val _pendingShortcutAction = MutableStateFlow<String?>(null)
    val pendingShortcutAction: StateFlow<String?> = _pendingShortcutAction.asStateFlow()

    fun triggerShortcutAction(action: String) {
        _pendingShortcutAction.value = action
    }

    fun consumeShortcutAction() {
        _pendingShortcutAction.value = null
    }

    fun triggerDownloadPulse() {
        _downloadLaunchPulseToken.value = System.currentTimeMillis()
    }

    fun removeSearchHistory(query: String) {
        app.userSettings.removeSearchHistory(query)
    }

    fun clearSearchHistory() {
        app.userSettings.clearSearchHistory()
    }

    fun hasVaultPin(): Boolean = app.userSettings.hasVaultPin()
    fun setVaultPin(pin: String) = app.userSettings.setVaultPin(pin)
    fun verifyVaultPin(pin: String): Boolean = app.userSettings.verifyVaultPin(pin)
    fun addFileToVault(path: String) = app.userSettings.addFileToVault(path)
    fun removeFileFromVault(path: String) = app.userSettings.removeFileFromVault(path)

    fun addCustomShortcut(label: String, rawUrl: String, colorHex: Long = 0xFF7C3AED): Boolean {
        val normalized = SmartInputRouter.ensureHttpScheme(rawUrl)
        if (!SmartInputRouter.isSafeWebUrl(normalized)) return false
        val host = android.net.Uri.parse(normalized).host.orEmpty()
        if (host.isBlank() || !host.contains(".")) return false
        return app.userSettings.addCustomShortcut(label, normalized, colorHex)
    }

    fun removeCustomShortcut(id: String) {
        app.userSettings.removeCustomShortcut(id)
    }

    fun addPrivateLink(title: String, rawUrl: String, category: String = ""): Boolean {
        val normalized = SmartInputRouter.ensureHttpScheme(rawUrl)
        if (!SmartInputRouter.isSafeWebUrl(normalized)) return false
        val host = android.net.Uri.parse(normalized).host.orEmpty()
        if (host.isBlank() || !host.contains(".")) return false
        return app.userSettings.addPrivateLink(title, normalized, category)
    }

    fun removePrivateLink(id: String) {
        app.userSettings.removePrivateLink(id)
    }

    fun movePrivateLink(id: String, moveUp: Boolean) {
        app.userSettings.movePrivateLink(id, moveUp)
    }

    fun ensureShortsFeedLoaded() {
        if (!shortsFeedLoaded) {
            shortsFeedLoaded = true
            refreshShortsFeed()
        }
    }

    fun refreshShortsFeed() {
        val queries = listOf(
            "bangla funny #shorts",
            "trending viral #shorts 2026",
            "bangla status #shorts",
            "amazing moments #shorts"
        )
        val shortsQuery = queries[kotlin.random.Random.nextInt(queries.size)]
        viewModelScope.launch {
            _shortsFeedState.value = FeedUiState.Loading
            val res = feedRepo.fetchVideos(
                query = shortsQuery,
                category = FeedCategory.SHORT_CLIPS,
                isCustomSearch = false,
                limit = 20,
                refreshSeed = kotlin.random.Random.nextInt(1, 999)
            )
            _shortsFeedState.value = res.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        FeedUiState.Error("কোনো Shorts পাওয়া যায়নি।", FeedCategory.SHORT_CLIPS)
                    } else {
                        FeedUiState.Success(
                            videos = list,
                            category = FeedCategory.SHORT_CLIPS,
                            query = shortsQuery
                        )
                    }
                },
                onFailure = { err ->
                    FeedUiState.Error(
                        message = err.message ?: "Shorts লোড করা যায়নি।",
                        category = FeedCategory.SHORT_CLIPS
                    )
                }
            )
        }
    }

    // Room Database Flows
    val queueDownloads: StateFlow<List<DownloadEntity>> = downloadManager.getQueueDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadEntity>> = downloadManager.getCompletedDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDownloads: StateFlow<List<DownloadEntity>> = downloadManager.getFavoriteDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Batch Download State
    private val _batchItems = MutableStateFlow<List<BatchUrlItem>>(emptyList())
    val batchItems: StateFlow<List<BatchUrlItem>> = _batchItems.asStateFlow()

    private val _isBatchAnalyzing = MutableStateFlow(false)
    val isBatchAnalyzing: StateFlow<Boolean> = _isBatchAnalyzing.asStateFlow()

    private val _batchQualityPreset = MutableStateFlow(BatchQualityPreset.BEST_VIDEO)
    val batchQualityPreset: StateFlow<BatchQualityPreset> = _batchQualityPreset.asStateFlow()

    private val _isBatchDialogOpen = MutableStateFlow(false)
    val isBatchDialogOpen: StateFlow<Boolean> = _isBatchDialogOpen.asStateFlow()

    private val _detectedClipboardUrls = MutableStateFlow<List<String>>(emptyList())
    val detectedClipboardUrls: StateFlow<List<String>> = _detectedClipboardUrls.asStateFlow()

    private val _detectedClipboardStats = MutableStateFlow<ClipboardHelper.BatchExtractionResult?>(null)
    val detectedClipboardStats: StateFlow<ClipboardHelper.BatchExtractionResult?> = _detectedClipboardStats.asStateFlow()

    private val _batchDuplicatesCount = MutableStateFlow(0)
    val batchDuplicatesCount: StateFlow<Int> = _batchDuplicatesCount.asStateFlow()

    // Queue Batch Processing State
    private val _isQueueBatchProcessing = MutableStateFlow(false)
    val isQueueBatchProcessing: StateFlow<Boolean> = _isQueueBatchProcessing.asStateFlow()

    private val _queueBatchStatusMessage = MutableStateFlow<String?>(null)
    val queueBatchStatusMessage: StateFlow<String?> = _queueBatchStatusMessage.asStateFlow()

    private val notificationHelper = NotificationHelper(app)
    private val updateRepo = UpdateRepository(app)

    val liveProgress: StateFlow<Map<Long, DownloadProgressInfo>> = downloadManager.liveProgress

    // In-App Update Engine State
    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val _isUpdateDialogVisible = MutableStateFlow(false)
    val isUpdateDialogVisible: StateFlow<Boolean> = _isUpdateDialogVisible.asStateFlow()

    private val _isUpdateBannerVisible = MutableStateFlow(false)
    val isUpdateBannerVisible: StateFlow<Boolean> = _isUpdateBannerVisible.asStateFlow()

    private val _availableUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdateInfo: StateFlow<AppUpdateInfo?> = _availableUpdateInfo.asStateFlow()

    private var lastUpdateCheckTimeMs: Long = 0L
    private var lastAutoPromptedVersion: String? = null

    private val _socialSectionInfo = MutableStateFlow<com.example.data.model.SocialSectionInfo?>(null)
    val socialSectionInfo: StateFlow<com.example.data.model.SocialSectionInfo?> = _socialSectionInfo.asStateFlow()

    init {
        checkClipboard(postNotificationIfApplicable = false)
        checkForUpdates(silent = true)
        loadSocialSection()
    }

    fun loadSocialSection() {
        viewModelScope.launch {
            updateRepo.fetchSocialSection().onSuccess { info ->
                _socialSectionInfo.value = info
            }
        }
    }

    fun onInputUrlChange(newUrl: String) {
        _inputUrl.value = newUrl
        if (_analysisState.value is AnalysisUiState.Error) {
            _analysisState.value = AnalysisUiState.Idle
        }
        searchSuggestJob?.cancel()
        val trimmed = newUrl.trim()
        val isSearchLike = trimmed.length >= 2 &&
            !trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.contains(".")
        if (!isSearchLike) {
            _searchSuggestions.value = emptyList()
            return
        }
        searchSuggestJob = viewModelScope.launch {
            delay(220L)
            val list = feedRepo.fetchSearchSuggestions(trimmed)
            if (_inputUrl.value.trim() == trimmed) {
                _searchSuggestions.value = list
            }
        }
    }

    fun dismissSearchSuggestions() {
        searchSuggestJob?.cancel()
        _searchSuggestions.value = emptyList()
    }

    fun clearInput() {
        searchSuggestJob?.cancel()
        _searchSuggestions.value = emptyList()
        _inputUrl.value = ""
        _analysisState.value = AnalysisUiState.Idle
    }

    /**
     * Checks clipboard for any valid universal video URLs
     * Supports both single and multi-link detection
     * If postNotificationIfApplicable is true and user has notifications enabled, triggers system alert
     */
    fun checkClipboard(postNotificationIfApplicable: Boolean = false) {
        if (!app.userSettings.autoDetectClipboard.value) return
        val rawText = ClipboardHelper.getRawClipboardText(app) ?: ""
        if (rawText.isBlank()) {
            _detectedClipboardUrls.value = emptyList()
            _detectedClipboardStats.value = null
            return
        }

        val stats = ClipboardHelper.extractAllUniversalUrlsWithStats(rawText)
        if (stats.uniqueUrls.isNotEmpty()) {
            _detectedClipboardUrls.value = stats.uniqueUrls
            _detectedClipboardStats.value = stats

            val primary = stats.uniqueUrls.first()
            if (primary != _inputUrl.value) {
                _detectedClipboardUrl.value = primary
                if (postNotificationIfApplicable &&
                    app.userSettings.notificationsEnabled.value &&
                    ClipboardHelper.shouldNotifyUrl(primary)
                ) {
                    notificationHelper.showDetectedLinkNotification(primary)
                    ClipboardHelper.markUrlNotified(primary)
                }
            }
        } else {
            _detectedClipboardUrls.value = emptyList()
            _detectedClipboardStats.value = null
        }
    }

    /**
     * Smart Import from Clipboard action:
     * Reads clipboard text, extracts all valid URLs, removes duplicates automatically,
     * updates duplicate stats, opens Batch Dialog and begins parallel background analysis.
     */
    fun importFromClipboard(
        autoAnalyze: Boolean = true,
        autoOpenDialog: Boolean = true,
        onImported: ((uniqueCount: Int, duplicatesCount: Int) -> Unit)? = null
    ) {
        val rawText = ClipboardHelper.getRawClipboardText(app) ?: ""
        if (rawText.isBlank()) {
            onImported?.invoke(0, 0)
            return
        }

        val stats = ClipboardHelper.extractAllUniversalUrlsWithStats(rawText)
        if (stats.uniqueUrls.isEmpty()) {
            onImported?.invoke(0, 0)
            return
        }

        val currentUrls = _batchItems.value.map { it.originalUrl.trim().lowercase() }.toSet()
        val uniqueNewUrls = stats.uniqueUrls.filter { it.trim().lowercase() !in currentUrls }
        val totalDuplicates = stats.duplicatesCount + (stats.uniqueUrls.size - uniqueNewUrls.size)

        _batchDuplicatesCount.value = totalDuplicates

        val newItems = uniqueNewUrls.map { url ->
            BatchUrlItem(originalUrl = url.trim())
        }

        if (newItems.isNotEmpty()) {
            _batchItems.value = _batchItems.value + newItems
        }

        _detectedClipboardUrl.value = null
        _detectedClipboardUrls.value = emptyList()
        _detectedClipboardStats.value = null
        notificationHelper.dismissDetectedLinkNotification()

        if (autoOpenDialog) {
            openBatchDialog()
        }

        if (autoAnalyze && newItems.isNotEmpty()) {
            analyzeBatchUrls()
        }

        onImported?.invoke(uniqueNewUrls.size, totalDuplicates)
    }

    fun dismissClipboardBanner() {
        _detectedClipboardUrls.value.forEach {
            ClipboardHelper.markUrlDismissed(it)
        }
        _detectedClipboardUrl.value?.let {
            ClipboardHelper.markUrlDismissed(it)
        }
        _detectedClipboardUrl.value = null
        _detectedClipboardUrls.value = emptyList()
        _detectedClipboardStats.value = null
        notificationHelper.dismissDetectedLinkNotification()
    }

    /**
     * Automatically applies detected link, fills URL Input, and executes Analyze -> Available Video -> Download flow
     */
    fun applyDetectedUrl(url: String) {
        val clean = ClipboardHelper.extractUniversalUrl(url) ?: url.trim()
        _inputUrl.value = clean
        _detectedClipboardUrl.value = null
        _detectedClipboardUrls.value = emptyList()
        _detectedClipboardStats.value = null
        notificationHelper.dismissDetectedLinkNotification()
        analyzeUrl(clean)
    }

    /**
     * Quick action to open batch dialog with all detected clipboard URLs
     */
    fun applyDetectedClipboardBatch() {
        val urls = _detectedClipboardUrls.value
        if (urls.isNotEmpty()) {
            addBatchUrlsFromText(urls.joinToString("\n"))
            openBatchDialog()
            analyzeBatchUrls()
        }
        _detectedClipboardUrl.value = null
        _detectedClipboardUrls.value = emptyList()
        _detectedClipboardStats.value = null
        notificationHelper.dismissDetectedLinkNotification()
    }

    /**
     * Handles URLs shared from external apps (YouTube, Facebook, Browser, TikTok, etc.) or Notification actions
     */
    fun handleIncomingSharedUrl(rawText: String, autoAnalyze: Boolean = true) {
        val stats = ClipboardHelper.extractAllUniversalUrlsWithStats(rawText)
        if (stats.uniqueUrls.size > 1) {
            addBatchUrlsFromText(rawText)
            openBatchDialog()
            if (autoAnalyze) {
                analyzeBatchUrls()
            }
            return
        }

        val clean = ClipboardHelper.extractUniversalUrl(rawText) ?: rawText.trim()
        if (clean.isNotBlank()) {
            _inputUrl.value = clean
            _detectedClipboardUrl.value = null
            notificationHelper.dismissDetectedLinkNotification()
            if (autoAnalyze) {
                analyzeUrl(clean)
            }
        }
    }

    /**
     * Handles multiple URLs or text snippets shared via ACTION_SEND_MULTIPLE
     */
    fun handleIncomingSharedUrls(rawTexts: List<String>, autoAnalyze: Boolean = true) {
        val combinedText = rawTexts.joinToString("\n")
        addBatchUrlsFromText(combinedText)
        openBatchDialog()
        if (autoAnalyze) {
            analyzeBatchUrls()
        }
    }

    fun openInAppBrowser(url: String) {
        val normalized = SmartInputRouter.ensureHttpScheme(url)
        if (!SmartInputRouter.isSafeWebUrl(normalized)) return
        _browserLaunchToken.value = System.currentTimeMillis()
        _browserUrl.value = normalized
    }

    fun closeInAppBrowser() {
        _browserUrl.value = null
    }

    fun openYouTubeCleanPlayer(url: String, initialItem: FeedVideoItem? = null) {
        val normalized = SmartInputRouter.ensureHttpScheme(url)
        val vid = SmartInputRouter.extractYouTubeVideoId(normalized)
        if (vid != null) {
            val itemToRecord = initialItem?.takeIf { it.videoId == vid }
            if (itemToRecord != null) {
                app.userSettings.recordWatchHistory(itemToRecord)
            }
            _youtubePlayerInitialItem.value = initialItem
            _youtubePlayerUrl.value = normalized
        } else {
            openInAppBrowser(normalized)
        }
    }

    fun closeYouTubeCleanPlayer() {
        _youtubePlayerUrl.value = null
        _youtubePlayerInitialItem.value = null
    }

    suspend fun fetchYouTubeVideoDetails(videoId: String): Result<VideoDetails> {
        return feedRepo.fetchVideoDetails(videoId)
    }

    suspend fun fetchYouTubeVideoComments(videoId: String): Result<List<VideoComment>> {
        return feedRepo.fetchVideoComments(videoId)
    }

    fun openQuickDownloadSheet(
        url: String,
        titleHint: String = "",
        thumbnailHint: String = ""
    ) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        quickDownloadJob?.cancel()
        if (!NetworkHelper.isNetworkAvailable(app)) {
            _quickDownloadState.value = QuickDownloadUiState.Error(
                url = trimmed,
                titleHint = titleHint,
                thumbnailHint = thumbnailHint,
                message = "ইন্টারনেট সংযোগ পরীক্ষা করুন।"
            )
            return
        }
        _quickDownloadState.value = QuickDownloadUiState.Loading(
            url = trimmed,
            titleHint = titleHint,
            thumbnailHint = thumbnailHint
        )
        quickDownloadJob = viewModelScope.launch {
            val result = kotlinx.coroutines.withTimeoutOrNull(38_000L) {
                videoRepo.analyzeVideoUrl(url = trimmed)
            }
            when (result) {
                is VideoAnalysisResult.Success -> {
                    val enriched = result.metadata.let { meta ->
                        meta.copy(
                            title = meta.title.ifBlank { titleHint.ifBlank { "YouTube Video" } },
                            thumbnailUrl = meta.thumbnailUrl?.takeIf { it.isNotBlank() }
                                ?: thumbnailHint.takeIf { it.isNotBlank() }
                        )
                    }
                    _quickDownloadState.value = QuickDownloadUiState.Ready(enriched)
                }
                is VideoAnalysisResult.Error -> {
                    _quickDownloadState.value = QuickDownloadUiState.Error(
                        url = trimmed,
                        titleHint = titleHint,
                        thumbnailHint = thumbnailHint,
                        message = result.userFriendlyMessage
                    )
                }
                null -> {
                    _quickDownloadState.value = QuickDownloadUiState.Error(
                        url = trimmed,
                        titleHint = titleHint,
                        thumbnailHint = thumbnailHint,
                        message = "সময় বেশি লাগছে — ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"
                    )
                }
            }
        }
    }

    fun retryQuickDownloadSheet() {
        val current = _quickDownloadState.value
        if (current is QuickDownloadUiState.Error) {
            openQuickDownloadSheet(
                url = current.url,
                titleHint = current.titleHint,
                thumbnailHint = current.thumbnailHint
            )
        }
    }

    fun dismissQuickDownloadSheet() {
        quickDownloadJob?.cancel()
        _quickDownloadState.value = QuickDownloadUiState.Hidden
    }

    fun startQuickDownloadOption(video: VideoMetadata, option: MediaQualityOption) {
        _quickDownloadState.value = QuickDownloadUiState.Hidden
        startDownload(video, option)
    }

    fun ensureHomeFeedLoaded() {
        if (!hasInitializedFeed) {
            hasInitializedFeed = true
            feedRefreshSeed += 1
            loadHomeFeed(category = _selectedFeedCategory.value, forceRefresh = true, isPullRefresh = false)
        }
    }

    fun selectFeedCategory(category: FeedCategory) {
        _feedCustomQuery.value = null
        _selectedFeedCategory.value = category
        feedRefreshSeed += 1
        loadHomeFeed(category = category, customQuery = null, forceRefresh = true, isPullRefresh = false)
    }

    fun searchInHomeFeed(query: String) {
        val clean = query.trim()
        searchSuggestJob?.cancel()
        _searchSuggestions.value = emptyList()
        if (clean.isBlank()) {
            selectFeedCategory(_selectedFeedCategory.value)
            return
        }
        app.userSettings.addSearchHistory(clean)
        _feedCustomQuery.value = clean
        loadHomeFeed(category = _selectedFeedCategory.value, customQuery = clean, forceRefresh = true, isPullRefresh = false)
    }

    fun refreshFeedIfStale(minIntervalMs: Long = 20_000L) {
        if (!hasInitializedFeed || _feedCustomQuery.value != null) return
        if (System.currentTimeMillis() - lastFeedLoadedAtMs >= minIntervalMs) {
            refreshHomeFeed(isPullToRefresh = true)
        }
    }

    fun refreshHomeFeed(isPullToRefresh: Boolean = true) {
        feedRefreshSeed += 1
        loadHomeFeed(
            category = _selectedFeedCategory.value,
            customQuery = _feedCustomQuery.value,
            forceRefresh = true,
            isPullRefresh = isPullToRefresh
        )
    }

    private fun loadHomeFeed(
        category: FeedCategory,
        customQuery: String? = null,
        forceRefresh: Boolean = false,
        isPullRefresh: Boolean = false
    ) {
        val activeQuery = customQuery?.trim()?.takeIf { it.isNotBlank() } ?: category.queryForSeed(feedRefreshSeed)
        val isCustom = !customQuery.isNullOrBlank()
        if (!forceRefresh) {
            val current = _feedState.value
            if (current is FeedUiState.Success && current.query == activeQuery && current.videos.isNotEmpty()) {
                return
            }
        }
        feedLoadJob?.cancel()
        if (isPullRefresh && _feedState.value is FeedUiState.Success) {
            _isFeedRefreshing.value = true
        } else {
            _feedState.value = FeedUiState.Loading
        }
        val currentSeed = feedRefreshSeed
        feedLoadJob = viewModelScope.launch {
            val result = feedRepo.fetchVideos(
                query = activeQuery,
                category = category,
                isCustomSearch = isCustom,
                limit = 24,
                refreshSeed = currentSeed
            )
            _isFeedRefreshing.value = false
            _feedState.value = result.fold(
                onSuccess = { videos ->
                    if (videos.isEmpty()) {
                        FeedUiState.Error("কোনো ভিডিও পাওয়া যায়নি। অন্য ক্যাটাগরি বা সার্চ চেষ্টা করুন।", category)
                    } else {
                        // Prioritize fresh unseen videos first on reopen / pull-to-refresh
                        val ordered = if (!isCustom && seenFeedVideoIds.isNotEmpty()) {
                            val unseen = videos.filter { it.videoId !in seenFeedVideoIds }
                            val seen = videos.filter { it.videoId in seenFeedVideoIds }.shuffled()
                            (unseen + seen).distinctBy { it.videoId }
                        } else {
                            videos
                        }
                        if (!isCustom) {
                            if (seenFeedVideoIds.size > 160) seenFeedVideoIds.clear()
                            ordered.take(12).forEach { seenFeedVideoIds.add(it.videoId) }
                        }
                        lastFeedLoadedAtMs = System.currentTimeMillis()
                        FeedUiState.Success(videos = ordered, category = category, query = activeQuery)
                    }
                },
                onFailure = { error ->
                    val existing = _feedState.value
                    if (isPullRefresh && existing is FeedUiState.Success) {
                        existing
                    } else {
                        FeedUiState.Error(
                            message = error.message ?: "ভিডিও ফিড লোড করা যায়নি। ইন্টারনেট চেক করুন।",
                            category = category
                        )
                    }
                }
            )
        }
    }

    /**
     * Unified smart submission for the Home search/link bar:
     *  - Website domain or search query -> opens inside VidMate-style in-app browser
     *  - Direct video/download link -> runs existing analyzeUrl() flow directly
     *  - Multiple URLs -> routes to batch download dialog
     */
    fun submitSmartInput(rawInput: String = _inputUrl.value) {
        when (val intent = SmartInputRouter.classify(rawInput)) {
            is SmartInputIntent.Empty -> {
                _analysisState.value = AnalysisUiState.Error("লিংক বা ওয়েবসাইটের নাম দিন (যেমন youtube.com বা ভিডিও লিংক)।")
            }
            is SmartInputIntent.BatchDownload -> {
                addBatchUrlsFromText(intent.rawText)
                openBatchDialog()
                analyzeBatchUrls()
            }
            is SmartInputIntent.DirectDownload -> {
                _inputUrl.value = intent.url
                _detectedClipboardUrl.value = null
                _detectedClipboardUrls.value = emptyList()
                _detectedClipboardStats.value = null
                notificationHelper.dismissDetectedLinkNotification()
                analyzeUrl(intent.url)
            }
            is SmartInputIntent.OpenBrowser -> {
                if (_analysisState.value is AnalysisUiState.Error) {
                    _analysisState.value = AnalysisUiState.Idle
                }
                openInAppBrowser(intent.url)
            }
        }
    }

    fun analyzeCurrentInput() {
        submitSmartInput(_inputUrl.value)
    }

    fun analyzeUrl(
        url: String,
        refererUrl: String? = null,
        cookieHeader: String? = null
    ) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            _analysisState.value = AnalysisUiState.Error("অনুগ্রহ করে একটি সঠিক ভিডিও লিংক দিন।")
            return
        }

        val multipleUrls = ClipboardHelper.extractAllUniversalUrls(trimmed)
        if (multipleUrls.size > 1) {
            // Multiple URLs detected in input box: automatically route into batch analysis
            addBatchUrlsFromText(trimmed)
            openBatchDialog()
            analyzeBatchUrls()
            return
        }

        if (!NetworkHelper.isNetworkAvailable(app)) {
            _analysisState.value = AnalysisUiState.Error(
                "ইন্টারনেট সংযোগ পরীক্ষা করুন।",
                "No active internet connection"
            )
            return
        }

        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading
            val result = videoRepo.analyzeVideoUrl(
                url = trimmed,
                refererUrl = refererUrl,
                cookieHeader = cookieHeader
            )
            when (result) {
                is VideoAnalysisResult.Success -> {
                    // Show video options so user can choose HD, Normal, or Audio
                    _analysisState.value = AnalysisUiState.Success(result.metadata)
                }
                is VideoAnalysisResult.Error -> {
                    _analysisState.value = AnalysisUiState.Error(result.userFriendlyMessage, result.technicalDetail)
                }
            }
        }
    }

    fun startHdDownload(metadata: VideoMetadata) {
        val formats = metadata.availableFormats
        val hdFormat = formats.filter { it.mediaType == MediaType.VIDEO }
            .maxByOrNull { opt ->
                when {
                    opt.quality.contains("2160") || opt.quality.contains("4K", true) -> 2160
                    opt.quality.contains("1440") || opt.quality.contains("2K", true) -> 1440
                    opt.quality.contains("1080") || opt.quality.contains("FHD", true) -> 1080
                    opt.quality.contains("720") || opt.quality.contains("HD", true) -> 720
                    opt.quality.contains("480") -> 480
                    else -> 360
                }
            } ?: formats.firstOrNull { it.mediaType == MediaType.VIDEO } ?: formats.firstOrNull()

        if (hdFormat != null) {
            startDownload(metadata, hdFormat)
        }
    }

    fun startNormalDownload(metadata: VideoMetadata) {
        val formats = metadata.availableFormats
        val sdFormat = formats.filter { it.mediaType == MediaType.VIDEO }
            .firstOrNull { it.quality.contains("480") || it.quality.contains("360") || it.quality.contains("SD", true) }
            ?: formats.filter { it.mediaType == MediaType.VIDEO }.minByOrNull { opt ->
                when {
                    opt.quality.contains("360") -> 360
                    opt.quality.contains("480") -> 480
                    opt.quality.contains("720") -> 720
                    opt.quality.contains("1080") -> 1080
                    else -> 500
                }
            } ?: formats.firstOrNull { it.mediaType == MediaType.VIDEO } ?: formats.firstOrNull()

        if (sdFormat != null) {
            startDownload(metadata, sdFormat)
        }
    }

    fun startAudioDownload(metadata: VideoMetadata) {
        val formats = metadata.availableFormats
        val audioFormat = formats.firstOrNull { it.mediaType == MediaType.AUDIO }
            ?: formats.firstOrNull { it.format.equals("mp3", true) || it.format.equals("m4a", true) }
            ?: formats.firstOrNull()

        if (audioFormat != null) {
            startDownload(metadata, audioFormat)
        }
    }

    /**
     * Directly analyzes URL and immediately kicks off download for selected format without extra clicks
     */
    fun analyzeAndStartDownload(
        preferredType: MediaType,
        onStarted: () -> Unit = {}
    ) {
        analyzeCurrentInput()
    }

    fun startDownload(video: VideoMetadata, option: MediaQualityOption) {
        triggerDownloadPulse()
        viewModelScope.launch {
            downloadManager.enqueueDownload(video, option)
        }
    }

    /**
     * Enqueues a direct media file triggered by the in-app browser's DownloadListener
     * directly into the turbo multi-threaded download engine.
     */
    fun startDirectBrowserDownload(
        downloadUrl: String,
        title: String,
        format: String,
        mediaType: MediaType,
        sourcePageUrl: String
    ) {
        val safeUrl = downloadUrl.trim()
        if (!SmartInputRouter.isSafeWebUrl(safeUrl)) return
        val ext = format.ifBlank { if (mediaType == MediaType.AUDIO) "mp3" else "mp4" }
        val domain = SmartInputRouter.extractDisplayDomain(sourcePageUrl.ifBlank { safeUrl })
        val option = MediaQualityOption(
            quality = if (mediaType == MediaType.AUDIO) "Audio (${ext.uppercase()})" else "Direct (${ext.uppercase()})",
            downloadUrl = safeUrl,
            audioUrl = null,
            format = ext,
            fileSize = "Direct File",
            mediaType = mediaType,
            hasAudio = true
        )
        val metadata = VideoMetadata(
            originalUrl = sourcePageUrl.ifBlank { safeUrl },
            title = title.ifBlank { "Browser Download" },
            thumbnailUrl = null,
            duration = null,
            sourcePlatform = domain,
            author = "In-App Browser",
            availableFormats = listOf(option),
            rawJson = ""
        )
        startDownload(metadata, option)
    }

    fun pauseDownload(id: Long) {
        downloadManager.pauseDownload(id)
    }

    fun resumeDownload(id: Long) {
        downloadManager.resumeDownload(id)
    }

    fun pauseAllDownloads() {
        downloadManager.pauseAll()
    }

    fun resumeAllDownloads() {
        downloadManager.resumeAll()
    }

    fun cancelAllDownloads() {
        downloadManager.cancelAll()
    }

    fun retryAllFailedDownloads() {
        downloadManager.retryAllFailed()
    }

    fun cancelDownload(id: Long) {
        downloadManager.cancelDownload(id)
    }

    fun retryDownload(id: Long) {
        downloadManager.retryDownload(id)
    }

    fun scheduleDownload(id: Long, scheduledTimeMillis: Long?, resumeOnWifi: Boolean) {
        downloadManager.scheduleDownload(id, scheduledTimeMillis, resumeOnWifi)
    }

    fun cancelSchedule(id: Long) {
        downloadManager.cancelSchedule(id)
    }

    fun scheduleAllQueueDownloads(scheduledTimeMillis: Long?, resumeOnWifi: Boolean) {
        val items = queueDownloads.value
        for (item in items) {
            downloadManager.scheduleDownload(item.id, scheduledTimeMillis, resumeOnWifi)
        }
    }

    fun cancelAllQueueSchedule() {
        val items = queueDownloads.value
        for (item in items) {
            downloadManager.cancelSchedule(item.id)
        }
    }

    fun deleteRecord(entity: DownloadEntity, alsoDeleteFile: Boolean) {
        viewModelScope.launch {
            downloadManager.deleteDownloadRecord(entity, alsoDeleteFile)
        }
    }

    fun deleteDownload(entity: DownloadEntity, alsoDeleteFile: Boolean) = deleteRecord(entity, alsoDeleteFile)

    fun renameFile(entity: DownloadEntity, newTitle: String) {
        viewModelScope.launch {
            downloadManager.renameDownloadFile(entity, newTitle)
        }
    }

    fun renameDownload(id: Long, newTitle: String) {
        viewModelScope.launch {
            val entity = completedDownloads.value.find { it.id == id }
                ?: queueDownloads.value.find { it.id == id }
            if (entity != null) {
                downloadManager.renameDownloadFile(entity, newTitle)
            }
        }
    }

    fun redownload(entity: DownloadEntity) {
        _inputUrl.value = entity.originalVideoUrl
        analyzeUrl(entity.originalVideoUrl)
    }

    fun clearHistory() {
        viewModelScope.launch {
            downloadManager.clearHistory()
        }
    }

    fun clearCompletedHistory() = clearHistory()

    fun toggleFavorite(downloadId: Long) {
        viewModelScope.launch {
            downloadManager.toggleFavorite(downloadId)
        }
    }

    fun toggleFavorite(entity: DownloadEntity) = toggleFavorite(entity.id)

    fun setFavorite(downloadId: Long, isFavorite: Boolean) {
        viewModelScope.launch {
            downloadManager.setFavorite(downloadId, isFavorite)
        }
    }

    fun playMediaFile(context: android.content.Context, entity: DownloadEntity) {
        com.example.util.FileUtils.openFile(context, entity.filePath, entity.mediaType)
    }

    fun shareMediaFile(context: android.content.Context, entity: DownloadEntity) {
        com.example.util.FileUtils.shareFile(context, entity.filePath, entity.title, entity.mediaType)
    }

    // ==========================================
    // Batch Download Methods
    // ==========================================

    fun openBatchDialog() {
        _isBatchDialogOpen.value = true
    }

    fun closeBatchDialog() {
        _isBatchDialogOpen.value = false
    }

    fun setBatchQualityPreset(preset: BatchQualityPreset) {
        _batchQualityPreset.value = preset
        // Re-apply preset to all already resolved items
        _batchItems.value = _batchItems.value.map { item ->
            if (item.metadata != null && item.metadata.availableFormats.isNotEmpty()) {
                val newOption = pickOptionForPreset(item.metadata.availableFormats, preset)
                item.copy(selectedOption = newOption)
            } else item
        }
    }

    private var queueBatchJob: kotlinx.coroutines.Job? = null

    fun cancelQueueBatchProcessing() {
        queueBatchJob?.cancel()
        _isQueueBatchProcessing.value = false
        _queueBatchStatusMessage.value = "Batch processing cancelled."
        viewModelScope.launch {
            delay(2500)
            _queueBatchStatusMessage.value = null
        }
    }

    /**
     * Directly processes multiple video URLs at once for the Queue Manager:
     * Parses all URLs (multi-line, comma, or space separated), avoids duplicates,
     * resolves video metadata with parallel workers, applies quality preset,
     * and enqueues them immediately into the active download queue!
     */
    fun enqueueBatchUrlsDirectly(
        rawText: String,
        preset: BatchQualityPreset = _batchQualityPreset.value,
        onComplete: ((total: Int, enqueued: Int, duplicates: Int) -> Unit)? = null
    ) {
        val stats = ClipboardHelper.extractAllUniversalUrlsWithStats(rawText)
        val extractedUrls = stats.uniqueUrls
        if (extractedUrls.isEmpty()) {
            onComplete?.invoke(0, 0, stats.duplicatesCount)
            return
        }

        if (!NetworkHelper.isNetworkAvailable(app)) {
            _queueBatchStatusMessage.value = "ইন্টারনেট সংযোগ নেই। নেটওয়ার্ক চেক করুন।"
            viewModelScope.launch {
                delay(3000)
                _queueBatchStatusMessage.value = null
            }
            onComplete?.invoke(extractedUrls.size, 0, stats.duplicatesCount)
            return
        }

        queueBatchJob?.cancel()
        queueBatchJob = viewModelScope.launch {
            _isQueueBatchProcessing.value = true
            _queueBatchStatusMessage.value = "Initializing batch queue for ${extractedUrls.size} links..."

            val existingQueueUrls = queueDownloads.value.map { it.originalVideoUrl.trim().lowercase() }.toSet()
            val newUrlsToProcess = extractedUrls.filter { it.trim().lowercase() !in existingQueueUrls }
            val queueDuplicates = extractedUrls.size - newUrlsToProcess.size

            if (newUrlsToProcess.isEmpty()) {
                _isQueueBatchProcessing.value = false
                _queueBatchStatusMessage.value = "All $queueDuplicates links are already in the download queue."
                delay(3000)
                _queueBatchStatusMessage.value = null
                onComplete?.invoke(extractedUrls.size, 0, stats.duplicatesCount + queueDuplicates)
                return@launch
            }

            var enqueuedCount = 0
            var processedCount = 0
            val total = newUrlsToProcess.size
            val semaphore = Semaphore(3)

            coroutineScope {
                val jobs = newUrlsToProcess.map { url ->
                    async {
                        semaphore.withPermit {
                            val result = videoRepo.analyzeVideoUrl(url)
                            when (result) {
                                is VideoAnalysisResult.Success -> {
                                    val option = pickOptionForPreset(result.metadata.availableFormats, preset)
                                    if (option != null) {
                                        downloadManager.enqueueDownload(result.metadata, option)
                                        synchronized(this@MainViewModel) {
                                            enqueuedCount++
                                        }
                                    }
                                }
                                is VideoAnalysisResult.Error -> {
                                    // Continues with remaining batch items
                                }
                            }
                            synchronized(this@MainViewModel) {
                                processedCount++
                                _queueBatchStatusMessage.value = "Processed $processedCount/$total links ($enqueuedCount enqueued)..."
                            }
                        }
                    }
                }
                jobs.awaitAll()
            }

            _isQueueBatchProcessing.value = false
            _queueBatchStatusMessage.value = "✨ $enqueuedCount of $total videos added to queue!"
            if (app.userSettings.hapticFeedbackEnabled.value) {
                com.example.util.HapticFeedbackHelper.performDownloadCompleteHaptic(app)
            }
            onComplete?.invoke(extractedUrls.size, enqueuedCount, stats.duplicatesCount + queueDuplicates)
            delay(4000)
            _queueBatchStatusMessage.value = null
        }
    }

    fun addBatchUrlsFromText(rawText: String) {
        val extracted = ClipboardHelper.extractAllUniversalUrls(rawText)
        if (extracted.isEmpty()) return
        val currentUrls = _batchItems.value.map { it.originalUrl.trim().lowercase() }.toSet()
        val duplicates = extracted.count { it.trim().lowercase() in currentUrls }
        _batchDuplicatesCount.value = duplicates

        val newItems = extracted
            .filter { it.trim().lowercase() !in currentUrls }
            .map { url -> BatchUrlItem(originalUrl = url.trim()) }
        if (newItems.isNotEmpty()) {
            _batchItems.value = _batchItems.value + newItems
        }
    }

    fun importBatchUrlsFromUri(uri: Uri, autoAnalyze: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = app.contentResolver.openInputStream(uri) ?: return@launch
                val text = inputStream.bufferedReader().use { it.readText() }
                addBatchUrlsFromText(text)
                if (autoAnalyze) {
                    analyzeBatchUrls()
                }
            } catch (e: Exception) {
                // Ignore parsing errors
            }
        }
    }

    /**
     * Pastes multiple video URLs and automatically parses them into the queue.
     */
    fun pasteAndAutoParseBatch(
        rawText: String,
        autoEnqueue: Boolean = false,
        onComplete: ((Int) -> Unit)? = null
    ) {
        val extracted = ClipboardHelper.extractAllUniversalUrls(rawText)
        if (extracted.isEmpty()) return
        addBatchUrlsFromText(rawText)
        openBatchDialog()

        if (!NetworkHelper.isNetworkAvailable(app)) {
            _batchItems.value = _batchItems.value.map { item ->
                if (item.status == BatchItemStatus.IDLE) {
                    item.copy(status = BatchItemStatus.ERROR, errorMessage = "ইন্টারনেট সংযোগ নেই।")
                } else item
            }
            return
        }

        viewModelScope.launch {
            _isBatchAnalyzing.value = true
            val itemsToProcess = _batchItems.value.filter {
                it.status == BatchItemStatus.IDLE || it.status == BatchItemStatus.ERROR
            }
            val targetIds = itemsToProcess.map { it.id }.toSet()
            _batchItems.value = _batchItems.value.map { item ->
                if (item.id in targetIds) item.copy(status = BatchItemStatus.ANALYZING, errorMessage = null) else item
            }

            val semaphore = Semaphore(3)
            var enqueuedCount = 0
            val jobs = itemsToProcess.map { item ->
                async {
                    semaphore.withPermit {
                        val result = videoRepo.analyzeVideoUrl(item.originalUrl)
                        when (result) {
                            is VideoAnalysisResult.Success -> {
                                val option = pickOptionForPreset(
                                    result.metadata.availableFormats,
                                    _batchQualityPreset.value
                                )
                                if (autoEnqueue && option != null) {
                                    downloadManager.enqueueDownload(result.metadata, option)
                                    enqueuedCount++
                                    updateBatchItem(item.id) {
                                        it.copy(
                                            status = BatchItemStatus.ENQUEUED,
                                            metadata = result.metadata,
                                            selectedOption = option,
                                            errorMessage = null
                                        )
                                    }
                                } else {
                                    updateBatchItem(item.id) {
                                        it.copy(
                                            status = BatchItemStatus.READY,
                                            metadata = result.metadata,
                                            selectedOption = option,
                                            errorMessage = null
                                        )
                                    }
                                }
                            }
                            is VideoAnalysisResult.Error -> {
                                updateBatchItem(item.id) {
                                    it.copy(
                                        status = BatchItemStatus.ERROR,
                                        errorMessage = result.userFriendlyMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
            jobs.awaitAll()
            _isBatchAnalyzing.value = false
            onComplete?.invoke(enqueuedCount)
        }
    }

    fun removeBatchItem(id: String) {
        _batchItems.value = _batchItems.value.filter { it.id != id }
    }

    fun clearBatchItems() {
        _batchItems.value = emptyList()
    }

    fun toggleBatchItemSelection(id: String) {
        _batchItems.value = _batchItems.value.map {
            if (it.id == id) it.copy(isSelected = !it.isSelected) else it
        }
    }

    fun setAllBatchItemsSelection(selectAll: Boolean) {
        _batchItems.value = _batchItems.value.map { it.copy(isSelected = selectAll) }
    }

    fun setBatchItemOption(itemId: String, option: MediaQualityOption) {
        _batchItems.value = _batchItems.value.map {
            if (it.id == itemId) it.copy(selectedOption = option) else it
        }
    }

    fun analyzeBatchUrls() {
        val itemsToAnalyze = _batchItems.value.filter {
            it.status == BatchItemStatus.IDLE || it.status == BatchItemStatus.ERROR
        }
        if (itemsToAnalyze.isEmpty()) return

        if (!NetworkHelper.isNetworkAvailable(app)) {
            _batchItems.value = _batchItems.value.map { item ->
                if (item.status == BatchItemStatus.IDLE || item.status == BatchItemStatus.ERROR) {
                    item.copy(status = BatchItemStatus.ERROR, errorMessage = "ইন্টারনেট সংযোগ নেই।")
                } else item
            }
            return
        }

        viewModelScope.launch {
            _isBatchAnalyzing.value = true
            // Mark targeted items as ANALYZING
            val targetIds = itemsToAnalyze.map { it.id }.toSet()
            _batchItems.value = _batchItems.value.map { item ->
                if (item.id in targetIds) {
                    item.copy(status = BatchItemStatus.ANALYZING, errorMessage = null)
                } else item
            }

            val semaphore = Semaphore(3) // Up to 3 parallel requests to prevent API throttling
            val jobs = itemsToAnalyze.map { item ->
                async {
                    semaphore.withPermit {
                        val result = videoRepo.analyzeVideoUrl(item.originalUrl)
                        when (result) {
                            is VideoAnalysisResult.Success -> {
                                val option = pickOptionForPreset(
                                    result.metadata.availableFormats,
                                    _batchQualityPreset.value
                                )
                                updateBatchItem(item.id) {
                                    it.copy(
                                        status = BatchItemStatus.READY,
                                        metadata = result.metadata,
                                        selectedOption = option,
                                        errorMessage = null
                                    )
                                }
                            }
                            is VideoAnalysisResult.Error -> {
                                updateBatchItem(item.id) {
                                    it.copy(
                                        status = BatchItemStatus.ERROR,
                                        errorMessage = result.userFriendlyMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }

            jobs.awaitAll()
            _isBatchAnalyzing.value = false
        }
    }

    private fun updateBatchItem(id: String, transform: (BatchUrlItem) -> BatchUrlItem) {
        _batchItems.value = _batchItems.value.map {
            if (it.id == id) transform(it) else it
        }
    }

    private fun pickOptionForPreset(
        options: List<MediaQualityOption>,
        preset: BatchQualityPreset
    ): MediaQualityOption? {
        if (options.isEmpty()) return null
        return when (preset) {
            BatchQualityPreset.BEST_VIDEO -> {
                options.firstOrNull { it.mediaType == MediaType.VIDEO } ?: options.first()
            }
            BatchQualityPreset.STANDARD_VIDEO -> {
                options.firstOrNull {
                    it.mediaType == MediaType.VIDEO &&
                            (it.quality.contains("720", ignoreCase = true) ||
                             it.quality.contains("480", ignoreCase = true) ||
                             it.quality.contains("360", ignoreCase = true) ||
                             it.quality.contains("SD", ignoreCase = true))
                } ?: options.firstOrNull { it.mediaType == MediaType.VIDEO } ?: options.first()
            }
            BatchQualityPreset.AUDIO_ONLY -> {
                options.firstOrNull { it.mediaType == MediaType.AUDIO } ?: options.last()
            }
        }
    }

    fun queueBatchDownloads(onComplete: (count: Int) -> Unit = {}) {
        val readyItems = _batchItems.value.filter {
            it.isSelected && it.status == BatchItemStatus.READY && it.metadata != null && it.selectedOption != null
        }
        if (readyItems.isEmpty()) return

        viewModelScope.launch {
            for (item in readyItems) {
                val meta = item.metadata ?: continue
                val opt = item.selectedOption ?: continue
                downloadManager.enqueueDownload(meta, opt)
                updateBatchItem(item.id) { it.copy(status = BatchItemStatus.ENQUEUED) }
            }
            onComplete(readyItems.size)
        }
    }

    /**
     * One-Tap DOWNLOAD ALL:
     * Queues all ready items and automatically resolves & queues any pending unanalyzed items.
     */
    fun downloadAllBatch(onComplete: (count: Int) -> Unit = {}) {
        val selectedItems = _batchItems.value.filter { it.isSelected }
        if (selectedItems.isEmpty()) {
            onComplete(0)
            return
        }

        viewModelScope.launch {
            val readyItems = selectedItems.filter { it.status == BatchItemStatus.READY && it.metadata != null && it.selectedOption != null }
            var enqueuedCount = 0

            for (item in readyItems) {
                val meta = item.metadata ?: continue
                val opt = item.selectedOption ?: continue
                downloadManager.enqueueDownload(meta, opt)
                updateBatchItem(item.id) { it.copy(status = BatchItemStatus.ENQUEUED) }
                enqueuedCount++
            }

            val pendingItems = selectedItems.filter { it.status == BatchItemStatus.IDLE || it.status == BatchItemStatus.ERROR }
            if (pendingItems.isNotEmpty()) {
                _isBatchAnalyzing.value = true
                val semaphore = Semaphore(3)
                val jobs = pendingItems.map { item ->
                    async {
                        semaphore.withPermit {
                            val result = videoRepo.analyzeVideoUrl(item.originalUrl)
                            when (result) {
                                is VideoAnalysisResult.Success -> {
                                    val option = pickOptionForPreset(
                                        result.metadata.availableFormats,
                                        _batchQualityPreset.value
                                    )
                                    if (option != null) {
                                        downloadManager.enqueueDownload(result.metadata, option)
                                        enqueuedCount++
                                        updateBatchItem(item.id) {
                                            it.copy(
                                                status = BatchItemStatus.ENQUEUED,
                                                metadata = result.metadata,
                                                selectedOption = option,
                                                errorMessage = null
                                            )
                                        }
                                    }
                                }
                                is VideoAnalysisResult.Error -> {
                                    updateBatchItem(item.id) {
                                        it.copy(
                                            status = BatchItemStatus.ERROR,
                                            errorMessage = result.userFriendlyMessage
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                jobs.awaitAll()
                _isBatchAnalyzing.value = false
            }

            onComplete(enqueuedCount)
        }
    }

    // Setting modifiers
    fun setTheme(newTheme: AppTheme) = app.userSettings.setTheme(newTheme)
    fun setWifiOnly(enabled: Boolean) = app.userSettings.setWifiOnly(enabled)
    fun setAutoDetectClipboard(enabled: Boolean) = app.userSettings.setAutoDetectClipboard(enabled)
    fun setNotificationsEnabled(enabled: Boolean) = app.userSettings.setNotificationsEnabled(enabled)
    fun setHapticFeedbackEnabled(enabled: Boolean) = app.userSettings.setHapticFeedbackEnabled(enabled)
    fun setAutoRetryOnNetwork(enabled: Boolean) = app.userSettings.setAutoRetryOnNetwork(enabled)
    fun setAutoStartDownload(enabled: Boolean) = app.userSettings.setAutoStartDownload(enabled)
    fun setLanguage(lang: String) = app.userSettings.setLanguage(lang)
    fun setMaxConcurrentDownloads(count: Int) = app.userSettings.setMaxConcurrentDownloads(count)
    fun setDownloadAcceleration(enabled: Boolean) = app.userSettings.setDownloadAcceleration(enabled)
    fun setBufferSizeKb(sizeKb: Int) = app.userSettings.setBufferSizeKb(sizeKb)
    fun setAutoScanMedia(enabled: Boolean) = app.userSettings.setAutoScanMedia(enabled)
    fun setDefaultVideoQuality(quality: String) = app.userSettings.setDefaultVideoQuality(quality)
    fun setDefaultAudioQuality(quality: String) = app.userSettings.setDefaultAudioQuality(quality)
    fun setDefaultDownloadFormat(format: String) = app.userSettings.setDefaultDownloadFormat(format)
    fun setBackgroundPlayback(enabled: Boolean) = app.userSettings.setBackgroundPlayback(enabled)
    fun setScreenOffPlayback(enabled: Boolean) = app.userSettings.setScreenOffPlayback(enabled)
    fun setLockScreenControls(enabled: Boolean) = app.userSettings.setLockScreenControls(enabled)
    fun setNotificationControls(enabled: Boolean) = app.userSettings.setNotificationControls(enabled)
    fun setGestureControls(enabled: Boolean) = app.userSettings.setGestureControls(enabled)
    fun setGestureControlsEnabled(enabled: Boolean) = app.userSettings.setGestureControls(enabled)
    fun setPipEnabled(enabled: Boolean) = app.userSettings.setPipEnabled(enabled)
    fun setDefaultPlaybackSpeed(speed: Float) = app.userSettings.setDefaultPlaybackSpeed(speed)
    fun setResumePlaybackOnLaunch(enabled: Boolean) = app.userSettings.setResumePlaybackOnLaunch(enabled)
    fun setAllowMobileData(enabled: Boolean) = app.userSettings.setAllowMobileData(enabled)
    fun setVolumeGestureEnabled(enabled: Boolean) = app.userSettings.setVolumeGestureEnabled(enabled)
    fun setAutoSubtitles(enabled: Boolean) = app.userSettings.setAutoSubtitles(enabled)
    fun setDefaultAudioTrack(track: String) = app.userSettings.setDefaultAudioTrack(track)
    fun setRepeatModePref(mode: String) = app.userSettings.setRepeatModePref(mode)
    fun setShuffleModePref(enabled: Boolean) = app.userSettings.setShuffleModePref(enabled)
    fun setDefaultSleepTimerMinutes(mins: Int) = app.userSettings.setDefaultSleepTimerMinutes(mins)
    fun setAutoPlayNext(enabled: Boolean) = app.userSettings.setAutoPlayNext(enabled)
    fun setWifiStreamQuality(qualityCode: String) = app.userSettings.setWifiStreamQuality(qualityCode)
    fun setMobileStreamQuality(qualityCode: String) = app.userSettings.setMobileStreamQuality(qualityCode)
    fun recordWatchHistory(item: FeedVideoItem) = app.userSettings.recordWatchHistory(item)
    fun removeWatchHistoryItem(videoId: String) = app.userSettings.removeWatchHistoryItem(videoId)
    fun clearWatchHistory() = app.userSettings.clearWatchHistory()
    fun toggleFavoriteVideo(item: FeedVideoItem): Boolean = app.userSettings.toggleFavoriteVideo(item)
    fun removeFavoriteVideo(videoId: String) = app.userSettings.removeFavoriteVideo(videoId)
    fun setLockscreenControls(enabled: Boolean) = app.userSettings.setLockScreenControls(enabled)

    // ==========================================
    // GitHub & Server In-App Update Engine Methods
    // ==========================================

    private var isCheckingUpdates = false

    fun checkForUpdatesOnForeground() {
        val now = System.currentTimeMillis()
        // Re-check silently at most once every 30s after a successful check (retries immediately if last check failed)
        if (lastUpdateCheckTimeMs > 0L && now - lastUpdateCheckTimeMs < 30 * 1000L) return
        checkForUpdates(silent = true)
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (isCheckingUpdates) return
        isCheckingUpdates = true
        viewModelScope.launch {
            if (!silent) {
                _updateCheckState.value = UpdateCheckState.Checking
            }
            try {
                updateRepo.fetchUpdateInfo().fold(
                    onSuccess = { updateInfo ->
                        lastUpdateCheckTimeMs = System.currentTimeMillis()
                        val isAvailable = updateRepo.isUpdateAvailable(updateInfo)
                        if (isAvailable) {
                            _availableUpdateInfo.value = updateInfo
                            _updateCheckState.value = UpdateCheckState.UpdateAvailable(updateInfo)
                            _isUpdateBannerVisible.value = true

                            val versionKey = "${updateInfo.latestVersionName}_${updateInfo.latestVersionCode}"
                            if (!silent || lastAutoPromptedVersion != versionKey) {
                                lastAutoPromptedVersion = versionKey
                                _isUpdateDialogVisible.value = true
                            }
                        } else {
                            val currentVer = com.example.util.AppConfig.getDisplayVersion(app)
                            _availableUpdateInfo.value = null
                            _updateCheckState.value = UpdateCheckState.LatestVersionInstalled(currentVer)
                            _isUpdateBannerVisible.value = false
                            if (silent) {
                                _isUpdateDialogVisible.value = false
                            } else {
                                android.widget.Toast.makeText(
                                    app,
                                    "আপনার অ্যাপটি সর্বশেষ ভার্সনে আছে (v$currentVer)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onFailure = { error ->
                        // Allow immediate retry on next foreground resume
                        lastUpdateCheckTimeMs = 0L
                        if (!silent) {
                            val msg = error.localizedMessage ?: "আপডেট চেক করা যায়নি"
                            _updateCheckState.value = UpdateCheckState.Error(msg)
                            android.widget.Toast.makeText(app, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } finally {
                isCheckingUpdates = false
            }
        }
    }

    fun openUpdateDownloadPage(preferReleasePage: Boolean = false) {
        val updateInfo = _availableUpdateInfo.value
        val primary = when {
            updateInfo == null -> com.example.util.AppConfig.GITHUB_RELEASES_PAGE_URL
            preferReleasePage && updateInfo.releasePageUrl.isNotBlank() -> updateInfo.releasePageUrl
            updateInfo.apkDownloadUrl.isNotBlank() -> updateInfo.apkDownloadUrl
            updateInfo.releasePageUrl.isNotBlank() -> updateInfo.releasePageUrl
            else -> com.example.util.AppConfig.GITHUB_RELEASES_PAGE_URL
        }
        val fallback = updateInfo?.releasePageUrl?.ifBlank { com.example.util.AppConfig.GITHUB_RELEASES_PAGE_URL }
            ?: com.example.util.AppConfig.GITHUB_RELEASES_PAGE_URL
        val opened = updateRepo.openUpdatePage(primary, fallback)
        if (!opened) {
            android.widget.Toast.makeText(
                app,
                "Could not open browser for update link",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun startUpdateDownload() {
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return
        val updateInfo = _availableUpdateInfo.value ?: return
        if (updateInfo.apkDownloadUrl.isBlank()) return

        viewModelScope.launch {
            updateRepo.downloadApk(
                downloadUrl = updateInfo.apkDownloadUrl,
                targetVersionName = updateInfo.latestVersionName
            ).collect { state ->
                _updateDownloadState.value = state
                if (state is UpdateDownloadState.Completed) {
                    // Auto attempt install trigger
                    updateRepo.installApk(state.apkFilePath)
                }
            }
        }
    }

    fun installDownloadedApk() {
        val state = _updateDownloadState.value
        if (state is UpdateDownloadState.Completed) {
            updateRepo.installApk(state.apkFilePath)
        }
    }

    fun dismissUpdateDialog() {
        _isUpdateDialogVisible.value = false
    }

    fun dismissUpdateBanner() {
        _isUpdateBannerVisible.value = false
    }

    fun openUpdateDialog() {
        if (_availableUpdateInfo.value != null) {
            _isUpdateDialogVisible.value = true
        }
    }

    fun resetUpdateCheckStatus() {
        _updateCheckState.value = UpdateCheckState.Idle
    }

    // ==========================================
    // One-Click Thumbnail Downloader
    // ==========================================
    private val _thumbnailDownloadState = MutableStateFlow<ThumbnailDownloadState>(ThumbnailDownloadState.Idle)
    val thumbnailDownloadState = _thumbnailDownloadState.asStateFlow()

    fun downloadThumbnail(context: android.content.Context, url: String) {
        if (url.isBlank()) {
            _thumbnailDownloadState.value = ThumbnailDownloadState.Error("Please enter or paste a valid link")
            return
        }
        _thumbnailDownloadState.value = ThumbnailDownloadState.Loading
        viewModelScope.launch {
            val result = com.example.media.ThumbnailDownloader.downloadThumbnail(context, url)
            result.fold(
                onSuccess = { (fileName, uri) ->
                    _thumbnailDownloadState.value = ThumbnailDownloadState.Success(
                        fileName = fileName,
                        savedUri = uri
                    )
                },
                onFailure = { error ->
                    _thumbnailDownloadState.value = ThumbnailDownloadState.Error(
                        error.localizedMessage ?: "Failed to extract thumbnail"
                    )
                }
            )
        }
    }

    fun resetThumbnailState() {
        _thumbnailDownloadState.value = ThumbnailDownloadState.Idle
    }

    fun cleanTitleWithAi(rawTitle: String, onCleaned: (String) -> Unit) {
        viewModelScope.launch {
            _isAiTitleCleaning.value = true
            when (val res = aiRepo.cleanVideoTitle(rawTitle)) {
                is AiResult.Success -> {
                    _isAiTitleCleaning.value = false
                    onCleaned(res.data)
                }
                is AiResult.Error -> {
                    _isAiTitleCleaning.value = false
                }
            }
        }
    }

    fun summarizeVideoWithAi(title: String, author: String? = null, platform: String? = null) {
        viewModelScope.launch {
            _isAiSummaryLoading.value = true
            _aiSummaryError.value = null
            when (val res = aiRepo.summarizeVideo(title, author, platform)) {
                is AiResult.Success -> {
                    _aiSummary.value = res.data
                    _isAiSummaryLoading.value = false
                }
                is AiResult.Error -> {
                    _aiSummaryError.value = res.message
                    _isAiSummaryLoading.value = false
                }
            }
        }
    }

    fun clearAiSummary() {
        _aiSummary.value = null
        _aiSummaryError.value = null
        _isAiSummaryLoading.value = false
    }

    fun sendAiChatMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = AiChatMessage(text = text.trim(), isUser = true)
        _aiChatMessages.value = _aiChatMessages.value + userMsg
        viewModelScope.launch {
            _isAiChatLoading.value = true
            when (val res = aiRepo.queryDeepSeek(text.trim())) {
                is AiResult.Success -> {
                    _isAiChatLoading.value = false
                    val aiMsg = AiChatMessage(text = res.data, isUser = false)
                    _aiChatMessages.value = _aiChatMessages.value + aiMsg
                }
                is AiResult.Error -> {
                    _isAiChatLoading.value = false
                    val errorMsg = AiChatMessage(text = "⚠️ ${res.message}", isUser = false)
                    _aiChatMessages.value = _aiChatMessages.value + errorMsg
                }
            }
        }
    }

    fun clearAiChat() {
        _aiChatMessages.value = emptyList()
        _isAiChatLoading.value = false
    }

    fun getAiCoverArtUrl(title: String): String {
        return aiImageRepo.buildCoverArtUrl(title)
    }

    // On-device yt-dlp / FFmpeg / aria2c engine status & updates
    val engineState: StateFlow<com.example.data.remote.OnDeviceEngineState> =
        com.example.data.remote.OnDeviceVideoEngine.engineState

    fun updateVideoEngine(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = com.example.data.remote.OnDeviceVideoEngine.updateEngine(app)
            result.fold(
                onSuccess = { msg -> onResult(msg) },
                onFailure = { err -> onResult(err.localizedMessage ?: "Built-in engine is active. Try updating later.") }
            )
        }
    }
}

sealed class ThumbnailDownloadState {
    object Idle : ThumbnailDownloadState()
    object Loading : ThumbnailDownloadState()
    data class Success(val fileName: String, val savedUri: android.net.Uri) : ThumbnailDownloadState()
    data class Error(val message: String) : ThumbnailDownloadState()
}
