package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary

sealed interface QuickDownloadUiState {
    data object Hidden : QuickDownloadUiState

    data class Loading(
        val url: String,
        val titleHint: String = "",
        val thumbnailHint: String = ""
    ) : QuickDownloadUiState

    data class Ready(
        val metadata: VideoMetadata
    ) : QuickDownloadUiState

    data class Error(
        val url: String,
        val titleHint: String = "",
        val thumbnailHint: String = "",
        val message: String
    ) : QuickDownloadUiState
}

/**
 * Clean, distraction-free YouTube-style resolution picker sheet.
 * Shows ONLY selectable video resolutions & audio options — zero clutter, zero analysis walls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickDownloadQualitySheet(
    state: QuickDownloadUiState,
    useDarkStyle: Boolean = true,
    onSelectQuality: (VideoMetadata, MediaQualityOption) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is QuickDownloadUiState.Hidden) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (useDarkStyle) YtCardBg else ElegantDarkSurface
    val cardBg = if (useDarkStyle) YtElevatedBg else ElegantDarkBg
    val borderColor = if (useDarkStyle) YtBorder else ElegantDarkBorder
    val primaryText = if (useDarkStyle) YtTextPrimary else ElegantTextPrimary
    val secondaryText = if (useDarkStyle) YtTextSecondary else ElegantTextSecondary

    val headerTitle = when (state) {
        is QuickDownloadUiState.Loading -> state.titleHint.ifBlank { "ডাউনলোড কোয়ালিটি" }
        is QuickDownloadUiState.Ready -> state.metadata.title.ifBlank { "ডাউনলোড কোয়ালিটি" }
        is QuickDownloadUiState.Error -> state.titleHint.ifBlank { "ডাউনলোড কোয়ালিটি" }
        QuickDownloadUiState.Hidden -> ""
    }
    val headerThumb = when (state) {
        is QuickDownloadUiState.Loading -> state.thumbnailHint
        is QuickDownloadUiState.Ready -> state.metadata.thumbnailUrl.orEmpty()
        is QuickDownloadUiState.Error -> state.thumbnailHint
        QuickDownloadUiState.Hidden -> ""
    }
    val headerSubtitle = when (state) {
        is QuickDownloadUiState.Ready -> listOfNotNull(
            state.metadata.author?.takeIf { it.isNotBlank() },
            state.metadata.duration?.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { "পছন্দের রেজোলিউশনে ট্যাপ করুন" }
        is QuickDownloadUiState.Loading -> "রেজোলিউশন লোড হচ্ছে..."
        else -> "ডাউনলোড করতে আবার চেষ্টা করুন"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = primaryText,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("quick_download_quality_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp)
        ) {
            // Compact Video Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (headerThumb.isNotBlank()) {
                        AsyncImage(
                            model = headerThumb,
                            contentDescription = headerTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 19.sp
                        ),
                        color = primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quick_download_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = secondaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = borderColor)
            Spacer(modifier = Modifier.height(14.dp))

            when (state) {
                is QuickDownloadUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = AccentCyan,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "ডাউনলোডের রেজোলিউশন খোঁজা হচ্ছে...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText
                        )
                        Text(
                            text = "ফোনের ইঞ্জিন থেকে সর্বোচ্চ 4K কোয়ালিটি চেক করা হচ্ছে",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        androidx.compose.material3.TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_download_cancel_loading_btn")
                        ) {
                            Text("বাতিল করুন", color = secondaryText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                is QuickDownloadUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = ElegantError,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentCyan,
                                contentColor = YtStageBg
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_download_retry_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("আবার চেষ্টা করুন", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is QuickDownloadUiState.Ready -> {
                    val videoFormats = remember(state.metadata.availableFormats) {
                        state.metadata.availableFormats
                            .filter { it.mediaType == MediaType.VIDEO && !it.isAudioOnly }
                            .sortedByDescending { parseResolutionNumber(it.quality) }
                    }
                    val audioFormats = remember(state.metadata.availableFormats) {
                        state.metadata.availableFormats
                            .filter { it.mediaType == MediaType.AUDIO || it.isAudioOnly }
                    }

                    if (videoFormats.isEmpty() && audioFormats.isEmpty()) {
                        Text(
                            text = "এই ভিডিওর জন্য কোনো ডাউনলোড রেজোলিউশন পাওয়া যায়নি।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (videoFormats.isNotEmpty()) {
                                SectionLabel(
                                    icon = Icons.Filled.Videocam,
                                    text = "ভিডিও (Video)",
                                    tint = AccentCyan
                                )
                                videoFormats.forEach { option ->
                                    QualityDownloadRow(
                                        option = option,
                                        isAudio = false,
                                        cardBg = cardBg,
                                        borderColor = borderColor,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        onClick = { onSelectQuality(state.metadata, option) }
                                    )
                                }
                            }

                            if (audioFormats.isNotEmpty()) {
                                if (videoFormats.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                SectionLabel(
                                    icon = Icons.Filled.AudioFile,
                                    text = "অডিও (Audio)",
                                    tint = Color(0xFF4ADE80)
                                )
                                audioFormats.forEach { option ->
                                    QualityDownloadRow(
                                        option = option,
                                        isAudio = true,
                                        cardBg = cardBg,
                                        borderColor = borderColor,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        onClick = { onSelectQuality(state.metadata, option) }
                                    )
                                }
                            }
                        }
                    }
                }

                QuickDownloadUiState.Hidden -> Unit
            }
        }
    }
}

@Composable
private fun SectionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = tint
        )
    }
}

@Composable
private fun QualityDownloadRow(
    option: MediaQualityOption,
    isAudio: Boolean,
    cardBg: Color,
    borderColor: Color,
    primaryText: Color,
    secondaryText: Color,
    onClick: () -> Unit
) {
    val resNumber = remember(option.quality) { parseResolutionNumber(option.quality) }
    val isHd = !isAudio && resNumber >= 720
    val accent = if (isAudio) Color(0xFF4ADE80) else AccentCyan

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("download_quality_option_${option.quality.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Resolution / Format Badge
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isAudio) Icons.Filled.AudioFile else Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = option.quality,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isHd) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = when {
                                    resNumber >= 4320 -> "8K"
                                    resNumber >= 2160 -> "4K"
                                    resNumber >= 1440 -> "2K"
                                    resNumber >= 1080 -> "FHD"
                                    else -> "HD"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.5.sp
                                ),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                val sub = listOfNotNull(
                    option.format.uppercase().takeIf { it.isNotBlank() },
                    option.fileSize?.takeIf { it.isNotBlank() },
                    if (!isAudio && option.isVideoOnly && option.audioUrl == null) "Video only" else null
                ).joinToString(" • ")

                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isAudio) accent.copy(alpha = 0.16f) else ElegantDeepPlum,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Download ${option.quality}",
                        tint = if (isAudio) accent else ElegantLavender,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

private fun parseResolutionNumber(label: String): Int {
    val lower = label.lowercase()
    if ("8k" in lower || "4320" in lower) return 4320
    if ("4k" in lower || "2160" in lower) return 2160
    if ("2k" in lower || "1440" in lower) return 1440
    return Regex("""(\d{3,4})\s*p""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: Regex("""(\d{3,4})""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: 0
}
