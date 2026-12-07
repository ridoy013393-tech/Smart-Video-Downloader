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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgressInfo
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantPlumContainer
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
    val totalBytes = if ((liveProgress?.totalBytes ?: 0L) > 0) liveProgress!!.totalBytes else entity.totalBytes
    val speed = liveProgress?.speedBytesPerSec ?: entity.speedBytesPerSec
    val eta = liveProgress?.remainingSeconds ?: entity.remainingSeconds
    val percent = liveProgress?.progressPercentage ?: if (totalBytes > 0) ((downloadedBytes * 100) / totalBytes).toInt() else 0
    val animatedProgress by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        label = "progress"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("download_item_${entity.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = ElegantDarkSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, ElegantDarkBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            // Schedule / Wi-Fi Active Badge (Compact)
            val isScheduled = entity.scheduledTime != null && entity.scheduledTime > System.currentTimeMillis()
            val isWifiWaiting = entity.resumeOnWifi

            if (isScheduled || isWifiWaiting) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElegantDeepPlum.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                                isScheduled && isWifiWaiting -> {
                                    val timeStr = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(entity.scheduledTime!!))
                                    "Scheduled for $timeStr • Auto-resumes on Wi-Fi"
                                }
                                isScheduled -> {
                                    val timeStr = java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(entity.scheduledTime!!))
                                    "Scheduled to resume at $timeStr"
                                }
                                else -> "Waiting for Wi-Fi connection to auto-resume"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = ElegantLavender,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Top section: Thumbnail + Details (Compact & Aligned)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail Box
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElegantDarkBg)
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(10.dp)),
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
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Details Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = ElegantTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entity.quality} • ${entity.format.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextSecondary,
                            fontSize = 10.sp
                        )

                        Text(
                            text = when {
                                liveProgress?.isMuxing == true -> "Merging..."
                                status == DownloadStatus.COMPLETED -> "100%"
                                status == DownloadStatus.PAUSED -> "$percent% (Paused)"
                                status == DownloadStatus.FAILED -> "Failed"
                                status == DownloadStatus.PENDING -> "Waiting"
                                else -> "$percent%"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = when {
                                liveProgress?.isMuxing == true -> ElegantLavender
                                status == DownloadStatus.COMPLETED -> ElegantSuccess
                                status == DownloadStatus.FAILED -> ElegantError
                                status == DownloadStatus.PAUSED -> ElegantTextSecondary
                                else -> ElegantLavender
                            }
                        )
                    }
                }
            }

            // Custom Clean Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ElegantDarkBg)
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(5.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                when (status) {
                                    DownloadStatus.FAILED -> ElegantError
                                    DownloadStatus.PAUSED -> ElegantTextMuted
                                    DownloadStatus.COMPLETED -> ElegantSuccess
                                    else -> ElegantLavender
                                }
                            )
                    )
                }

                // Progress Info Row (Clean horizontal alignment)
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
                        fontSize = 10.sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (status == DownloadStatus.DOWNLOADING && speed > 0 && liveProgress?.isMuxing != true) {
                            Text(
                                text = FileUtils.formatSpeed(speed),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp
                                ),
                                color = ElegantTextSecondary
                            )
                        }

                        if (status == DownloadStatus.DOWNLOADING && eta > 0) {
                            Text(
                                text = "~ ${FileUtils.formatEta(eta)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = ElegantLavender,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Control Buttons (Compact & Organized)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (status) {
                    DownloadStatus.DOWNLOADING -> {
                        Button(
                            onClick = { onPause(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = ElegantDeepPlum
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .testTag("pause_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pause", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            color = ElegantDarkBorder,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier.size(32.dp).testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantError,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.PAUSED, DownloadStatus.PENDING -> {
                        Button(
                            onClick = { onResume(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantLavender,
                                contentColor = ElegantDeepPlum
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .testTag("resume_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Resume",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Resume", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        if (onSchedule != null) {
                            Surface(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                color = if (entity.scheduledTime != null || entity.resumeOnWifi) ElegantDeepPlum else ElegantDarkBorder,
                                shape = RoundedCornerShape(10.dp),
                                border = if (entity.scheduledTime != null || entity.resumeOnWifi) BorderStroke(1.dp, ElegantLavender) else null
                            ) {
                                IconButton(
                                    onClick = { onSchedule(entity) },
                                    modifier = Modifier.size(32.dp).testTag("schedule_button_${entity.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = "Schedule",
                                        tint = ElegantLavender,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            color = ElegantDarkBorder,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier.size(32.dp).testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantError,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.FAILED -> {
                        Button(
                            onClick = { onRetry(entity.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElegantError,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .testTag("retry_button_${entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Retry",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            color = ElegantDarkBorder,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            IconButton(
                                onClick = { onCancel(entity.id) },
                                modifier = Modifier.size(32.dp).testTag("cancel_button_${entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = ElegantTextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    DownloadStatus.COMPLETED -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp),
                            color = ElegantSuccess.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ElegantSuccess.copy(alpha = 0.4f))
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
                                    fontSize = 11.sp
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
