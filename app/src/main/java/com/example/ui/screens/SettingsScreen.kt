package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTheme
import com.example.data.model.UpdateCheckState
import com.example.ui.MainViewModel
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.AppConfig
import com.example.util.FileUtils

/**
 * Clean, Clutter-Free Settings Screen.
 * Contains only actionable, user-controllable preferences:
 * 1. Download Settings (Wi-Fi only, clipboard auto-detect, auto-retry, video/audio quality, concurrency)
 * 2. Appearance & Alerts (Theme, notifications, haptic feedback)
 * 3. Storage & Cache (Directory info, cache cleanup, history clearance)
 * 4. App Information & Updates
 */
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateToAbout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // User-controllable settings from ViewModel
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val autoDetectClipboard by viewModel.autoDetectClipboard.collectAsStateWithLifecycle()
    val autoRetryOnNetwork by viewModel.autoRetryOnNetwork.collectAsStateWithLifecycle()
    val defaultVideoQuality by viewModel.defaultVideoQuality.collectAsStateWithLifecycle()
    val defaultAudioQuality by viewModel.defaultAudioQuality.collectAsStateWithLifecycle()
    val maxConcurrentDownloads by viewModel.maxConcurrentDownloads.collectAsStateWithLifecycle()
    val downloadAcceleration by viewModel.downloadAcceleration.collectAsStateWithLifecycle()
    val bufferSizeKb by viewModel.bufferSizeKb.collectAsStateWithLifecycle()
    val autoPlayNext by viewModel.autoPlayNext.collectAsStateWithLifecycle()
    val wifiStreamQuality by viewModel.wifiStreamQuality.collectAsStateWithLifecycle()
    val mobileStreamQuality by viewModel.mobileStreamQuality.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()

    // Dialog States
    var showThemeDialog by remember { mutableStateOf(false) }
    var showVideoQualityDialog by remember { mutableStateOf(false) }
    var showAudioQualityDialog by remember { mutableStateOf(false) }
    var showWifiQualityDialog by remember { mutableStateOf(false) }
    var showMobileQualityDialog by remember { mutableStateOf(false) }
    var showConcurrentDialog by remember { mutableStateOf(false) }
    var showBufferSizeDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val downloadDirectory = remember { FileUtils.getDownloadDirectory(context).absolutePath }
    val appVersion = remember { AppConfig.getDisplayVersion(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        // ==========================================
        // 1. DOWNLOAD SETTINGS
        // ==========================================
        SettingsSection(title = "DOWNLOAD SETTINGS") {
            SettingsToggleItem(
                icon = Icons.Filled.Wifi,
                title = "Wi-Fi Only Mode",
                subtitle = "Download only when connected to Wi-Fi to save cellular data",
                checked = wifiOnly,
                onCheckedChange = { viewModel.setWifiOnly(it) },
                testTag = "setting_toggle_wifi_only"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.ContentPaste,
                title = "Auto-Detect Clipboard Link",
                subtitle = "Detect copied video URLs automatically and show quick-paste on Home",
                checked = autoDetectClipboard,
                onCheckedChange = { viewModel.setAutoDetectClipboard(it) },
                testTag = "setting_toggle_clipboard"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Refresh,
                title = "Auto-Retry & Resume",
                subtitle = "Automatically resume interrupted downloads when network recovers",
                checked = autoRetryOnNetwork,
                onCheckedChange = { viewModel.setAutoRetryOnNetwork(it) },
                testTag = "setting_toggle_auto_retry"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Movie,
                title = "Preferred Video Quality",
                subtitle = defaultVideoQuality,
                onClick = { showVideoQualityDialog = true },
                testTag = "setting_item_video_quality"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Audiotrack,
                title = "Preferred Audio Quality",
                subtitle = defaultAudioQuality,
                onClick = { showAudioQualityDialog = true },
                testTag = "setting_item_audio_quality"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Layers,
                title = "Simultaneous Downloads",
                subtitle = "$maxConcurrentDownloads download${if (maxConcurrentDownloads > 1) "s" else ""} at the same time",
                onClick = { showConcurrentDialog = true },
                testTag = "setting_item_concurrent"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Speed,
                title = "Turbo 8-Thread Acceleration",
                subtitle = "Use up to 8 parallel sockets with work-stealing for max speed",
                checked = downloadAcceleration,
                onCheckedChange = { viewModel.setDownloadAcceleration(it) },
                testTag = "setting_toggle_turbo_acceleration"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Memory,
                title = "Write Buffer Size",
                subtitle = "$bufferSizeKb KB (Larger buffer boosts high-speed writes)",
                onClick = { showBufferSizeDialog = true },
                testTag = "setting_item_buffer_size"
            )
        }

        // ==========================================
        // 1b. SMART PLAYBACK & NETWORK QUALITY
        // ==========================================
        SettingsSection(title = "SMART PLAYBACK & DATA") {
            SettingsToggleItem(
                icon = Icons.Filled.SkipNext,
                title = "Auto-Play Next Video",
                subtitle = "Automatically play the next recommended video when current one ends",
                checked = autoPlayNext,
                onCheckedChange = { viewModel.setAutoPlayNext(it) },
                testTag = "setting_toggle_auto_play_next"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Wifi,
                title = "Wi-Fi Stream Quality",
                subtitle = streamQualityLabel(wifiStreamQuality),
                onClick = { showWifiQualityDialog = true },
                testTag = "setting_item_wifi_stream_quality"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.SignalCellularAlt,
                title = "Mobile Data Stream Quality",
                subtitle = streamQualityLabel(mobileStreamQuality),
                onClick = { showMobileQualityDialog = true },
                testTag = "setting_item_mobile_stream_quality"
            )
        }

        // ==========================================
        // 2. APPEARANCE & ALERTS
        // ==========================================
        SettingsSection(title = "APPEARANCE & ALERTS") {
            SettingsItem(
                icon = when (theme) {
                    AppTheme.DARK -> Icons.Filled.DarkMode
                    AppTheme.LIGHT -> Icons.Filled.LightMode
                    AppTheme.SYSTEM -> Icons.Filled.BrightnessAuto
                },
                title = "App Theme",
                subtitle = when (theme) {
                    AppTheme.DARK -> "Obsidian Dark"
                    AppTheme.LIGHT -> "Crystal Light"
                    AppTheme.SYSTEM -> "Follow System"
                },
                onClick = { showThemeDialog = true },
                testTag = "setting_item_theme"
            )

            // Instant 1-tap Dark / Light / System segmented switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElegantDarkBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                InlineThemeSegment(
                    label = "Dark",
                    icon = Icons.Filled.DarkMode,
                    selected = theme == AppTheme.DARK,
                    onClick = { viewModel.setTheme(AppTheme.DARK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_segment_dark")
                )
                InlineThemeSegment(
                    label = "Light",
                    icon = Icons.Filled.LightMode,
                    selected = theme == AppTheme.LIGHT,
                    onClick = { viewModel.setTheme(AppTheme.LIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_segment_light")
                )
                InlineThemeSegment(
                    label = "System",
                    icon = Icons.Filled.BrightnessAuto,
                    selected = theme == AppTheme.SYSTEM,
                    onClick = { viewModel.setTheme(AppTheme.SYSTEM) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_segment_system")
                )
            }

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Notifications,
                title = "Download Notifications",
                subtitle = "Show live download progress and completion notifications",
                checked = notificationsEnabled,
                onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                testTag = "setting_toggle_notifications"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Vibration,
                title = "Haptic Vibration",
                subtitle = "Subtle vibration feedback on actions and completions",
                checked = hapticFeedbackEnabled,
                onCheckedChange = { viewModel.setHapticFeedbackEnabled(it) },
                testTag = "setting_toggle_haptics"
            )
        }

        // ==========================================
        // 3. STORAGE & DATA MANAGEMENT
        // ==========================================
        SettingsSection(title = "STORAGE & DATA") {
            SettingsItem(
                icon = Icons.Filled.Folder,
                title = "Download Storage Folder",
                subtitle = "Movies/SmartDownloader & Music/SmartDownloader",
                onClick = {
                    Toast.makeText(context, "Storage path: $downloadDirectory", Toast.LENGTH_SHORT).show()
                },
                testTag = "setting_item_storage_path"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.CleaningServices,
                title = "Clear Temporary Cache",
                subtitle = "Remove temporary chunk files to free device storage",
                onClick = {
                    try {
                        context.cacheDir.deleteRecursively()
                        Toast.makeText(context, "App cache cleared successfully", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Could not clear cache: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                },
                testTag = "setting_item_clear_cache"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.DeleteSweep,
                title = "Clear Download History",
                subtitle = "Clear download records from database",
                onClick = { showClearHistoryDialog = true },
                testTag = "setting_item_clear_history"
            )
        }

        // ==========================================
        // 4. ABOUT & UPDATES
        // ==========================================
        SettingsSection(title = "ABOUT & APP") {
            SettingsItem(
                icon = Icons.Filled.Info,
                title = "About Smart Video Downloader",
                subtitle = "Version $appVersion • Tap to view developer info & details",
                onClick = onNavigateToAbout,
                testTag = "setting_item_about"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.SystemUpdate,
                title = "Check for Updates",
                subtitle = when (val state = updateCheckState) {
                    is UpdateCheckState.Checking -> "Checking GitHub for new releases..."
                    is UpdateCheckState.UpdateAvailable -> "Update available: v${state.updateInfo.latestVersionName} • Tap to download"
                    is UpdateCheckState.LatestVersionInstalled -> "You're up to date (v${state.currentVersion})"
                    is UpdateCheckState.Error -> "Update check failed • Tap to retry"
                    else -> "Check GitHub for the latest version"
                },
                onClick = {
                    if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                        viewModel.openUpdateDialog()
                    } else {
                        viewModel.checkForUpdates(silent = false)
                    }
                },
                testTag = "setting_item_check_update"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // ==========================================
    // DIALOGS FOR CONTROLLABLE SETTINGS
    // ==========================================

    // 1. Theme Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("App Theme", color = ElegantTextPrimary) },
            text = {
                Column {
                    ThemeOption(
                        title = "Dark Theme (Default)",
                        selected = theme == AppTheme.DARK,
                        onSelect = {
                            viewModel.setTheme(AppTheme.DARK)
                            showThemeDialog = false
                        }
                    )
                    ThemeOption(
                        title = "Light Theme",
                        selected = theme == AppTheme.LIGHT,
                        onSelect = {
                            viewModel.setTheme(AppTheme.LIGHT)
                            showThemeDialog = false
                        }
                    )
                    ThemeOption(
                        title = "System Default",
                        selected = theme == AppTheme.SYSTEM,
                        onSelect = {
                            viewModel.setTheme(AppTheme.SYSTEM)
                            showThemeDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 2. Video Quality Dialog
    if (showVideoQualityDialog) {
        val qualities = listOf("Best Available", "1080p FHD", "720p HD", "480p SD", "360p")
        AlertDialog(
            onDismissRequest = { showVideoQualityDialog = false },
            title = { Text("Preferred Video Quality", color = ElegantTextPrimary) },
            text = {
                Column {
                    qualities.forEach { q ->
                        ThemeOption(
                            title = q,
                            selected = defaultVideoQuality == q,
                            onSelect = {
                                viewModel.setDefaultVideoQuality(q)
                                showVideoQualityDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVideoQualityDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 3. Audio Quality Dialog
    if (showAudioQualityDialog) {
        val audioQualities = listOf("High (320 kbps)", "Standard (256 kbps)", "Medium (128 kbps)", "Low (64 kbps)")
        AlertDialog(
            onDismissRequest = { showAudioQualityDialog = false },
            title = { Text("Preferred Audio Quality", color = ElegantTextPrimary) },
            text = {
                Column {
                    audioQualities.forEach { q ->
                        ThemeOption(
                            title = q,
                            selected = defaultAudioQuality == q,
                            onSelect = {
                                viewModel.setDefaultAudioQuality(q)
                                showAudioQualityDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioQualityDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 4. Concurrent Downloads Dialog
    if (showConcurrentDialog) {
        val options = listOf(1, 2, 3, 4, 5, 6)
        AlertDialog(
            onDismissRequest = { showConcurrentDialog = false },
            title = { Text("Simultaneous Downloads", color = ElegantTextPrimary) },
            text = {
                Column {
                    options.forEach { count ->
                        ThemeOption(
                            title = "$count Download${if (count > 1) "s" else ""}",
                            selected = maxConcurrentDownloads == count,
                            onSelect = {
                                viewModel.setMaxConcurrentDownloads(count)
                                showConcurrentDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showConcurrentDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 4b. Write Buffer Size Dialog
    if (showBufferSizeDialog) {
        val bufferOptions = listOf(256, 512, 1024)
        AlertDialog(
            onDismissRequest = { showBufferSizeDialog = false },
            title = { Text("Write Buffer Size", color = ElegantTextPrimary) },
            text = {
                Column {
                    bufferOptions.forEach { sizeKb ->
                        val label = if (sizeKb == 512) "$sizeKb KB (Recommended)" else "$sizeKb KB"
                        ThemeOption(
                            title = label,
                            selected = bufferSizeKb == sizeKb,
                            onSelect = {
                                viewModel.setBufferSizeKb(sizeKb)
                                showBufferSizeDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBufferSizeDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 5. Clear History Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Download History", color = ElegantTextPrimary) },
            text = {
                Text(
                    "Are you sure you want to clear all download history records? Downloaded files on your device storage will not be deleted.",
                    color = ElegantTextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 6. Wi-Fi Stream Quality Dialog
    if (showWifiQualityDialog) {
        val options = listOf("auto", "hd1080", "hd720", "large", "medium")
        AlertDialog(
            onDismissRequest = { showWifiQualityDialog = false },
            title = { Text("Wi-Fi Stream Quality", color = ElegantTextPrimary) },
            text = {
                Column {
                    options.forEach { code ->
                        ThemeOption(
                            title = streamQualityLabel(code),
                            selected = wifiStreamQuality == code,
                            onSelect = {
                                viewModel.setWifiStreamQuality(code)
                                showWifiQualityDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWifiQualityDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 7. Mobile Data Stream Quality Dialog
    if (showMobileQualityDialog) {
        val options = listOf("auto", "hd720", "large", "medium", "small")
        AlertDialog(
            onDismissRequest = { showMobileQualityDialog = false },
            title = { Text("Mobile Data Stream Quality", color = ElegantTextPrimary) },
            text = {
                Column {
                    options.forEach { code ->
                        ThemeOption(
                            title = streamQualityLabel(code),
                            selected = mobileStreamQuality == code,
                            onSelect = {
                                viewModel.setMobileStreamQuality(code)
                                showMobileQualityDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMobileQualityDialog = false }) {
                    Text("Done", color = ElegantLavender)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }
}

private fun streamQualityLabel(code: String): String = when (code) {
    "hd1080" -> "1080p Full HD"
    "hd720" -> "720p HD"
    "large" -> "480p SD"
    "medium" -> "360p (Data Saver)"
    "small" -> "240p (Ultra Saver)"
    else -> "Auto (Recommended)"
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            ),
            color = ElegantLavender,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(ElegantDeepPlum),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElegantLavender,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ElegantTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = ElegantTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = ElegantTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ElegantDeepPlum),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElegantLavender,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElegantTextPrimary
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = ElegantTextSecondary
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ElegantDarkBg,
                checkedTrackColor = ElegantLavender,
                uncheckedThumbColor = ElegantTextMuted,
                uncheckedTrackColor = ElegantDarkBg
            )
        )
    }
}

@Composable
private fun ThemeOption(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = ElegantLavender)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = ElegantTextPrimary)
    }
}

@Composable
private fun InlineThemeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ElegantDeepPlum else ElegantDarkBg,
        border = if (selected) BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.55f)) else null,
        modifier = modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ElegantLavender else ElegantTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp
                ),
                color = if (selected) ElegantLavender else ElegantTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
