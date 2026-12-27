package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.FileUtils

@Composable
fun DownloadItemCard(
    entity: DownloadEntity,
    liveProgress: DownloadProgressInfo?,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onRetry: (Long) -> Unit,
    onSchedule: ((DownloadEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val status = liveProgress?.status ?: entity.status
    val downloadedBytes = liveProgress?.downloadedBytes ?: entity.downloadedBytes
    val liveTotalBytes = liveProgress?.totalBytes ?: 0L
    val totalBytes = if (liveTotalBytes > 0L) liveTotalBytes else entity.totalBytes
    val speed = liveProgress?.speedBytesPerSec ?: entity.speedBytesPerSec
    val eta = liveProgress?.remainingSeconds ?: entity.remainingSeconds
    val percent = liveProgress?.progressPercentage ?: if (totalBytes > 0) ((downloadedBytes * 100) / totalBytes).toInt() else 0
    val animatedProgress by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        label = "progress"
    )

    val cardBorderColor = when {
        status == DownloadStatus.DOWNLOADING -> ElegantLavender.copy(alpha = 0.35f)
        status == DownloadStatus.FAILED -> ElegantError.copy(alpha = 0.4f)
        else -> ElegantDarkBorder
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("download_item_${entity.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = ElegantDarkCard
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Schedule / Wi-Fi Active Badge (Compact)
            val scheduledAt = entity.scheduledTime
            val isScheduled = scheduledAt != null && scheduledAt > System.currentTimeMillis()
            val isWifiWaiting = entity.resumeOnWifi

            if (isScheduled || isWifiWaiting) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElegantDeepPlum.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isWifiWaiting) Icons.Filled.Wifi else Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                isScheduled && isWifiWaiting && scheduledAt != null -> {
                                    val timeStr = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                                        .format(java.util.Date(scheduledAt))
                                    "Scheduled $timeStr • Resumes on Wi-Fi"
                                }
                                isScheduled && scheduledAt != null -> {
                                    val timeStr = java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault())
                                        .format(java.util.Date(scheduledAt))
                                    "Scheduled to resume at $timeStr"
                                }
                                else -> "Waiting for Wi-Fi connection"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = ElegantLavender,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Top section: Thumbnail + Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElegantDarkBg)
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!entity.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = entity.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (entity.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                            contentDescription = null,
                            tint = if (entity.mediaType == MediaType.AUDIO) ElegantSuccess else ElegantLavender,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = ElegantTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entity.quality} • ${entity.format.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val statusText = when {
                            liveProgress?.isMuxing == true -> "Merging..."
                            status == DownloadStatus.COMPLETED -> "100%"
                            status == DownloadStatus.PAUSED -> "$percent% • Paused"
                            status == DownloadStatus.FAILED -> "Failed"
                            status == DownloadStatus.PENDING -> "Queued"
                            else -> "$percent%"
                        }
                        val statusColor = when {
                            liveProgress?.isMuxing == true -> ElegantLavender
                            status == DownloadStatus.COMPLETED -> ElegantSuccess
                            status == DownloadStatus.FAILED -> ElegantError
                            status == DownloadStatus.PAUSED -> ElegantTextSecondary
                            status == DownloadStatus.PENDING -> ElegantTextMuted
                            else -> AccentCyan
                        }

                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = statusColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Progress Bar + Stats
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ElegantDarkBg)
                ) {
                    val fillBrush = when (status) {
                        DownloadStatus.FAILED -> Brush.horizontalGradient(listOf(ElegantError, ElegantError))
                        DownloadStatus.PAUSED -> Brush.horizontalGradient(listOf(ElegantTextMuted, ElegantTextMuted))
                        DownloadStatus.COMPLETED -> Brush.horizontalGradient(listOf(ElegantSuccess, ElegantSuccess))
                        else -> Brush.horizontalGradient(listOf(ElegantLavender, AccentCyan))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress)
                            .clip(RoundedCornerShape(6.dp))
                            .background(fillBrush)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (totalBytes > 0) {
                            "${FileUtils.formatFileSize(downloadedBytes)} / ${FileUtils.formatFileSize(totalBytes)}"
                        } else {
                            FileUtils.formatFileSize(downloadedBytes)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ElegantTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (status == DownloadStatus.DOWNLOADING && speed > 0 && liveProgress?.isMuxing != true) {
                            Text(
                                text = FileUtils.formatSpeed(speed),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                color = AccentCyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        if (status == DownloadStatus.DOWNLOADING && eta > 0) {
                            Text(
                                text = "ETA ${FileUtils.formatEta(eta)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = ElegantLavender,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Control Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (status) {
                    DownloadStatus.DOWNLOADING -> {
                        Button(
                            onClick = { onPause(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = Color(0xFF0B0D14)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("pause_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pause", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }

                        Surface(
                            modifier = Modifier.size(38.dp),
                            color = ElegantDarkBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantError,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.PAUSED, DownloadStatus.PENDING -> {
                        Button(
                            onClick = { onResume(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = Color(0xFF0B0D14)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("resume_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Resume",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Resume", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }

                        if (onSchedule != null) {
                            Surface(
                                modifier = Modifier.size(38.dp),
                                color = if (entity.scheduledTime != null || entity.resumeOnWifi) ElegantDeepPlum else ElegantDarkBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (entity.scheduledTime != null || entity.resumeOnWifi) ElegantLavender else ElegantDarkBorder
                                )
                            ) {
                                IconButton(
                                    onClick = { onSchedule(entity) },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("schedule_button_${entity.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = "Schedule",
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.size(38.dp),
                            color = ElegantDarkBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantError,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.FAILED -> {
                        Button(
                            onClick = { onRetry(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantError,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("retry_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Retry",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }

                        Surface(
                            modifier = Modifier.size(38.dp),
                            color = ElegantDarkBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.COMPLETED -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            color = ElegantSuccess.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElegantSuccess.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Download Completed",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElegantSuccess,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    else -> {}
                }
            }
        }
    }
}
