package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaType
import com.example.media.AudioToolsHelper
import com.example.media.MediaTrack
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import kotlinx.coroutines.launch

/**
 * Private Vault Dialog protected by a SHA-256 hashed 4-digit PIN.
 * Users can set/verify their PIN and play or restore locked files.
 */
@Composable
fun PrivateVaultDialog(
    hasPin: Boolean,
    vaultTracks: List<MediaTrack>,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onPlayTrack: (MediaTrack) -> Unit,
    onRestoreTrack: (MediaTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isUnlocked by remember { mutableStateOf(false) }
    var isCreatingPin by remember { mutableStateOf(!hasPin) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submitDigit(d: String) {
        if (pinInput.length >= 4) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMsg = null
        pinInput += d
        if (pinInput.length == 4) {
            if (isCreatingPin) {
                val first = firstPin
                if (first == null) {
                    firstPin = pinInput
                    pinInput = ""
                } else if (first == pinInput) {
                    onSetPin(pinInput)
                    isCreatingPin = false
                    isUnlocked = true
                    pinInput = ""
                    firstPin = null
                } else {
                    errorMsg = "পিন দুটি মেলেনি। আবার দিন।"
                    pinInput = ""
                    firstPin = null
                }
            } else {
                if (onVerifyPin(pinInput)) {
                    isUnlocked = true
                    pinInput = ""
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    errorMsg = "ভুল পিন! আবার চেষ্টা করুন।"
                    pinInput = ""
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElegantDarkSurface,
        titleContentColor = ElegantTextPrimary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = ElegantLavender
                )
                Text(
                    text = when {
                        isUnlocked -> "প্রাইভেট ভল্ট (${vaultTracks.size})"
                        isCreatingPin && firstPin == null -> "নতুন ৪ সংখ্যার পিন দিন"
                        isCreatingPin -> "পিনটি নিশ্চিত করুন"
                        else -> "প্রাইভেট ভল্ট আনলক করুন"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            if (!isUnlocked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 4 PIN Dots
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        repeat(4) { idx ->
                            val filled = idx < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) ElegantLavender else ElegantDarkBorder)
                            )
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = ElegantError,
                            style = MaterialTheme.typography.labelMedium
                        )
                    } else {
                        Text(
                            text = if (isCreatingPin) "আপনার ব্যক্তিগত ফাইল লুকিয়ে রাখতে ৪ ডিজিট পিন সেট করুন।"
                            else "আপনার লুকানো ফাইল দেখতে পিন দিন।",
                            color = ElegantTextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // Clean 3x4 numeric keypad
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("", "0", "del")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEach { key ->
                                    when (key) {
                                        "" -> Spacer(modifier = Modifier.size(56.dp))
                                        "del" -> Surface(
                                            onClick = {
                                                if (pinInput.isNotEmpty()) {
                                                    pinInput = pinInput.dropLast(1)
                                                }
                                            },
                                            shape = CircleShape,
                                            color = ElegantDarkCard,
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Delete",
                                                    tint = ElegantTextPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        else -> Surface(
                                            onClick = { submitDigit(key) },
                                            shape = CircleShape,
                                            color = ElegantDarkCard,
                                            border = BorderStroke(1.dp, ElegantDarkBorder),
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = ElegantTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (vaultTracks.isEmpty()) {
                Text(
                    text = "ভল্টে কোনো ফাইল নেই। যেকোনো ফাইল থেকে থ্রি-ডট মেনুতে গিয়ে 'ভল্টে লক করুন' ট্যাপ করে এখানে লুকাতে পারবেন।",
                    color = ElegantTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vaultTracks, key = { it.id }) { track ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElegantDarkCard,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onPlayTrack(track)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ElegantDeepPlum),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (track.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                                        contentDescription = null,
                                        tint = if (track.mediaType == MediaType.AUDIO) ElegantSuccess else ElegantLavender,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElegantTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatDurationMs(track.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElegantTextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onRestoreTrack(track) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LockOpen,
                                        contentDescription = "Restore from vault",
                                        tint = AccentCyan,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onPlayTrack(track)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play",
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isUnlocked) {
                TextButton(
                    onClick = {
                        isUnlocked = false
                        isCreatingPin = true
                        firstPin = null
                        pinInput = ""
                    }
                ) {
                    Text("পিন বদলান", color = AccentCyan)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বন্ধ করুন", color = ElegantTextSecondary)
            }
        }
    )
}

/**
 * Real Media Tools Dialog: Extract Audio (M4A) from Video + Lossless Audio/Video Trimmer.
 */
@Composable
fun MediaToolsDialog(
    track: MediaTrack,
    onCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val totalSec = (track.durationMs / 1000f).coerceAtLeast(10f)
    var range by remember(track.id) { mutableStateOf(0f..totalSec) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ElegantDarkSurface,
        titleContentColor = ElegantTextPrimary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.ContentCut, contentDescription = null, tint = ElegantLavender)
                Text("মিডিয়া টুলস", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ElegantTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Option 1: Extract Audio (M4A) from Video
                if (track.mediaType == MediaType.VIDEO) {
                    Button(
                        onClick = {
                            if (isProcessing) return@Button
                            isProcessing = true
                            statusLabel = "অডিও বের করা হচ্ছে..."
                            scope.launch {
                                val res = AudioToolsHelper.extractAudioToM4a(context, track)
                                isProcessing = false
                                res.fold(
                                    onSuccess = { out ->
                                        Toast.makeText(context, "অডিও সেভ হয়েছে: ${out.name}", Toast.LENGTH_LONG).show()
                                        onCompleted()
                                        onDismiss()
                                    },
                                    onFailure = { err ->
                                        statusLabel = err.message ?: "অডিও বের করা যায়নি।"
                                    }
                                )
                            }
                        },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantLavender,
                            contentColor = Color(0xFF090B12)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("extract_audio_btn")
                    ) {
                        Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ভিডিও → অডিও (M4A) তৈরি করুন", fontWeight = FontWeight.Bold)
                    }
                }

                // Option 2: Lossless Trim
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "অংশ কেটে নিন (Trim): ${formatDurationMs((range.start * 1000).toLong())} – ${formatDurationMs((range.endInclusive * 1000).toLong())}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ElegantTextPrimary
                    )
                    RangeSlider(
                        value = range,
                        onValueChange = { next ->
                            if (next.endInclusive - next.start >= 1f) range = next
                        },
                        valueRange = 0f..totalSec,
                        enabled = !isProcessing,
                        colors = SliderDefaults.colors(
                            thumbColor = AccentCyan,
                            activeTrackColor = AccentCyan,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                    OutlinedButton(
                        onClick = {
                            if (isProcessing) return@OutlinedButton
                            isProcessing = true
                            statusLabel = "ক্লিপ ট্রিম করা হচ্ছে..."
                            scope.launch {
                                val res = AudioToolsHelper.trimMediaClip(
                                    context = context,
                                    track = track,
                                    startMs = (range.start * 1000f).toLong(),
                                    endMs = (range.endInclusive * 1000f).toLong()
                                )
                                isProcessing = false
                                res.fold(
                                    onSuccess = { out ->
                                        Toast.makeText(context, "ট্রিম সম্পন্ন: ${out.name}", Toast.LENGTH_LONG).show()
                                        onCompleted()
                                        onDismiss()
                                    },
                                    onFailure = { err ->
                                        statusLabel = err.message ?: "ট্রিম করা যায়নি।"
                                    }
                                )
                            }
                        },
                        enabled = !isProcessing,
                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("trim_media_btn")
                    ) {
                        Icon(Icons.Filled.ContentCut, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ক্লিপ সেভ করুন", color = AccentCyan, fontWeight = FontWeight.Bold)
                    }
                }

                if (isProcessing || !statusLabel.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                color = ElegantLavender,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = statusLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isProcessing) ElegantTextSecondary else ElegantError
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) {
                Text("বাতিল", color = ElegantTextSecondary)
            }
        }
    )
}
