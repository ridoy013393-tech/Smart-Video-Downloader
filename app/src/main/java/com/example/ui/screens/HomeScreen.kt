package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import androidx.compose.material.icons.filled.AutoAwesome
import com.example.ui.AnalysisUiState
import com.example.ui.MainViewModel
import com.example.ui.components.AiAssistantBottomSheet
import com.example.ui.components.AiSummaryDialog
import com.example.ui.components.DownloadItemCard
import com.example.ui.components.NetworkOfflineBanner
import com.example.ui.components.VideoResultCard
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
import com.example.util.FileUtils

/**
 * Clean, Simple & Distraction-Free Home Screen.
 * Contains only the requested essential elements:
 * - Video URL input field
 * - Download button
 * - Video / Audio download format selection
 * - Live download progress and status
 * - Minimal, elegant status information
 *
 * All advanced technical configuration and platform catalogues are housed in Settings.
 */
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
    val isTelegramPolling by viewModel.isTelegramPolling.collectAsStateWithLifecycle()
    val showTelegramInNav by viewModel.showTelegramInNav.collectAsStateWithLifecycle()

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Network Connectivity Banner (if disconnected)
        if (!isOnline) {
            item {
                NetworkOfflineBanner(isOffline = true)
            }
        }

        // Clipboard Quick Detection Card (Shows prominent download logo/action like Vidmate when TikTok, YouTube or any link is copied)
        if (inputUrl.isBlank() && !detectedClipboardUrl.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ElegantDeepPlum,
                    border = BorderStroke(1.5.dp, ElegantLavender),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("clipboard_quick_fill_chip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // VidMate-style prominent floating download logo
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(ElegantLavender, Color(0xFFFF5252))
                                        )
                                    )
                                    .clickable {
                                        viewModel.applyDetectedUrl(detectedClipboardUrl ?: "")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Quick Download",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        viewModel.onInputUrlChange(detectedClipboardUrl ?: "")
                                    }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Copied Video Link Detected!",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = ElegantTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFFF5252).copy(alpha = 0.25f)
                                    ) {
                                        Text(
                                            text = "Ready",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(0xFFFF8A80),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = detectedClipboardUrl ?: "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = ElegantLavender,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.dismissClipboardBanner() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick Action Buttons: One-tap Download or Paste into Input
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.applyDetectedUrl(detectedClipboardUrl ?: "")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantLavender,
                                    contentColor = ElegantDeepPlum
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(38.dp)
                                    .testTag("clipboard_quick_download_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DOWNLOAD OPTIONS",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.onInputUrlChange(detectedClipboardUrl ?: "")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantDarkBg,
                                    contentColor = ElegantLavender
                                ),
                                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(38.dp)
                                    .testTag("clipboard_quick_paste_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "PASTE",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Input & Download Card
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // URL Input Field
                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = { viewModel.onInputUrlChange(it) },
                        placeholder = {
                            Text(
                                text = "Enter or paste video URL...",
                                color = ElegantTextSecondary,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = "Link",
                                tint = ElegantLavender,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (inputUrl.isNotBlank()) {
                                    IconButton(
                                        onClick = { viewModel.clearInput() },
                                        modifier = Modifier.size(36.dp).testTag("clear_input_button")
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
                                    modifier = Modifier.size(36.dp).testTag("paste_button")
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
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboardController?.hide()
                                viewModel.analyzeCurrentInput()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("url_input_field")
                    )

                    // 🤖 AI Assistant Card Shortcut
                    Surface(
                        color = ElegantDeepPlum.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAiChatSheet = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "🤖 DeepSeek AI Assistant",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantTextPrimary
                                )
                            }
                            Text(
                                text = "Ask & Clean ❯",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantLavender,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Video / Audio Download Selection Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = selectedFormatMode == MediaType.VIDEO,
                            onClick = { selectedFormatMode = MediaType.VIDEO },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Movie,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Video (MP4)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantDeepPlum,
                                selectedLabelColor = ElegantLavender,
                                selectedLeadingIconColor = ElegantLavender,
                                containerColor = ElegantDarkBg,
                                labelColor = ElegantTextSecondary
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selectedFormatMode == MediaType.VIDEO) ElegantLavender else ElegantDarkBorder
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_video_mode")
                        )

                        FilterChip(
                            selected = selectedFormatMode == MediaType.AUDIO,
                            onClick = { selectedFormatMode = MediaType.AUDIO },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Audiotrack,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Audio (MP3)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantDeepPlum,
                                selectedLabelColor = ElegantLavender,
                                selectedLeadingIconColor = ElegantLavender,
                                containerColor = ElegantDarkBg,
                                labelColor = ElegantTextSecondary
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selectedFormatMode == MediaType.AUDIO) ElegantLavender else ElegantDarkBorder
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_audio_mode")
                        )
                    }

                    // Primary Action Button: Download / Analyze
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            if (analysisState is AnalysisUiState.Success) {
                                val formats = (analysisState as AnalysisUiState.Success).metadata.availableFormats
                                val bestOption = formats.firstOrNull { it.mediaType == selectedFormatMode }
                                    ?: formats.firstOrNull()
                                if (bestOption != null) {
                                    viewModel.startDownload((analysisState as AnalysisUiState.Success).metadata, bestOption)
                                }
                            } else {
                                viewModel.analyzeCurrentInput()
                            }
                        },
                        enabled = inputUrl.isNotBlank() && analysisState !is AnalysisUiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantLavender,
                            contentColor = ElegantDeepPlum,
                            disabledContainerColor = ElegantDarkBorder.copy(alpha = 0.5f),
                            disabledContentColor = ElegantTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("download_button")
                    ) {
                        if (analysisState is AnalysisUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ElegantDeepPlum,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Checking Video...",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (analysisState is AnalysisUiState.Success) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (selectedFormatMode == MediaType.AUDIO) "DOWNLOAD AUDIO (MP3)" else "DOWNLOAD VIDEO",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GET DOWNLOAD OPTIONS",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Analysis Result State (Loading, Error, or Success)
        when (val state = analysisState) {
            is AnalysisUiState.Loading -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = ElegantLavender,
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Analyzing video link...",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Resolving high-speed video and audio streams",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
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
                        border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = ElegantError,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Extraction Failed",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantOnErrorContainer
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = ElegantOnErrorContainer
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Button(
                                onClick = { viewModel.analyzeCurrentInput() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantError,
                                    contentColor = ElegantErrorContainer
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("retry_analysis_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            is AnalysisUiState.Success -> {
                item {
                    // Video and Audio download options selection with AI Clean & Summary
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

            is AnalysisUiState.Idle -> {
                // Idle state
            }
        }

        // Section Header: Current Downloads / Download Progress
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Download Progress",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = ElegantTextPrimary
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (queueDownloads.isNotEmpty()) ElegantLavender.copy(alpha = 0.15f) else ElegantDarkBorder.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "${queueDownloads.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (queueDownloads.isNotEmpty()) ElegantLavender else ElegantTextMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (queueDownloads.isNotEmpty()) {
                    val hasDownloading = queueDownloads.any { (liveProgress[it.id]?.status ?: it.status) == DownloadStatus.DOWNLOADING }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = {
                                if (hasDownloading) viewModel.pauseAllDownloads() else viewModel.resumeAllDownloads()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp).testTag("home_toggle_all_downloads_btn")
                        ) {
                            Icon(
                                imageVector = if (hasDownloading) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (hasDownloading) "Pause All" else "Resume All",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = ElegantLavender
                            )
                        }

                        TextButton(
                            onClick = onNavigateToQueue,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                text = "Queue Manager →",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = ElegantTextSecondary
                            )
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
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface.copy(alpha = 0.6f)),
                    border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ElegantDeepPlum.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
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
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = ElegantTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Paste a video link above and tap download to track real-time progress here.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            // Render each active download progress item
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

    // 🤖 AI Summary Dialog
    if (aiSummary != null || isAiSummaryLoading || !aiSummaryError.isNullOrBlank()) {
        AiSummaryDialog(
            isLoading = isAiSummaryLoading,
            summary = aiSummary,
            errorMessage = aiSummaryError,
            onDismiss = { viewModel.clearAiSummary() },
            onRetry = {
                (analysisState as? AnalysisUiState.Success)?.let { success ->
                    viewModel.summarizeVideoWithAi(success.metadata.title, success.metadata.author, success.metadata.sourcePlatform)
                }
            }
        )
    }

    // 💬 AI Assistant In-App Chat Bottom Sheet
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
