package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.model.AppTheme
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.data.remote.FeedUiState
import com.example.ui.AnalysisUiState
import com.example.ui.MainViewModel
import com.example.ui.components.AiAssistantBottomSheet
import com.example.ui.components.AiSummaryDialog
import com.example.ui.components.BatchDownloadDialog
import com.example.ui.components.DownloadItemCard
import com.example.ui.components.FeedCategoryChipsRow
import com.example.ui.components.FeedErrorCard
import com.example.ui.components.FeedLoadingSkeletonCard
import com.example.ui.components.FeedVideoCard
import com.example.ui.components.NetworkOfflineBanner
import com.example.ui.components.VideoResultCard
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantErrorContainer
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantOnErrorContainer
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.isAppDarkTheme
import com.example.util.FileUtils
import com.example.util.SmartInputIntent
import com.example.util.SmartInputRouter

private data class SiteShortcut(
    val id: String,
    val label: String,
    val url: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToQueue: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isDark = isAppDarkTheme

    val inputUrl by viewModel.inputUrl.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val detectedClipboardUrl by viewModel.detectedClipboardUrl.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val queueDownloads by viewModel.queueDownloads.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val liveProgress by viewModel.liveProgress.collectAsStateWithLifecycle()
    val isBatchDialogOpen by viewModel.isBatchDialogOpen.collectAsStateWithLifecycle()

    // AI States
    val isAiTitleCleaning by viewModel.isAiTitleCleaning.collectAsStateWithLifecycle()
    val aiSummary by viewModel.aiSummary.collectAsStateWithLifecycle()
    val isAiSummaryLoading by viewModel.isAiSummaryLoading.collectAsStateWithLifecycle()
    val aiSummaryError by viewModel.aiSummaryError.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val isAiChatLoading by viewModel.isAiChatLoading.collectAsStateWithLifecycle()
    val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    var showAiChatSheet by remember { mutableStateOf(false) }
    var showSavedSheet by remember { mutableStateOf(false) }

    val selectedFeedCategory by viewModel.selectedFeedCategory.collectAsStateWithLifecycle()
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val isFeedRefreshing by viewModel.isFeedRefreshing.collectAsStateWithLifecycle()
    val feedCustomQuery by viewModel.feedCustomQuery.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val pendingShortcutAction by viewModel.pendingShortcutAction.collectAsStateWithLifecycle()

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.onInputUrlChange(spoken)
                viewModel.searchInHomeFeed(spoken)
            }
        }
    }

    LaunchedEffect(pendingShortcutAction) {
        if (pendingShortcutAction == "com.example.action.SHORTCUT_VOICE_SEARCH") {
            viewModel.consumeShortcutAction()
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "গান বা ভিডিওর নাম বলুন...")
                }
                voiceSearchLauncher.launch(intent)
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "আপনার ফোনে ভয়েস সার্চ সাপোর্ট করছে না।",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Format selection preference on Home: Video or Audio
    var selectedFormatMode by remember { mutableStateOf<MediaType>(MediaType.VIDEO) }
    var isOmniboxFocused by remember { mutableStateOf(false) }

    // Live classification of unified omnibox input (website vs search vs direct video link)
    val inputIntent = remember(inputUrl) { SmartInputRouter.classify(inputUrl) }
    val isBrowserIntent = inputIntent is SmartInputIntent.OpenBrowser
    val activeDownloadingCount = remember(queueDownloads, liveProgress) {
        queueDownloads.count { (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.DOWNLOADING }
    }

    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.ensureHomeFeedLoaded()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        var sawPause = false
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> sawPause = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (sawPause) {
                        sawPause = false
                        viewModel.refreshFeedIfStale()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shortcuts = remember {
        listOf(
            SiteShortcut(id = "youtube", label = "YouTube", url = "https://m.youtube.com"),
            SiteShortcut(id = "google", label = "Google", url = "https://www.google.com"),
            SiteShortcut(id = "facebook", label = "Facebook", url = "https://m.facebook.com"),
            SiteShortcut(id = "tiktok", label = "TikTok", url = "https://www.tiktok.com"),
            SiteShortcut(id = "instagram", label = "Instagram", url = "https://www.instagram.com")
        )
    }

    PullToRefreshBox(
        isRefreshing = isFeedRefreshing,
        onRefresh = { viewModel.refreshHomeFeed(isPullToRefresh = true) },
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(ElegantDarkBg)
                .testTag("home_screen"),
            contentPadding = PaddingValues(top = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // 1. Clean Top Omnibox Header (Search / Enter URL + Theme Toggle + Queue Badge)
        item(contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = ElegantDarkSurface,
                    shadowElevation = if (isDark) 0.dp else 4.dp,
                    border = BorderStroke(
                        width = if (isOmniboxFocused) 1.5.dp else 1.dp,
                        color = when {
                            isOmniboxFocused && isBrowserIntent -> AccentCyan
                            isOmniboxFocused -> ElegantLavender
                            else -> ElegantDarkBorder
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                inputUrl.isBlank() -> Icons.Filled.Search
                                inputIntent is SmartInputIntent.OpenBrowser && inputIntent.isSearchQuery -> Icons.Filled.Search
                                inputIntent is SmartInputIntent.OpenBrowser -> Icons.Filled.Public
                                else -> Icons.Filled.Link
                            },
                            contentDescription = if (isBrowserIntent) "Website or Search" else "Link",
                            tint = when {
                                inputUrl.isBlank() -> ElegantTextSecondary
                                isBrowserIntent -> AccentCyan
                                else -> ElegantLavender
                            },
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputUrl.isEmpty()) {
                                Text(
                                    text = "গান, ভিডিও খুঁজুন বা লিংক দিন",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = ElegantTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inputUrl,
                                onValueChange = { viewModel.onInputUrlChange(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = ElegantTextPrimary,
                                    fontSize = 14.5.sp
                                ),
                                cursorBrush = SolidColor(if (isBrowserIntent) AccentCyan else ElegantLavender),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        if (inputIntent is SmartInputIntent.OpenBrowser && inputIntent.isSearchQuery) {
                                            viewModel.searchInHomeFeed(inputUrl)
                                        } else {
                                            viewModel.submitSmartInput(inputUrl)
                                        }
                                    },
                                    onGo = {
                                        keyboardController?.hide()
                                        if (inputIntent is SmartInputIntent.OpenBrowser && inputIntent.isSearchQuery) {
                                            viewModel.searchInHomeFeed(inputUrl)
                                        } else {
                                            viewModel.submitSmartInput(inputUrl)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isOmniboxFocused = it.isFocused }
                                    .testTag("url_input_field")
                            )
                        }

                        if (inputUrl.isNotBlank()) {
                            IconButton(
                                onClick = { viewModel.clearInput() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_input_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Clear",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "গান বা ভিডিওর নাম বলুন...")
                                        }
                                        voiceSearchLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(
                                            context,
                                            "আপনার ফোনে ভয়েস সার্চ সাপোর্ট করছে না।",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("voice_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Voice Search",
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // 1-Tap Live Theme Toggle (Sun in Dark / Moon in Light)
                Surface(
                    shape = CircleShape,
                    color = ElegantDarkSurface,
                    shadowElevation = if (isDark) 0.dp else 4.dp,
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = {
                            viewModel.setTheme(if (isDark) AppTheme.LIGHT else AppTheme.DARK)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode",
                            tint = if (isDark) Color(0xFFFBBF24) else ElegantLavender,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Download Queue Shortcut with Live Active Badge
                Box(modifier = Modifier.size(48.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = ElegantDarkSurface,
                        shadowElevation = if (isDark) 0.dp else 4.dp,
                        border = BorderStroke(
                            1.dp,
                            if (activeDownloadingCount > 0) ElegantLavender.copy(alpha = 0.6f) else ElegantDarkBorder
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        IconButton(
                            onClick = onNavigateToQueue,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_queue_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Open Downloads Queue",
                                tint = if (activeDownloadingCount > 0) ElegantLavender else ElegantTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (queueDownloads.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-2).dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (activeDownloadingCount > 0) AccentCyan else ElegantLavender),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (queueDownloads.size > 9) "9+" else "${queueDownloads.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 10.sp
                                ),
                                color = ElegantDarkBg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (searchHistory.isNotEmpty() && inputUrl.isBlank() && isOmniboxFocused) {
            item(contentType = "search_history_chips") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = ElegantTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "সাম্প্রতিক সার্চ",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextSecondary
                            )
                        }
                        Text(
                            text = "সব মুছুন",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantLavender,
                            modifier = Modifier
                                .clickable { viewModel.clearSearchHistory() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(searchHistory, key = { "sh_$it" }) { q ->
                            Surface(
                                shape = CircleShape,
                                color = ElegantDarkSurface,
                                border = BorderStroke(1.dp, ElegantDarkBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            keyboardController?.hide()
                                            viewModel.onInputUrlChange(q)
                                            viewModel.searchInHomeFeed(q)
                                        }
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = q,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElegantTextPrimary,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove search",
                                        tint = ElegantTextMuted,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { viewModel.removeSearchHistory(q) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (searchSuggestions.isNotEmpty() && inputUrl.isNotBlank()) {
            item(contentType = "search_suggestions") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ElegantDarkCard,
                    shadowElevation = if (isDark) 0.dp else 4.dp,
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("search_suggestions_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        searchSuggestions.forEachIndexed { idx, suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        keyboardController?.hide()
                                        viewModel.onInputUrlChange(suggestion)
                                        viewModel.searchInHomeFeed(suggestion)
                                    }
                                    .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                    .testTag("search_suggestion_$idx"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = ElegantTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.onInputUrlChange("$suggestion ") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NorthWest,
                                        contentDescription = "Use suggestion",
                                        tint = ElegantTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < searchSuggestions.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                        .height(0.5.dp)
                                        .background(ElegantDarkBorder)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isOnline) {
            item(contentType = "offline_banner") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    NetworkOfflineBanner(isOffline = true)
                }
            }
        }

        // 1b. Category Filter Chips (YouTube / VidMate-style scrollable feed filter)
        item {
            FeedCategoryChipsRow(
                selectedCategory = selectedFeedCategory,
                customQuery = feedCustomQuery,
                onSelectCategory = { cat ->
                    viewModel.selectFeedCategory(cat)
                },
                onRefresh = {
                    viewModel.refreshHomeFeed()
                }
            )
        }

        // 2. Colorful Site Shortcuts Row (Screenshot-inspired, opens In-App Browser)
        item(contentType = "shortcuts") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                shortcuts.forEach { shortcut ->
                    SiteShortcutTile(
                        shortcut = shortcut,
                        isDark = isDark,
                        onClick = { viewModel.openInAppBrowser(shortcut.url) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Clipboard Auto-Detect Banner
        if (inputUrl.isBlank() && !detectedClipboardUrl.isNullOrBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("clipboard_quick_fill_chip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(listOf(ElegantLavender, AccentCyan))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = "Detected Link",
                                    tint = ElegantDarkBg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Link Ready in Clipboard",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = detectedClipboardUrl ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantLavender,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { viewModel.dismissClipboardBanner() },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.applyDetectedUrl(detectedClipboardUrl ?: "") },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantLavender,
                                    contentColor = if (isDark) ElegantDeepPlum else Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("clipboard_quick_download_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Analyze Link",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.onInputUrlChange(detectedClipboardUrl ?: "") },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ElegantDarkBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ElegantDarkBg,
                                    contentColor = ElegantTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(48.dp)
                                    .testTag("clipboard_quick_paste_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Paste",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        val clipYtId = remember(detectedClipboardUrl) {
                            detectedClipboardUrl?.let { SmartInputRouter.extractYouTubeVideoId(it) }
                        }
                        if (clipYtId != null && !detectedClipboardUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.openYouTubeCleanPlayer(detectedClipboardUrl ?: "") },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = AccentCyan.copy(alpha = 0.1f),
                                    contentColor = AccentCyan
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("clipboard_play_clean_yt_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Watch Cleanly (No Clutter)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Smart Intent Strip (ONLY shown when typing/pasting — zero clutter when idle!)
        if (inputUrl.isNotBlank()) {
            item(contentType = "smart_intent_bar") {
                val inputYtId = remember(inputUrl) { SmartInputRouter.extractYouTubeVideoId(inputUrl) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (val intent = inputIntent) {
                        is SmartInputIntent.OpenBrowser -> {
                            if (intent.isSearchQuery) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            keyboardController?.hide()
                                            viewModel.searchInHomeFeed(inputUrl)
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ElegantLavender,
                                            contentColor = if (isDark) ElegantDeepPlum else Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(1.1f)
                                            .height(46.dp)
                                            .testTag("home_search_in_feed_btn")
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "ভিডিও খুঁজুন",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            keyboardController?.hide()
                                            viewModel.submitSmartInput(inputUrl)
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = AccentCyan.copy(alpha = 0.1f),
                                            contentColor = AccentCyan
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("download_button")
                                    ) {
                                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Google-এ খুঁজুন",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.submitSmartInput(inputUrl)
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AccentCyan,
                                        contentColor = ElegantDarkBg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("download_button")
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "ব্রাউজারে খুলুন",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        is SmartInputIntent.DirectDownload -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.submitSmartInput(inputUrl)
                                    },
                                    enabled = analysisState !is AnalysisUiState.Loading,
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElegantLavender,
                                        contentColor = if (isDark) ElegantDeepPlum else Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("download_button")
                                ) {
                                    if (analysisState is AnalysisUiState.Loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = if (isDark) ElegantDeepPlum else Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("খুঁজছি...", fontWeight = FontWeight.Bold, maxLines = 1)
                                    } else {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ডাউনলোড অপশন", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }

                                if (inputYtId != null) {
                                    OutlinedButton(
                                        onClick = {
                                            keyboardController?.hide()
                                            viewModel.openYouTubeCleanPlayer(inputUrl)
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.65f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = AccentCyan.copy(alpha = 0.12f),
                                            contentColor = AccentCyan
                                        ),
                                        modifier = Modifier
                                            .height(46.dp)
                                            .testTag("home_play_clean_yt_btn")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("দেখুন", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }

                        is SmartInputIntent.BatchDownload -> {
                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    viewModel.submitSmartInput(inputUrl)
                                },
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantLavender,
                                    contentColor = if (isDark) ElegantDeepPlum else Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("download_button")
                            ) {
                                Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${intent.count} টি লিংক ডাউনলোড", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        SmartInputIntent.Empty -> Unit
                    }
                }
            }
        }

        // 4b. Slim 1-Row Quick Tools Strip (Saved + Batch Links + AI Assistant)
        item(contentType = "quick_tools") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { showSavedSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = ElegantDarkSurface,
                    border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("home_saved_videos_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFFF4D6D),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantTextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = { viewModel.openBatchDialog() },
                    shape = RoundedCornerShape(12.dp),
                    color = ElegantDarkSurface,
                    border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("home_batch_links_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Batch",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantTextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = { showAiChatSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = ElegantDeepPlum.copy(alpha = if (isDark) 0.55f else 0.85f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("home_ai_assistant_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantLavender,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 5. Analysis Result State
        when (val state = analysisState) {
            is AnalysisUiState.Loading -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                color = ElegantLavender,
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Analyzing video stream...",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Resolving highest quality video and audio formats",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            is AnalysisUiState.Error -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .testTag("analysis_error_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ElegantErrorContainer),
                        border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = ElegantError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Could Not Extract Video",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantOnErrorContainer
                                )
                            }

                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantOnErrorContainer.copy(alpha = 0.9f)
                            )

                            Button(
                                onClick = { viewModel.analyzeCurrentInput() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantError,
                                    contentColor = ElegantErrorContainer
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("retry_analysis_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Try Again", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }

            is AnalysisUiState.Success -> {
                item(contentType = "analysis_result") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        VideoResultCard(
                            metadata = state.metadata,
                            initialFilter = selectedFormatMode,
                            isCleaningTitle = isAiTitleCleaning,
                            onAiCleanTitle = { rawTitle, onResult ->
                                viewModel.cleanTitleWithAi(rawTitle, onResult)
                            },
                            onAiSummaryClick = { title, author, platform ->
                                viewModel.summarizeVideoWithAi(title, author, platform)
                            },
                            onDownloadOptionClick = { updatedMetadata, option ->
                                viewModel.startDownload(updatedMetadata, option)
                            }
                        )
                    }
                }
            }

            is AnalysisUiState.Idle -> Unit
        }

        // 6. Active Downloads Section (compact header only when queue is empty so video feed shines!)
        if (queueDownloads.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Active Downloads",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ElegantDeepPlum,
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${queueDownloads.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    val hasDownloading = queueDownloads.any {
                        (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.DOWNLOADING
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (hasDownloading) viewModel.pauseAllDownloads() else viewModel.resumeAllDownloads()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDarkSurface,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("home_toggle_all_downloads_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (hasDownloading) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (hasDownloading) "Pause" else "Resume",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantLavender,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            onClick = onNavigateToQueue,
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDeepPlum.copy(alpha = if (isDark) 0.55f else 0.9f),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Queue",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(
                items = queueDownloads,
                key = { it.id }
            ) { item ->
                DownloadItemCard(
                    entity = item,
                    liveProgress = liveProgress[item.id],
                    onPause = { viewModel.pauseDownload(it) },
                    onResume = { viewModel.resumeDownload(it) },
                    onCancel = { viewModel.cancelDownload(it) },
                    onRetry = { viewModel.retryDownload(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("home_download_item_${item.id}")
                )
            }
        }

        // 6b. Scrollable Live YouTube Video Feed (watch cleanly right inside the app!)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (!feedCustomQuery.isNullOrBlank()) {
                        "Results: \"$feedCustomQuery\""
                    } else {
                        "Recommended Videos"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElegantTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!feedCustomQuery.isNullOrBlank()) {
                    Surface(
                        onClick = { viewModel.selectFeedCategory(selectedFeedCategory) },
                        shape = RoundedCornerShape(10.dp),
                        color = ElegantDarkSurface,
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = ElegantTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender
                            )
                        }
                    }
                }
            }
        }

        when (val fState = feedState) {
            is FeedUiState.Loading -> {
                items(
                    count = 3,
                    contentType = { "feed_skeleton" }
                ) {
                    FeedLoadingSkeletonCard()
                }
            }
            is FeedUiState.Error -> {
                item(contentType = "feed_error") {
                    FeedErrorCard(
                        message = fState.message,
                        onRetry = { viewModel.refreshHomeFeed() }
                    )
                }
            }
            is FeedUiState.Success -> {
                items(
                    items = fState.videos,
                    key = { "feed_${it.videoId}" },
                    contentType = { "feed_video" }
                ) { video ->
                    FeedVideoCard(
                        item = video,
                        onPlay = { selected ->
                            viewModel.openYouTubeCleanPlayer(selected.watchUrl, selected)
                        },
                        onDownload = { selected ->
                            viewModel.openQuickDownloadSheet(
                                url = selected.watchUrl,
                                titleHint = selected.title,
                                thumbnailHint = selected.thumbnailUrl
                            )
                        },
                        onShare = { selected ->
                            runCatching {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, selected.title)
                                    putExtra(Intent.EXTRA_TEXT, "${selected.title}\n${selected.watchUrl}")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "ভিডিও শেয়ার করুন"))
                            }
                        },
                        onCopyLink = { selected ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("video_url", selected.watchUrl))
                            Toast.makeText(context, "লিংক কপি হয়েছে", Toast.LENGTH_SHORT).show()
                        },
                        onOpenInBrowser = { selected ->
                            viewModel.openInAppBrowser(selected.watchUrl)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        // 7. Recent Downloads Section (Real saved files only — no fake feeds)
        if (completedDownloads.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Downloads",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )

                    Surface(
                        onClick = onNavigateToHistory,
                        shape = RoundedCornerShape(10.dp),
                        color = ElegantDarkSurface,
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "See All",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            items(
                items = completedDownloads.take(4),
                key = { "recent_${it.id}" },
                contentType = { "recent_download" }
            ) { entity ->
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    RecentDownloadCompactCard(
                        entity = entity,
                        isDark = isDark,
                        onPlay = { viewModel.playMediaFile(context, entity) },
                        onShare = { viewModel.shareMediaFile(context, entity) }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        }
    }

    // Batch Download Dialog directly from Home
    if (isBatchDialogOpen) {
        BatchDownloadDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.closeBatchDialog() },
            onNavigateToQueue = {
                viewModel.closeBatchDialog()
                onNavigateToQueue()
            }
        )
    }

    // AI Summary Dialog
    if (aiSummary != null || isAiSummaryLoading || !aiSummaryError.isNullOrBlank()) {
        AiSummaryDialog(
            isLoading = isAiSummaryLoading,
            summary = aiSummary,
            errorMessage = aiSummaryError,
            onDismiss = { viewModel.clearAiSummary() },
            onRetry = {
                (analysisState as? AnalysisUiState.Success)?.let { success ->
                    viewModel.summarizeVideoWithAi(
                        success.metadata.title,
                        success.metadata.author,
                        success.metadata.sourcePlatform
                    )
                }
            }
        )
    }

    // AI Assistant Bottom Sheet
    if (showAiChatSheet) {
        AiAssistantBottomSheet(
            messages = aiChatMessages,
            isLoading = isAiChatLoading,
            onSendMessage = { prompt ->
                viewModel.sendAiChatMessage(prompt)
            },
            onClearChat = { viewModel.clearAiChat() },
            onDismiss = { showAiChatSheet = false }
        )
    }

    // Saved Favorites & Watch History Bottom Sheet
    if (showSavedSheet) {
        com.example.ui.components.SavedVideosBottomSheet(
            favoriteVideos = favoriteVideos,
            watchHistory = watchHistory,
            onPlayVideo = { item ->
                viewModel.openYouTubeCleanPlayer(item.watchUrl, item)
            },
            onRemoveFavorite = { vid -> viewModel.removeFavoriteVideo(vid) },
            onRemoveHistory = { vid -> viewModel.removeWatchHistoryItem(vid) },
            onClearHistory = {
                viewModel.clearWatchHistory()
                Toast.makeText(context, "হিস্ট্রি মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSavedSheet = false }
        )
    }
}

@Composable
private fun SiteShortcutTile(
    shortcut: SiteShortcut,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("shortcut_${shortcut.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val bgBrush = when (shortcut.id) {
            "youtube" -> Brush.linearGradient(listOf(Color(0xFFFF2424), Color(0xFFD91616)))
            "google" -> Brush.linearGradient(listOf(Color(0xFF4285F4), Color(0xFF34A853)))
            "facebook" -> Brush.linearGradient(listOf(Color(0xFF1E88FF), Color(0xFF1464D2)))
            "tiktok" -> Brush.linearGradient(listOf(Color(0xFF111827), Color(0xFF1F2937)))
            "instagram" -> Brush.linearGradient(
                listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
            )
            else -> Brush.linearGradient(listOf(ElegantLavender, AccentCyan))
        }

        val borderColor = if (shortcut.id == "tiktok") {
            Color(0xFF25F4EE).copy(alpha = 0.55f)
        } else {
            Color.Transparent
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            shadowElevation = if (isDark) 4.dp else 5.dp,
            border = if (borderColor != Color.Transparent) BorderStroke(1.2.dp, borderColor) else null,
            modifier = Modifier.size(52.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgBrush),
                contentAlignment = Alignment.Center
            ) {
                when (shortcut.id) {
                    "youtube" -> {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = Color.White,
                            modifier = Modifier
                                .width(28.dp)
                                .height(20.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = shortcut.label,
                                    tint = Color(0xFFE51919),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    "google" -> {
                        Text(
                            text = "G",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 27.sp
                            ),
                            color = Color.White
                        )
                    }
                    "facebook" -> {
                        Text(
                            text = "f",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 30.sp
                            ),
                            color = Color.White
                        )
                    }
                    "tiktok" -> {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = shortcut.label,
                            tint = Color(0xFFFE2C55),
                            modifier = Modifier
                                .offset(x = 1.5.dp, y = 1.dp)
                                .size(25.dp)
                        )
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = Color(0xFF25F4EE),
                            modifier = Modifier
                                .offset(x = (-1.5).dp, y = (-1).dp)
                                .size(25.dp)
                        )
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    "instagram" -> {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = shortcut.label,
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = shortcut.label,
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = ElegantTextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecentDownloadCompactCard(
    entity: DownloadEntity,
    isDark: Boolean,
    onPlay: () -> Unit,
    onShare: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .testTag("home_recent_item_${entity.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
        border = BorderStroke(1.dp, ElegantDarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElegantDeepPlum),
                contentAlignment = Alignment.Center
            ) {
                if (!entity.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entity.thumbnailUrl,
                        contentDescription = entity.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f))
                    )
                }
                Icon(
                    imageVector = if (entity.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElegantTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = ElegantSuccess.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = entity.format.ifBlank { if (entity.mediaType == MediaType.AUDIO) "MP3" else "MP4" },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ElegantSuccess,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = FileUtils.formatFileSize(entity.totalBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElegantTextSecondary,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share file",
                    tint = ElegantTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FormatSegmentTab(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) ElegantDeepPlum else ElegantDarkBg,
        label = "segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) ElegantLavender else ElegantTextSecondary,
        label = "segment_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.55f)) else null,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
