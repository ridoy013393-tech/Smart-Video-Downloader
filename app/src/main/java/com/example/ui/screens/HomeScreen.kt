package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.AnalysisUiState
import com.example.ui.MainViewModel
import com.example.ui.components.AiAssistantBottomSheet
import com.example.ui.components.AiSummaryDialog
import com.example.ui.components.BatchDownloadDialog
import com.example.ui.components.DownloadItemCard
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
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.SmartInputIntent
import com.example.util.SmartInputRouter

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToQueue: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToBot: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val inputUrl by viewModel.inputUrl.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val detectedClipboardUrl by viewModel.detectedClipboardUrl.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val queueDownloads by viewModel.queueDownloads.collectAsStateWithLifecycle()
    val liveProgress by viewModel.liveProgress.collectAsStateWithLifecycle()
    val isBatchDialogOpen by viewModel.isBatchDialogOpen.collectAsStateWithLifecycle()

    // AI States
    val isAiTitleCleaning by viewModel.isAiTitleCleaning.collectAsStateWithLifecycle()
    val aiSummary by viewModel.aiSummary.collectAsStateWithLifecycle()
    val isAiSummaryLoading by viewModel.isAiSummaryLoading.collectAsStateWithLifecycle()
    val aiSummaryError by viewModel.aiSummaryError.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val isAiChatLoading by viewModel.isAiChatLoading.collectAsStateWithLifecycle()
    var showAiChatSheet by remember { mutableStateOf(false) }

    // Format selection preference on Home: Video or Audio
    var selectedFormatMode by remember { mutableStateOf<MediaType>(MediaType.VIDEO) }

    // Live classification of unified omnibox input (website vs search vs direct video link)
    val inputIntent = remember(inputUrl) { SmartInputRouter.classify(inputUrl) }
    val isBrowserIntent = inputIntent is SmartInputIntent.OpenBrowser

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!isOnline) {
            item {
                NetworkOfflineBanner(isOffline = true)
            }
        }

        // Clipboard Quick Detection Card
        if (inputUrl.isBlank() && !detectedClipboardUrl.isNullOrBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clipboard_quick_fill_chip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(ElegantLavender, AccentCyan)
                                        )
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
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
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
                                modifier = Modifier.size(32.dp)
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
                                onClick = {
                                    viewModel.applyDetectedUrl(detectedClipboardUrl ?: "")
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantLavender,
                                    contentColor = ElegantDeepPlum
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(42.dp)
                                    .testTag("clipboard_quick_download_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Analyze Link",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.onInputUrlChange(detectedClipboardUrl ?: "")
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ElegantDarkBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ElegantDarkBg,
                                    contentColor = ElegantTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(42.dp)
                                    .testTag("clipboard_quick_paste_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Paste",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Hero URL Input & Download Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Card Header
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Download Any Video",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = ElegantTextPrimary
                        )
                        Text(
                            text = "Type youtube.com to browse, or paste a video link to download",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Unified Smart Search / Link Input Field
                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = { viewModel.onInputUrlChange(it) },
                        placeholder = {
                            Text(
                                text = "Paste video link or type youtube.com...",
                                color = ElegantTextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = when {
                                    inputIntent is SmartInputIntent.OpenBrowser && inputIntent.isSearchQuery -> Icons.Filled.Search
                                    inputIntent is SmartInputIntent.OpenBrowser -> Icons.Filled.Public
                                    else -> Icons.Filled.Link
                                },
                                contentDescription = if (isBrowserIntent) "Website or Search" else "Link",
                                tint = if (isBrowserIntent) AccentCyan else ElegantLavender,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                if (inputUrl.isNotBlank()) {
                                    IconButton(
                                        onClick = { viewModel.clearInput() },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("clear_input_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Clear",
                                            tint = ElegantTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val text = clip?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
                                        if (text.isNotBlank()) {
                                            viewModel.onInputUrlChange(text)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("paste_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentPaste,
                                        contentDescription = "Paste",
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ElegantDarkBg,
                            unfocusedContainerColor = ElegantDarkBg,
                            focusedBorderColor = ElegantLavender,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantTextPrimary,
                            unfocusedTextColor = ElegantTextPrimary,
                            cursorColor = ElegantLavender
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboardController?.hide()
                                viewModel.submitSmartInput(inputUrl)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("url_input_field")
                    )

                    // Segmented Video / Audio Pill Switcher (Centered & Symmetrical)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElegantDarkBg)
                            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FormatSegmentTab(
                            selected = selectedFormatMode == MediaType.VIDEO,
                            icon = Icons.Filled.Movie,
                            label = "Video (MP4)",
                            onClick = { selectedFormatMode = MediaType.VIDEO },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("filter_video_mode")
                        )

                        FormatSegmentTab(
                            selected = selectedFormatMode == MediaType.AUDIO,
                            icon = Icons.Filled.Audiotrack,
                            label = "Audio (MP3)",
                            onClick = { selectedFormatMode = MediaType.AUDIO },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("filter_audio_mode")
                        )
                    }

                    // Primary Action Button (Smart: opens browser for websites/searches, downloads for video links)
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            if (isBrowserIntent || inputIntent is SmartInputIntent.BatchDownload) {
                                viewModel.submitSmartInput(inputUrl)
                            } else if (analysisState is AnalysisUiState.Success &&
                                inputIntent is SmartInputIntent.DirectDownload &&
                                inputIntent.url == (analysisState as AnalysisUiState.Success).metadata.originalUrl
                            ) {
                                val formats = (analysisState as AnalysisUiState.Success).metadata.availableFormats
                                val bestOption = formats.firstOrNull { it.mediaType == selectedFormatMode }
                                    ?: formats.firstOrNull()
                                if (bestOption != null) {
                                    viewModel.startDownload((analysisState as AnalysisUiState.Success).metadata, bestOption)
                                }
                            } else {
                                viewModel.submitSmartInput(inputUrl)
                            }
                        },
                        enabled = inputUrl.isNotBlank() && (isBrowserIntent || analysisState !is AnalysisUiState.Loading),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBrowserIntent) AccentCyan else ElegantLavender,
                            contentColor = if (isBrowserIntent) ElegantDarkBg else ElegantDeepPlum,
                            disabledContainerColor = ElegantDarkCard,
                            disabledContentColor = ElegantTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("download_button")
                    ) {
                        if (!isBrowserIntent && analysisState is AnalysisUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ElegantDeepPlum,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Analyzing Video...",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        } else if (inputIntent is SmartInputIntent.OpenBrowser) {
                            Icon(
                                imageVector = if (inputIntent.isSearchQuery) Icons.Filled.Search else Icons.Filled.Public,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (inputIntent.isSearchQuery) "Search in Browser" else "Open in Browser",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        } else if (analysisState is AnalysisUiState.Success &&
                            inputIntent is SmartInputIntent.DirectDownload &&
                            inputIntent.url == (analysisState as AnalysisUiState.Success).metadata.originalUrl
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (selectedFormatMode == MediaType.AUDIO) "Download Audio (MP3)" else "Download Best Video",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (inputIntent is SmartInputIntent.BatchDownload) {
                                    "Download ${inputIntent.count} Links"
                                } else {
                                    "Get Download Options"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }

                    // Clean 2-Column Quick Tools Strip (Batch Links + AI Assistant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { viewModel.openBatchDialog() },
                            shape = RoundedCornerShape(12.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("home_batch_links_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = AccentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Batch Links",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            onClick = { showAiChatSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            color = ElegantDeepPlum.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("home_ai_assistant_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "AI Assistant",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ElegantLavender,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Analysis Result State
        when (val state = analysisState) {
            is AnalysisUiState.Loading -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                color = ElegantLavender,
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Analyzing video streams...",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Resolving highest quality video and audio formats",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextSecondary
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
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("retry_analysis_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Try Again", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }

            is AnalysisUiState.Success -> {
                item {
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

            is AnalysisUiState.Idle -> Unit
        }

        // Section Header: Active Downloads
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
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
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = ElegantTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (queueDownloads.isNotEmpty()) ElegantDeepPlum else ElegantDarkSurface,
                        border = BorderStroke(
                            1.dp,
                            if (queueDownloads.isNotEmpty()) ElegantLavender.copy(alpha = 0.4f) else ElegantDarkBorder
                        )
                    ) {
                        Text(
                            text = "${queueDownloads.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (queueDownloads.isNotEmpty()) ElegantLavender else ElegantTextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (queueDownloads.isNotEmpty()) {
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
                                .height(32.dp)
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
                                    modifier = Modifier.size(14.dp)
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
                            color = ElegantDeepPlum.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                            modifier = Modifier.height(32.dp)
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
        }

        // Download Progress Items List
        if (queueDownloads.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_empty_downloads_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                    border = BorderStroke(1.dp, ElegantDarkBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElegantDeepPlum.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.25f)),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No active downloads",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElegantTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Paste a link above to monitor real-time download speed and progress here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElegantTextSecondary
                            )
                        }
                    }
                }
            }
        } else {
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
                        .testTag("home_download_item_${item.id}")
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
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
}

@Composable
private fun FormatSegmentTab(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
                modifier = Modifier.size(16.dp)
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
