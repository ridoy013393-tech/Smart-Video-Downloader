package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.CommentsUiState
import com.example.data.remote.VideoComment
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantLavender
import kotlin.math.abs

internal val YtStageBg = Color(0xFF07090F)
internal val YtCardBg = Color(0xFF131722)
internal val YtElevatedBg = Color(0xFF1B2130)
internal val YtTextPrimary = Color(0xFFF4F6FA)
internal val YtTextSecondary = Color(0xFF9EA7BD)
internal val YtBorder = Color(0xFF262C3F)

@Composable
internal fun YouTubePlayerDetailsCard(
    title: String,
    author: String,
    viewCountText: String,
    likeCountText: String,
    commentCountText: String,
    publishedText: String,
    description: String,
    isAudioOnly: Boolean,
    qualityLabel: String,
    onToggleAudioMode: () -> Unit,
    onOpenQualityPicker: () -> Unit,
    onOpenComments: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    var expandDescription by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = YtCardBg,
        border = BorderStroke(1.dp, YtBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Video title + expand toggle if description exists
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = description.isNotBlank()) { expandDescription = !expandDescription },
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { "YouTube Video" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp
                        ),
                        color = YtTextPrimary,
                        maxLines = if (expandDescription) 6 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (author.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = author,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = AccentCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (description.isNotBlank()) {
                    Icon(
                        imageVector = if (expandDescription) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expandDescription) "Hide description" else "Show description",
                        tint = YtTextSecondary,
                        modifier = Modifier
                            .padding(start = 6.dp, top = 2.dp)
                            .size(22.dp)
                    )
                }
            }

            // Stats Row: Views • Likes • Comments • Published
            val hasAnyStat = viewCountText.isNotBlank() || likeCountText.isNotBlank() ||
                commentCountText.isNotBlank() || publishedText.isNotBlank()
            if (hasAnyStat) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewCountText.isNotBlank()) {
                        StatBadgePill(
                            icon = Icons.Filled.Visibility,
                            text = viewCountText,
                            tint = AccentCyan
                        )
                    }
                    if (likeCountText.isNotBlank()) {
                        StatBadgePill(
                            icon = Icons.Filled.ThumbUp,
                            text = likeCountText,
                            tint = Color(0xFF4ADE80)
                        )
                    }
                    if (commentCountText.isNotBlank()) {
                        StatBadgePill(
                            icon = Icons.AutoMirrored.Filled.Comment,
                            text = commentCountText,
                            tint = ElegantLavender,
                            onClick = onOpenComments
                        )
                    }
                    if (publishedText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = YtElevatedBg,
                            border = BorderStroke(1.dp, YtBorder)
                        ) {
                            Text(
                                text = publishedText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = YtTextSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Quick Action Chips in clean YouTube style: Share -> Comments -> Download -> Audio -> Quality -> Browser
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerActionChip(
                    icon = Icons.Filled.Share,
                    label = "Share",
                    highlighted = false,
                    highlightColor = AccentCyan,
                    tag = "yt_player_share_btn",
                    onClick = onShare
                )
                PlayerActionChip(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    label = if (commentCountText.isNotBlank()) "Comments ($commentCountText)" else "Comments",
                    highlighted = false,
                    highlightColor = ElegantLavender,
                    tag = "yt_player_comments_btn",
                    onClick = onOpenComments
                )
                PlayerActionChip(
                    icon = Icons.Filled.Download,
                    label = "Download",
                    highlighted = true,
                    highlightColor = ElegantLavender,
                    tag = "yt_player_save_chip_btn",
                    onClick = onDownload
                )
                PlayerActionChip(
                    icon = if (isAudioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                    label = if (isAudioOnly) "Video" else "Audio",
                    highlighted = isAudioOnly,
                    highlightColor = Color(0xFF22C55E),
                    tag = "yt_player_audio_mode_btn",
                    onClick = onToggleAudioMode
                )
                PlayerActionChip(
                    icon = Icons.Filled.HighQuality,
                    label = qualityLabel,
                    highlighted = qualityLabel != "Auto",
                    highlightColor = AccentCyan,
                    tag = "yt_player_quality_btn",
                    onClick = onOpenQualityPicker
                )
                PlayerActionChip(
                    icon = Icons.Filled.OpenInBrowser,
                    label = "Browser",
                    highlighted = false,
                    highlightColor = YtTextSecondary,
                    tag = "yt_player_open_browser_chip",
                    onClick = onOpenInBrowser
                )
            }

            // Expandable video description
            AnimatedVisibility(
                visible = expandDescription && description.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = YtStageBg,
                    border = BorderStroke(1.dp, YtBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = YtTextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun YouTubeCommentsPreviewCard(
    commentCountText: String,
    commentsState: CommentsUiState,
    onOpenComments: () -> Unit
) {
    Surface(
        onClick = onOpenComments,
        shape = RoundedCornerShape(18.dp),
        color = YtCardBg,
        border = BorderStroke(1.dp, YtBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("yt_player_comments_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Comment,
                        contentDescription = null,
                        tint = ElegantLavender,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Comments",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = YtTextPrimary
                    )
                    if (commentCountText.isNotBlank()) {
                        Text(
                            text = commentCountText,
                            style = MaterialTheme.typography.labelMedium,
                            color = YtTextSecondary
                        )
                    }
                }
                Text(
                    text = "সব দেখুন",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AccentCyan
                )
            }

            when (commentsState) {
                is CommentsUiState.Success -> {
                    val top = commentsState.comments.firstOrNull()
                    if (top != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CommentAvatar(name = top.author, avatarUrl = top.authorAvatarUrl, sizeDp = 28)
                            Text(
                                text = top.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = YtTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = "এখনও কোনো কমেন্ট নেই।",
                            style = MaterialTheme.typography.bodySmall,
                            color = YtTextSecondary
                        )
                    }
                }
                is CommentsUiState.Loading -> {
                    Text(
                        text = "কমেন্ট লোড হচ্ছে...",
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary
                    )
                }
                is CommentsUiState.Error -> {
                    Text(
                        text = commentsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CommentsUiState.Idle -> {
                    Text(
                        text = "ট্যাপ করে দর্শকদের কমেন্ট পড়ুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
internal fun YouTubeCommentsOverlayPanel(
    commentCountText: String,
    commentsState: CommentsUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = YtCardBg,
        border = BorderStroke(1.dp, YtBorder),
        modifier = modifier
            .fillMaxSize()
            .testTag("yt_comments_sheet")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (commentCountText.isNotBlank()) "Comments ($commentCountText)" else "Comments",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = YtTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("yt_comments_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close comments",
                        tint = YtTextPrimary
                    )
                }
            }
            HorizontalDivider(color = YtBorder)

            when (commentsState) {
                is CommentsUiState.Loading, CommentsUiState.Idle -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = AccentCyan, strokeWidth = 3.dp)
                            Text("কমেন্ট লোড হচ্ছে...", color = YtTextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is CommentsUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = commentsState.message,
                                color = YtTextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = onRetry) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = AccentCyan)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("আবার চেষ্টা করুন", color = AccentCyan, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                is CommentsUiState.Success -> {
                    if (commentsState.comments.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "কোনো কমেন্ট পাওয়া যায়নি।",
                                color = YtTextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(commentsState.comments, key = { it.id }) { comment ->
                                CommentItemRow(comment = comment)
                                HorizontalDivider(
                                    color = YtBorder.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(start = 60.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentItemRow(comment: VideoComment) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        CommentAvatar(name = comment.author, avatarUrl = comment.authorAvatarUrl, sizeDp = 34)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = comment.author,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = YtTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (comment.publishedText.isNotBlank()) {
                    Text(
                        text = "• ${comment.publishedText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = YtTextSecondary,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp, fontSize = 13.sp),
                color = YtTextPrimary.copy(alpha = 0.92f)
            )
            if (comment.likeCountText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ThumbUp,
                        contentDescription = null,
                        tint = YtTextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = comment.likeCountText,
                        style = MaterialTheme.typography.labelSmall,
                        color = YtTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentAvatar(name: String, avatarUrl: String, sizeDp: Int) {
    val bgColor = remember(name) {
        val palette = listOf(
            Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF10B981),
            Color(0xFF8B5CF6), Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF06B6D4)
        )
        palette[abs(name.hashCode()) % palette.size]
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().removePrefix("@").take(1).uppercase().ifBlank { "U" },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        if (avatarUrl.startsWith("http")) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun StatBadgePill(
    icon: ImageVector,
    text: String,
    tint: Color,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = YtTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    highlightColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) highlightColor.copy(alpha = 0.22f) else YtElevatedBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) highlightColor.copy(alpha = 0.7f) else YtBorder
        ),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) highlightColor else YtTextPrimary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) highlightColor else YtTextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
