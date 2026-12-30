package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.DownloadStatus
import com.example.ui.MainViewModel
import com.example.ui.components.AppHeader
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.FloatingUpdateBanner
import com.example.ui.navigation.Screen
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.DownloaderScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.FloatingNavBackground
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.isAppDarkTheme
import com.example.util.PermissionManager

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            val appTheme by viewModel.theme.collectAsStateWithLifecycle()
            var missingPermissions by remember {
                mutableStateOf(PermissionManager.getMissingPermissions(this@MainActivity))
            }

            // Centralized Multiple Permissions Launcher (Storage, Media, Notifications)
            val permissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { _ ->
                missingPermissions = PermissionManager.getMissingPermissions(this@MainActivity)
            }

            // On initial launch, check and prompt for any ungranted permissions
            LaunchedEffect(Unit) {
                val missing = PermissionManager.getMissingPermissions(this@MainActivity)
                missingPermissions = missing
                if (missing.isNotEmpty()) {
                    permissionsLauncher.launch(missing.toTypedArray())
                }

                // Safely start Telegram Bot foreground service while app is in the foreground (Android 12-15+ safe)
                val app = applicationContext as? SmartDownloaderApplication
                if (app != null && app.userSettings.telegramBotEnabled.value && app.userSettings.telegramRunInBackground.value) {
                    com.example.service.TelegramBotForegroundService.start(this@MainActivity)
                }
            }

            // Check permissions and clipboard every time app enters ON_RESUME lifecycle
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val missing = PermissionManager.getMissingPermissions(this@MainActivity)
                        missingPermissions = missing
                        viewModel.checkClipboard(postNotificationIfApplicable = false)
                        viewModel.checkForUpdatesOnForeground()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            MyApplicationTheme(appTheme = appTheme) {
                MainAppContent(
                    viewModel = viewModel,
                    missingPermissions = missingPermissions,
                    onRequestPermissions = {
                        val missing = PermissionManager.getMissingPermissions(this@MainActivity)
                        if (missing.isNotEmpty()) {
                            permissionsLauncher.launch(missing.toTypedArray())
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkClipboard(postNotificationIfApplicable = false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            viewModel.checkClipboard(postNotificationIfApplicable = false)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        if (intent == null) return

        when (intent.action) {
            android.content.Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val sharedText = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        viewModel.handleIncomingSharedUrl(sharedText, autoAnalyze = true)
                    }
                }
            }
            android.content.Intent.ACTION_SEND_MULTIPLE -> {
                val stringList = intent.getStringArrayListExtra(android.content.Intent.EXTRA_TEXT)
                if (!stringList.isNullOrEmpty()) {
                    viewModel.handleIncomingSharedUrls(stringList, autoAnalyze = true)
                }
            }
            com.example.data.downloader.NotificationHelper.ACTION_OPEN -> {
                val playPath = intent.getStringExtra(com.example.data.downloader.NotificationHelper.EXTRA_PLAY_FILE_PATH)
                if (!playPath.isNullOrBlank()) {
                    val playTitle = intent.getStringExtra(com.example.data.downloader.NotificationHelper.EXTRA_PLAY_TITLE)
                        ?.takeIf { it.isNotBlank() } ?: java.io.File(playPath).nameWithoutExtension.ifBlank { "Downloaded Media" }
                    val mediaTypeName = intent.getStringExtra(com.example.data.downloader.NotificationHelper.EXTRA_PLAY_MEDIA_TYPE)
                    val mediaType = if (mediaTypeName.equals("AUDIO", ignoreCase = true)) {
                        com.example.data.model.MediaType.AUDIO
                    } else {
                        com.example.data.model.MediaType.VIDEO
                    }
                    val resolvedUri = com.example.util.MediaStoreHelper.resolvePlayableUri(this, playPath, mediaType)
                        ?: android.net.Uri.parse(playPath)
                    val track = com.example.media.MediaTrack(
                        id = "notif_${playPath.hashCode()}",
                        title = playTitle,
                        artist = "Smart Downloader",
                        album = if (mediaType == com.example.data.model.MediaType.AUDIO) "Audio Downloads" else "Video Downloads",
                        mediaUri = resolvedUri,
                        filePath = playPath,
                        durationMs = 0L,
                        mediaType = mediaType,
                        folderName = "Downloads",
                        sizeBytes = if (resolvedUri.scheme == "file") java.io.File(playPath).length() else 0L,
                        dateAdded = System.currentTimeMillis()
                    )
                    com.example.service.MediaPlaybackService.startServiceAndPlay(this, track, listOf(track))
                }
            }
            android.content.Intent.ACTION_VIEW -> {
                val detectedUrlExtra = intent.getStringExtra(com.example.data.downloader.NotificationHelper.EXTRA_DETECTED_URL)
                if (!detectedUrlExtra.isNullOrBlank()) {
                    val autoAnalyze = intent.getBooleanExtra(com.example.data.downloader.NotificationHelper.EXTRA_AUTO_ANALYZE, true)
                    viewModel.handleIncomingSharedUrl(detectedUrlExtra, autoAnalyze = autoAnalyze)
                } else {
                    val dataUri = intent.data?.toString()
                    if (!dataUri.isNullOrBlank()) {
                        viewModel.handleIncomingSharedUrl(dataUri, autoAnalyze = true)
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppContent(
    viewModel: MainViewModel,
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val queueDownloads by viewModel.queueDownloads.collectAsStateWithLifecycle()
    val favoriteDownloads by viewModel.favoriteDownloads.collectAsStateWithLifecycle()
    val activeDownloadingCount = queueDownloads.count { it.status == DownloadStatus.DOWNLOADING }

    val isUpdateDialogVisible by viewModel.isUpdateDialogVisible.collectAsStateWithLifecycle()
    val isUpdateBannerVisible by viewModel.isUpdateBannerVisible.collectAsStateWithLifecycle()
    val availableUpdateInfo by viewModel.availableUpdateInfo.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val browserUrl by viewModel.browserUrl.collectAsStateWithLifecycle()
    val browserLaunchToken by viewModel.browserLaunchToken.collectAsStateWithLifecycle()
    val youtubePlayerUrl by viewModel.youtubePlayerUrl.collectAsStateWithLifecycle()
    val youtubePlayerInitialItem by viewModel.youtubePlayerInitialItem.collectAsStateWithLifecycle()
    val quickDownloadState by viewModel.quickDownloadState.collectAsStateWithLifecycle()
    val hasFullscreenOverlay = browserUrl != null || youtubePlayerUrl != null

    val screens = listOf(
        Screen.HOME,
        Screen.DOWNLOADER,
        Screen.PLAYER,
        Screen.SETTINGS
    )

    // Background playback state from MediaPlaybackService
    val currentTrack by com.example.service.MediaPlaybackService.currentTrack.collectAsStateWithLifecycle()
    val playbackRequestToken by com.example.service.MediaPlaybackService.playbackRequestToken.collectAsStateWithLifecycle()
    val isPlaying by com.example.service.MediaPlaybackService.isPlayingState.collectAsStateWithLifecycle()
    val currentPositionMs by com.example.service.MediaPlaybackService.currentPositionMs.collectAsStateWithLifecycle()
    val totalDurationMs by com.example.service.MediaPlaybackService.durationMs.collectAsStateWithLifecycle()

    // Persistent video modal state that survives screen lock/unlock and orientation changes
    var isVideoPlayerDismissed by rememberSaveable { mutableStateOf(false) }
    var isAudioSheetOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(youtubePlayerUrl) {
        if (youtubePlayerUrl != null) {
            // Avoid overlapping audio with any offline MediaPlaybackService track
            com.example.service.MediaPlaybackService.instance?.pause()
        }
    }

    LaunchedEffect(currentTrack?.id, playbackRequestToken) {
        val trk = currentTrack
        if (trk != null && playbackRequestToken > 0L) {
            if (trk.mediaType == com.example.data.model.MediaType.VIDEO) {
                isVideoPlayerDismissed = false
                isAudioSheetOpen = false
            } else {
                isAudioSheetOpen = true
            }
        } else if (trk == null) {
            isAudioSheetOpen = false
        }
    }

    val activeVideoTrack = if (!isVideoPlayerDismissed && currentTrack?.mediaType == com.example.data.model.MediaType.VIDEO) {
        currentTrack
    } else null

    if (activeVideoTrack != null) {
        // True Edge-to-Edge Pure Video Player (Zero background UI, Zero Scaffold leak, Immersive OLED canvas)
        com.example.ui.components.FullscreenVideoPlayerDialog(
            track = activeVideoTrack,
            onDismiss = {
                isVideoPlayerDismissed = true
                com.example.service.MediaPlaybackService.instance?.pause()
            },
            onShare = {
                com.example.util.FileUtils.shareFile(
                    context = context,
                    filePath = activeVideoTrack.filePath ?: activeVideoTrack.mediaUri.toString(),
                    title = activeVideoTrack.title,
                    mediaType = activeVideoTrack.mediaType
                )
            }
        )
    } else {
        val isSubScreen = currentRoute == Screen.BOT.route || currentRoute == Screen.ABOUT.route

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = com.example.ui.theme.ElegantDarkBg,
            topBar = {
                if (currentRoute != Screen.HOME.route) {
                    AppHeader(
                        title = when (currentRoute) {
                            Screen.PLAYER.route -> "My Files"
                            Screen.DOWNLOADER.route -> "Downloads"
                            Screen.BOT.route -> "Bot Control"
                            Screen.SETTINGS.route -> "Settings"
                            Screen.ABOUT.route -> "About & Developer"
                            else -> "Smart Downloader"
                        },
                        subtitle = when (currentRoute) {
                            Screen.PLAYER.route -> "Offline Audio & Video Library"
                            Screen.DOWNLOADER.route -> "Queue & Saved Media"
                            Screen.BOT.route -> "Quick Toggle"
                            else -> null
                        },
                        onBackClick = if (isSubScreen) {
                            { navController.popBackStack() }
                        } else null,
                        onBotClick = null,
                        isBotActive = false,
                        onSettingsClick = if (!isSubScreen && currentRoute != Screen.SETTINGS.route) {
                            {
                                navController.navigate(Screen.SETTINGS.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        } else null
                    )
                }
            },
            bottomBar = {
                if (!hasFullscreenOverlay) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Persistent Mini Player Bar above Navigation
                        com.example.ui.components.MiniPlayerBar(
                            track = currentTrack,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPositionMs,
                            durationMs = totalDurationMs,
                            onPlayPause = {
                                val svc = com.example.service.MediaPlaybackService.instance
                                if (isPlaying) svc?.pause() else svc?.resume()
                            },
                            onSkipPrevious = {
                                com.example.service.MediaPlaybackService.instance?.skipToPrevious()
                            },
                            onSkipNext = {
                                com.example.service.MediaPlaybackService.instance?.skipToNext()
                            },
                            onClose = {
                                com.example.service.MediaPlaybackService.stopPlaybackService(context)
                            },
                            onClick = {
                                val active = currentTrack
                                if (active?.mediaType == com.example.data.model.MediaType.VIDEO) {
                                    isVideoPlayerDismissed = false
                                } else if (active != null) {
                                    isAudioSheetOpen = true
                                }
                            }
                        )

                        if (!isSubScreen) {
                            FloatingPillBottomBar(
                                screens = screens,
                                currentRoute = currentRoute,
                                activeDownloadingCount = activeDownloadingCount,
                                onSelectScreen = { screen ->
                                    if (currentRoute != screen.route) {
                                        navController.navigate(screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Missing Permission Reminder Banner
                AnimatedVisibility(
                    visible = missingPermissions.isNotEmpty(),
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(300))
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("permission_missing_banner"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WarningAmber.copy(alpha = 0.14f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = "Permission Alert",
                                        tint = WarningAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permissions Needed",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = ElegantTextPrimary
                                    )
                                )
                                Text(
                                    text = "Allow storage & notification access for background downloads.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = ElegantTextSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onRequestPermissions()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantLavender,
                                    contentColor = ElegantDeepPlum
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("grant_permission_button")
                            ) {
                                Text(
                                    text = "Allow",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.HOME.route,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    composable(Screen.HOME.route) {
                        HomeScreen(
                            viewModel = viewModel,
                            onNavigateToQueue = {
                                navController.navigate(Screen.DOWNLOADER.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToHistory = {
                                navController.navigate(Screen.DOWNLOADER.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToBot = {
                                navController.navigate(Screen.BOT.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Screen.PLAYER.route) {
                        com.example.ui.screens.MediaLibraryScreen(
                            onPlayTrack = { track, playlist ->
                                com.example.service.MediaPlaybackService.startServiceAndPlay(context, track, playlist)
                                if (track.mediaType == com.example.data.model.MediaType.VIDEO) {
                                    isVideoPlayerDismissed = false
                                    isAudioSheetOpen = false
                                } else {
                                    isAudioSheetOpen = true
                                }
                            }
                        )
                    }

                    composable(Screen.DOWNLOADER.route) {
                        com.example.ui.screens.DownloaderScreen(
                            viewModel = viewModel,
                            onNavigateToHome = {
                                navController.navigate(Screen.HOME.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Screen.BOT.route) {
                        com.example.ui.screens.TelegramBotScreen(
                            viewModel = viewModel,
                            onNavigateBack = {
                                navController.navigate(Screen.HOME.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Screen.SETTINGS.route) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onNavigateToAbout = {
                                navController.navigate(Screen.ABOUT.route)
                            },
                            onNavigateToBot = {
                                navController.navigate(Screen.BOT.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Screen.ABOUT.route) {
                        AboutScreen(
                            onNavigateBack = {
                                navController.popBackStack()
                            },
                            onNavigateToHiddenBot = {
                                navController.navigate(Screen.BOT.route) {
                                    launchSingleTop = true
                                }
                            },
                            viewModel = viewModel
                        )
                    }
                }
            }

            // In-App Update Engine Dialog
            if (isUpdateDialogVisible) {
                availableUpdateInfo?.let { updateInfo ->
                    AppUpdateDialog(
                        updateInfo = updateInfo,
                        downloadState = updateDownloadState,
                        onStartDownload = {
                            viewModel.startUpdateDownload()
                        },
                        onInstall = {
                            viewModel.installDownloadedApk()
                        },
                        onDismiss = {
                            viewModel.dismissUpdateDialog()
                        },
                        onOpenUrl = {
                            viewModel.openUpdateDownloadPage(preferReleasePage = false)
                        },
                        onOpenReleasePage = {
                            viewModel.openUpdateDownloadPage(preferReleasePage = true)
                        }
                    )
                }
            }

            // Professional Audio Player Modal Sheet (always synced to live currentTrack)
            val activeAudioTrack = currentTrack?.takeIf { it.mediaType == com.example.data.model.MediaType.AUDIO }
            if (isAudioSheetOpen && activeAudioTrack != null) {
                com.example.ui.components.FullscreenAudioPlayerSheet(
                    track = activeAudioTrack,
                    onDismiss = { isAudioSheetOpen = false }
                )
            }
        }

        // Auto Floating Top-of-Screen Update Banner (hidden during fullscreen video/browser overlays)
        FloatingUpdateBanner(
            visible = isUpdateBannerVisible && !hasFullscreenOverlay,
            updateInfo = availableUpdateInfo,
            onOpenDetails = { viewModel.openUpdateDialog() },
            onOpenDownloadPage = { viewModel.openUpdateDownloadPage(preferReleasePage = true) },
            onDismiss = { viewModel.dismissUpdateBanner() },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Built-In VidMate-Style Browser Overlay (launched from the unified Home search/link bar)
        val activeBrowserUrl = browserUrl
        if (activeBrowserUrl != null) {
            com.example.ui.components.InAppBrowserOverlay(
                initialUrl = activeBrowserUrl,
                launchToken = browserLaunchToken,
                viewModel = viewModel,
                onClose = { viewModel.closeInAppBrowser() },
                onOpenDownloadsTab = {
                    navController.navigate(Screen.DOWNLOADER.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.zIndex(40f)
            )
        }

        // Distraction-Free In-App YouTube IFrame Player Overlay (with Audio Mode, Quality, Stats & Comments)
        val activeYtUrl = youtubePlayerUrl
        if (activeYtUrl != null) {
            com.example.ui.components.YouTubeCleanPlayerOverlay(
                videoUrl = activeYtUrl,
                initialItem = youtubePlayerInitialItem,
                onFetchVideoDetails = { vid -> viewModel.fetchYouTubeVideoDetails(vid) },
                onFetchComments = { vid -> viewModel.fetchYouTubeVideoComments(vid) },
                onClose = { viewModel.closeYouTubeCleanPlayer() },
                onDownloadClick = { urlToSave ->
                    val meta = youtubePlayerInitialItem
                    viewModel.openQuickDownloadSheet(
                        url = urlToSave,
                        titleHint = meta?.title.orEmpty(),
                        thumbnailHint = meta?.thumbnailUrl.orEmpty()
                    )
                },
                onOpenInBrowser = { urlToBrowse ->
                    viewModel.closeYouTubeCleanPlayer()
                    viewModel.openInAppBrowser(urlToBrowse)
                },
                modifier = Modifier.zIndex(50f)
            )
        }

        // Clean YouTube-Style Resolution Download Sheet (overlays player or Home seamlessly)
        com.example.ui.components.QuickDownloadQualitySheet(
            state = quickDownloadState,
            useDarkStyle = activeYtUrl != null || isAppDarkTheme,
            onSelectQuality = { metadata, option ->
                viewModel.startQuickDownloadOption(metadata, option)
                android.widget.Toast.makeText(
                    context,
                    "ডাউনলোড শুরু হয়েছে: ${option.quality}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            onRetry = { viewModel.retryQuickDownloadSheet() },
            onDismiss = { viewModel.dismissQuickDownloadSheet() }
        )
        }
    }
    }
}

@Composable
private fun FloatingPillBottomBar(
    screens: List<Screen>,
    currentRoute: String?,
    activeDownloadingCount: Int,
    onSelectScreen: (Screen) -> Unit
) {
    val isDark = isAppDarkTheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = FloatingNavBackground,
            shadowElevation = if (isDark) 14.dp else 12.dp,
            border = BorderStroke(
                width = 1.dp,
                color = ElegantDarkBorder.copy(alpha = if (isDark) 0.9f else 0.75f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .testTag("bottom_navigation_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                screens.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    val label = when (screen) {
                        Screen.HOME -> "Home"
                        Screen.DOWNLOADER -> "Queue"
                        Screen.PLAYER -> "Files"
                        Screen.SETTINGS -> "Settings"
                        else -> screen.title
                    }
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) ElegantLavender else ElegantTextSecondary,
                        label = "nav_icon_tint"
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (isSelected) ElegantLavender else ElegantTextSecondary,
                        label = "nav_label_tint"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) ElegantDeepPlum else FloatingNavBackground,
                        label = "nav_pill_bg"
                    )

                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = ElegantLavender.copy(alpha = 0.2f)),
                                onClick = { onSelectScreen(screen) }
                            )
                            .testTag("nav_item_${screen.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(pillBg)
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                            if (screen == Screen.DOWNLOADER && activeDownloadingCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(ElegantLavender),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (activeDownloadingCount > 9) "9+" else "$activeDownloadingCount",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 9.sp
                                        ),
                                        color = ElegantDarkBg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = labelTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.5.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
