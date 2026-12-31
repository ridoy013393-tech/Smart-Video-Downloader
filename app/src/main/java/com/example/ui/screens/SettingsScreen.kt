package com.example.ui.screens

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
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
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

/**
 * Clean, minimal Settings screen keeping only essential everyday controls.
 */
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateToAbout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val defaultVideoQuality by viewModel.defaultVideoQuality.collectAsStateWithLifecycle()
    val autoPlayNext by viewModel.autoPlayNext.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()

    var showVideoQualityDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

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
        // 1. PREFERENCES
        SettingsSection(title = "PREFERENCES") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElegantTextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
            }

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Wifi,
                title = "Wi-Fi Only Downloads",
                subtitle = "Save mobile data by downloading on Wi-Fi only",
                checked = wifiOnly,
                onCheckedChange = { viewModel.setWifiOnly(it) },
                testTag = "setting_toggle_wifi_only"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Movie,
                title = "Default Video Quality",
                subtitle = defaultVideoQuality,
                onClick = { showVideoQualityDialog = true },
                testTag = "setting_item_video_quality"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.SkipNext,
                title = "Auto-Play Next Video",
                subtitle = "Automatically play the next video when one ends",
                checked = autoPlayNext,
                onCheckedChange = { viewModel.setAutoPlayNext(it) },
                testTag = "setting_toggle_auto_play_next"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsToggleItem(
                icon = Icons.Filled.Notifications,
                title = "Notifications",
                subtitle = "Show download progress & completion alerts",
                checked = notificationsEnabled,
                onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                testTag = "setting_toggle_notifications"
            )
        }

        // 2. STORAGE
        SettingsSection(title = "STORAGE") {
            SettingsItem(
                icon = Icons.Filled.CleaningServices,
                title = "Clear Cache",
                subtitle = "Free space by removing temporary files",
                onClick = {
                    try {
                        context.cacheDir.listFiles()?.forEach { child ->
                            if (!child.name.startsWith("youtubedl")) {
                                child.deleteRecursively()
                            }
                        }
                        Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, "Could not clear cache", Toast.LENGTH_SHORT).show()
                    }
                },
                testTag = "setting_item_clear_cache"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.DeleteSweep,
                title = "Clear Download History",
                subtitle = "Downloaded files on your phone will stay safe",
                onClick = { showClearHistoryDialog = true },
                testTag = "setting_item_clear_history"
            )
        }

        // 3. APP & UPDATES
        SettingsSection(title = "APP") {
            SettingsItem(
                icon = Icons.Filled.Speed,
                title = "Video Engine (On-Device)",
                subtitle = when (val st = engineState) {
                    is com.example.data.remote.OnDeviceEngineState.Ready -> {
                        val verText = if (st.version.isNotBlank() && !st.version.equals("built-in", true)) {
                            "v${st.version}"
                        } else {
                            "Built-in"
                        }
                        val extras = buildList {
                            if (st.hasFfmpeg) add("4K FFmpeg")
                            if (st.hasAria2c) add("16x aria2c")
                        }.joinToString(" • ")
                        if (extras.isNotEmpty()) "$verText • $extras • Tap to update"
                        else "$verText • Tap to update"
                    }
                    is com.example.data.remote.OnDeviceEngineState.Initializing -> "Setting up phone engine..."
                    is com.example.data.remote.OnDeviceEngineState.Updating -> "Updating engine..."
                    is com.example.data.remote.OnDeviceEngineState.Error -> "Engine error • Tap to retry"
                    else -> "Phone IP mode (No server) • Tap to update"
                },
                onClick = {
                    if (engineState !is com.example.data.remote.OnDeviceEngineState.Updating) {
                        Toast.makeText(context, "Updating video engine...", Toast.LENGTH_SHORT).show()
                        viewModel.updateVideoEngine { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                testTag = "setting_item_update_engine"
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.SystemUpdate,
                title = "Check for Updates",
                subtitle = when (val state = updateCheckState) {
                    is UpdateCheckState.Checking -> "Checking for new version..."
                    is UpdateCheckState.UpdateAvailable -> "New update: v${state.updateInfo.latestVersionName} • Tap to install"
                    is UpdateCheckState.LatestVersionInstalled -> "Up to date (v${state.currentVersion})"
                    is UpdateCheckState.Error -> "Check failed • Tap to retry"
                    else -> "Current version v$appVersion"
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

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            SettingsItem(
                icon = Icons.Filled.Info,
                title = "About",
                subtitle = "Smart Video Downloader v$appVersion",
                onClick = onNavigateToAbout,
                testTag = "setting_item_about"
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showVideoQualityDialog) {
        val qualities = listOf("Best Available", "2160p 4K UHD", "1440p 2K QHD", "1080p FHD", "720p HD", "480p SD", "360p")
        AlertDialog(
            onDismissRequest = { showVideoQualityDialog = false },
            title = { Text("Default Video Quality", color = ElegantTextPrimary) },
            text = {
                Column {
                    qualities.forEach { q ->
                        QualityOptionRow(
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

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Download History", color = ElegantTextPrimary) },
            text = {
                Text(
                    "Remove all records from download history? Saved video and audio files will not be deleted.",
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
private fun QualityOptionRow(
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
