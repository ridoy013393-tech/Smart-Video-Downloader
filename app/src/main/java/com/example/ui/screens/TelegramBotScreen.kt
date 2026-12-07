package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.telegram.TelegramActivityLog
import com.example.ui.MainViewModel
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TelegramBotScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val botToken by viewModel.telegramBotToken.collectAsStateWithLifecycle()
    val chatId by viewModel.telegramChatId.collectAsStateWithLifecycle()
    val isBotEnabled by viewModel.telegramBotEnabled.collectAsStateWithLifecycle()
    val sendVideoBack by viewModel.telegramSendVideoBack.collectAsStateWithLifecycle()
    val runInBackground by viewModel.telegramRunInBackground.collectAsStateWithLifecycle()
    val autoDownload by viewModel.telegramAutoDownload.collectAsStateWithLifecycle()
    val audioOnlyMode by viewModel.telegramAudioOnlyMode.collectAsStateWithLifecycle()
    val isPolling by viewModel.isTelegramPolling.collectAsStateWithLifecycle()
    val botInfo by viewModel.telegramBotInfo.collectAsStateWithLifecycle()
    val activityLogs by viewModel.telegramActivityLogs.collectAsStateWithLifecycle()

    var editedToken by remember(botToken) { mutableStateOf(botToken) }
    var editedChatId by remember(chatId) { mutableStateOf(chatId) }
    var isCheckingConnection by remember { mutableStateOf(false) }
    var isSendingTestMessage by remember { mutableStateOf(false) }
    var isSimulatingLink by remember { mutableStateOf(false) }
    var testSimulatedUrl by remember { mutableStateOf("https://www.tiktok.com/@tiktok/video/7680921157498965262") }
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var selectedLogFilter by remember { mutableStateOf("ALL") }

    val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val filteredLogs = remember(activityLogs, selectedLogFilter) {
        when (selectedLogFilter) {
            "DOWNLOADS" -> activityLogs.filter { it.type == TelegramActivityLog.LogType.DOWNLOAD }
            "ERRORS" -> activityLogs.filter { it.type == TelegramActivityLog.LogType.ERROR }
            "SUCCESS" -> activityLogs.filter { it.type == TelegramActivityLog.LogType.SUCCESS }
            else -> activityLogs
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("telegram_bot_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Bot Status Card (AppHeader handles title & back navigation)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, if (isPolling) ElegantSuccess.copy(alpha = 0.5f) else ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                if (isPolling) ElegantSuccess.copy(alpha = 0.25f) else ElegantDeepPlum,
                                                ElegantLavender.copy(alpha = 0.15f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SmartToy,
                                    contentDescription = null,
                                    tint = if (isPolling) ElegantSuccess else ElegantLavender,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = botInfo?.firstName ?: "Smart Downloader Bot",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantTextPrimary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${botInfo?.username ?: "Permission51_bot"}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElegantLavender
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• Dev @ridoy4215",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = ElegantTextMuted
                                    )
                                }
                            }
                        }

                        // Status Badge + Connection Test Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPolling) ElegantSuccess.copy(alpha = 0.16f) else ElegantDarkBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPolling) ElegantSuccess.copy(alpha = 0.55f) else ElegantDarkBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (isPolling) ElegantSuccess else ElegantTextMuted)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isPolling) "LIVE" else "OFFLINE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isPolling) ElegantSuccess else ElegantTextMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElegantDarkBg,
                                border = BorderStroke(1.dp, ElegantDarkBorder),
                                modifier = Modifier.size(32.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        isCheckingConnection = true
                                        viewModel.testTelegramBotConnection { _, message ->
                                            isCheckingConnection = false
                                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (isCheckingConnection) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = ElegantLavender,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Test Connection",
                                            tint = ElegantLavender,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Key Specs Bar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ElegantDarkBg.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "Chat Connection", fontSize = 10.sp, color = ElegantTextMuted)
                                Text(
                                    text = if (chatId.isNotBlank()) "Linked (ID: $chatId)" else "Auto-detecting...",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (chatId.isNotBlank()) ElegantSuccess else ElegantLavender
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "Download Storage", fontSize = 10.sp, color = ElegantTextMuted)
                                Text(
                                    text = "Movies/SmartDownloader",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ElegantTextSecondary
                                )
                            }
                        }
                    }

                    // Bot Active Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bot Link Listener",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = "Keep bot listening for video download requests",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary
                            )
                        }

                        Switch(
                            checked = isBotEnabled,
                            onCheckedChange = { viewModel.setTelegramBotEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantDeepPlum,
                                checkedTrackColor = ElegantLavender,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            )
                        )
                    }

                    // Quick Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/Permission51_bot"))
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = ElegantDeepPlum
                            ),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("open_bot_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Bot", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString("https://t.me/Permission51_bot"))
                                Toast.makeText(context, "Bot link copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Simple Step-by-Step Guide (সহজ নির্দেশিকা)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "How to Download Videos via Telegram",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StepRow(
                            stepNumber = "1",
                            title = "Open Bot",
                            text = "Tap the 'Open @Permission51_bot' button above to open Telegram."
                        )
                        StepRow(
                            stepNumber = "2",
                            title = "Press Start (/start)",
                            text = "Send /start to the bot. Your Chat ID connects automatically!"
                        )
                        StepRow(
                            stepNumber = "3",
                            title = "Send any Video Link",
                            text = "Send or share any YouTube, TikTok, Facebook, or Instagram link to the bot."
                        )
                        StepRow(
                            stepNumber = "4",
                            title = "Instant Auto-Download",
                            text = "The bot processes the link and saves high-definition video directly to your phone's Gallery!"
                        )
                    }
                }
            }
        }

        // 4. Smart Automation & Feature Settings
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "SMART AUTOMATION FEATURES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = ElegantLavender
                    )

                    // 1. Auto Download on link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Download Mode",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = if (autoDownload) "Auto-download best format immediately (Prompt disabled)" else "Manual choice: Shows HD, Normal & Audio buttons before downloading",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = if (autoDownload) ElegantLavender else ElegantTextSecondary
                            )
                        }

                        Switch(
                            checked = autoDownload,
                            onCheckedChange = { viewModel.setTelegramAutoDownload(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantDeepPlum,
                                checkedTrackColor = ElegantLavender,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            )
                        )
                    }

                    HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                    // 2. Send Video Back to Telegram
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Send Video/Audio Back to Chat",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = "Upload completed file directly to your Telegram chat (up to 50MB)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary
                            )
                        }

                        Switch(
                            checked = sendVideoBack,
                            onCheckedChange = { viewModel.setTelegramSendVideoBack(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantDeepPlum,
                                checkedTrackColor = ElegantLavender,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            )
                        )
                    }

                    HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                    // 3. Audio Extraction Mode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Audio Only (MP3) Mode",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ElegantTextPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Extract and download audio MP3 tracks from video links",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary
                            )
                        }

                        Switch(
                            checked = audioOnlyMode,
                            onCheckedChange = { viewModel.setTelegramAudioOnlyMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantDeepPlum,
                                checkedTrackColor = ElegantLavender,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            )
                        )
                    }

                    HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                    // 4. Background Service 24/7
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "24/7 Background Service",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                            Text(
                                text = "Keep listening and downloading when app is closed or phone is locked",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = ElegantTextSecondary
                            )
                        }

                        Switch(
                            checked = runInBackground,
                            onCheckedChange = { viewModel.setTelegramRunInBackground(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantDeepPlum,
                                checkedTrackColor = ElegantLavender,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            )
                        )
                    }

                    HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                    // 5. Battery Optimization Whitelist Helper
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ElegantDarkBg,
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BatteryAlert,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Unrestricted Battery Mode",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ElegantTextPrimary
                                    )
                                    Text(
                                        text = "Ensure MIUI/OneUI doesn't sleep background bot",
                                        fontSize = 10.sp,
                                        color = ElegantTextSecondary
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Please open device Battery Settings", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantDeepPlum,
                                    contentColor = ElegantLavender
                                ),
                                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Optimize", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 5. In-App Interactive Bot Simulator / Tester
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Interactive Bot Tester",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                        }

                        Text(
                            text = "Test in 1-Click",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ElegantLavender
                        )
                    }

                    Text(
                        text = "Verify that the bot receives links and downloads directly into the app gallery.",
                        fontSize = 11.sp,
                        color = ElegantTextSecondary
                    )

                    OutlinedTextField(
                        value = testSimulatedUrl,
                        onValueChange = { testSimulatedUrl = it },
                        label = { Text("Video URL to simulate", fontSize = 11.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ElegantDarkBg,
                            unfocusedContainerColor = ElegantDarkBg,
                            focusedBorderColor = ElegantLavender,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantTextPrimary,
                            unfocusedTextColor = ElegantTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                isSendingTestMessage = true
                                viewModel.sendTelegramTestMessage { success, msg ->
                                    isSendingTestMessage = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isSendingTestMessage,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            if (isSendingTestMessage) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ElegantLavender, strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Send Hello", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElegantLavender)
                            }
                        }

                        Button(
                            onClick = {
                                isSimulatingLink = true
                                viewModel.simulateTelegramLink(testSimulatedUrl) { success, msg ->
                                    isSimulatingLink = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isSimulatingLink,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = ElegantDeepPlum
                            ),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            if (isSimulatingLink) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ElegantDeepPlum, strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 6. Interactive Bot Commands Cheat Sheet
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Supported Bot Commands",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CommandItem(cmd = "/start", desc = "Welcome menu, guide & quick action buttons")
                        CommandItem(cmd = "/status", desc = "Check download queue, storage & engine health")
                        CommandItem(cmd = "/recent", desc = "View the last 5 downloaded video files")
                        CommandItem(cmd = "/ping", desc = "Measure bot server latency and connectivity")
                        CommandItem(cmd = "/cancel", desc = "Cancel active video downloads")
                    }
                }
            }
        }

        // 7. Advanced Credentials Card (Expandable)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedSettings = !showAdvancedSettings },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Credentials & Custom Bot Setup",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElegantTextPrimary
                            )
                        }

                        Icon(
                            imageVector = if (showAdvancedSettings) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = ElegantLavender
                        )
                    }

                    AnimatedVisibility(visible = showAdvancedSettings) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = editedToken,
                                onValueChange = {
                                    editedToken = it
                                    viewModel.setTelegramBotToken(it)
                                },
                                label = { Text("Bot API Token") },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = ElegantDarkBg,
                                    unfocusedContainerColor = ElegantDarkBg,
                                    focusedBorderColor = ElegantLavender,
                                    unfocusedBorderColor = ElegantDarkBorder,
                                    focusedTextColor = ElegantTextPrimary,
                                    unfocusedTextColor = ElegantTextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("telegram_token_input"),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = editedChatId,
                                onValueChange = {
                                    editedChatId = it
                                    viewModel.setTelegramChatId(it)
                                },
                                label = { Text("Target Chat ID (Auto-detected on /start)") },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = ElegantDarkBg,
                                    unfocusedContainerColor = ElegantDarkBg,
                                    focusedBorderColor = ElegantLavender,
                                    unfocusedBorderColor = ElegantDarkBorder,
                                    focusedTextColor = ElegantTextPrimary,
                                    unfocusedTextColor = ElegantTextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("telegram_chat_id_input"),
                                singleLine = true
                            )

                            Button(
                                onClick = {
                                    viewModel.resetTelegramToDefaults()
                                    editedToken = viewModel.telegramBotToken.value
                                    editedChatId = viewModel.telegramChatId.value
                                    Toast.makeText(context, "Reset to default @Permission51_bot credentials", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantDeepPlum,
                                    contentColor = ElegantLavender
                                ),
                                border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset to Default Bot Settings", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 8. Live Activity & Download Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REAL-TIME BOT LOGS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = ElegantLavender,
                    modifier = Modifier.padding(start = 4.dp)
                )

                if (activityLogs.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            viewModel.clearTelegramLogs()
                            Toast.makeText(context, "Logs cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear logs",
                            tint = ElegantTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedLogFilter == "ALL",
                    onClick = { selectedLogFilter = "ALL" },
                    label = { Text("All (${activityLogs.size})", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElegantLavender,
                        selectedLabelColor = ElegantDeepPlum,
                        containerColor = ElegantDarkSurface,
                        labelColor = ElegantTextSecondary
                    )
                )
                FilterChip(
                    selected = selectedLogFilter == "DOWNLOADS",
                    onClick = { selectedLogFilter = "DOWNLOADS" },
                    label = { Text("Downloads", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElegantLavender,
                        selectedLabelColor = ElegantDeepPlum,
                        containerColor = ElegantDarkSurface,
                        labelColor = ElegantTextSecondary
                    )
                )
                FilterChip(
                    selected = selectedLogFilter == "ERRORS",
                    onClick = { selectedLogFilter = "ERRORS" },
                    label = { Text("Errors", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElegantError.copy(alpha = 0.2f),
                        selectedLabelColor = ElegantError,
                        containerColor = ElegantDarkSurface,
                        labelColor = ElegantTextSecondary
                    )
                )
            }
        }

        // Log Items
        if (filteredLogs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface.copy(alpha = 0.6f)),
                    border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = null,
                            tint = ElegantTextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No bot events yet",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantTextSecondary
                        )
                        Text(
                            text = "Send a YouTube or TikTok link to @Permission51_bot to see real-time download events.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = ElegantTextMuted,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElegantDarkSurface,
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = when (log.type) {
                                TelegramActivityLog.LogType.SUCCESS -> Icons.Filled.CheckCircle
                                TelegramActivityLog.LogType.DOWNLOAD -> Icons.Filled.Download
                                TelegramActivityLog.LogType.ERROR -> Icons.Filled.Error
                                TelegramActivityLog.LogType.INFO -> Icons.Filled.Info
                            },
                            contentDescription = null,
                            tint = when (log.type) {
                                TelegramActivityLog.LogType.SUCCESS -> ElegantSuccess
                                TelegramActivityLog.LogType.DOWNLOAD -> ElegantLavender
                                TelegramActivityLog.LogType.ERROR -> ElegantError
                                TelegramActivityLog.LogType.INFO -> ElegantLavender
                            },
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = log.message,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = ElegantTextPrimary
                                )
                                Text(
                                    text = dateFormat.format(Date(log.timestamp)),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = ElegantTextMuted
                                )
                            }

                            if (!log.detail.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = log.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = ElegantTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StepRow(
    stepNumber: String,
    title: String,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = ElegantLavender.copy(alpha = 0.15f),
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stepNumber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElegantLavender
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                ),
                color = ElegantTextPrimary
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                ),
                color = ElegantTextSecondary
            )
        }
    }
}

@Composable
private fun CommandItem(
    cmd: String,
    desc: String
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ElegantDarkBg,
        border = BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                clipboardManager.setText(AnnotatedString(cmd))
                Toast.makeText(context, "Copied $cmd", Toast.LENGTH_SHORT).show()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cmd,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ElegantLavender,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "• $desc",
                    fontSize = 11.sp,
                    color = ElegantTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy command",
                tint = ElegantTextMuted,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
