package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Videocam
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

internal val YtStageBg = Color(0xFF0F0F0F)
internal val YtCardBg = Color(0xFF1A1A1A)
internal val YtElevatedBg = Color(0xFF272727)
internal val YtTextPrimary = Color(0xFFF1F1F1)
internal val YtTextSecondary = Color(0xFFAAAAAA)
internal val YtBorder = Color(0xFF333333)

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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pure flat YouTube watch-page Title + compact metadata line (tap to expand description)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = description.isNotBlank()) { expandDescription = !expandDescription }
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title.ifBlank { "YouTube Video" },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp
                ),
                color = YtTextPrimary,
                maxLines = if (expandDescription) 8 else 2,
                overflow = TextOverflow.Ellipsis
            )

            val metaSummary = remember(viewCountText, publishedText, description) {
                buildList {
                    if (viewCountText.isNotBlank()) {
                        val v = viewCountText.trim()
                        add(if (v.contains("view", ignoreCase = true)) v else "$v views")
                    }
                    if (publishedText.isNotBlank()) add(publishedText)
                    if (description.isNotBlank()) {
                        add(if (expandDescription) "less" else "...more")
                    }
                }.joinToString("  •  ")
            }

            if (metaSummary.isNotBlank()) {
                Text(
                    text = metaSummary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = YtTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Channel Row (Circular monogram avatar + bold channel name + compact Audio mode pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                CommentAvatar(
                    name = author.ifBlank { "YouTube" },
                    avatarUrl = "",
                    sizeDp = 36
                )
                Text(
                    text = author.ifBlank { "YouTube Channel" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = YtTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onToggleAudioMode,
                shape = CircleShape,
                color = if (isAudioOnly) Color(0xFF22C55E).copy(alpha = 0.22f) else YtTextPrimary,
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("yt_player_audio_mode_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isAudioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                        contentDescription = if (isAudioOnly) "Switch to video" else "Audio mode",
                        tint = if (isAudioOnly) Color(0xFF4ADE80) else YtStageBg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isAudioOnly) "Video" else "Audio",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        ),
                        color = if (isAudioOnly) Color(0xFF4ADE80) else YtStageBg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Sleek YouTube-style rounded horizontal pill action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (likeCountText.isNotBlank()) {
                PlayerActionPill(
                    icon = Icons.Filled.ThumbUp,
                    label = likeCountText,
                    containerColor = YtElevatedBg,
                    contentColor = YtTextPrimary,
                    tag = "yt_player_like_pill",
                    onClick = {}
                )
            }
            PlayerActionPill(
                icon = Icons.Filled.Share,
                label = "Share",
                containerColor = YtElevatedBg,
                contentColor = YtTextPrimary,
                tag = "yt_player_share_btn",
                onClick = onShare
            )
            PlayerActionPill(
                icon = Icons.AutoMirrored.Filled.Comment,
                label = if (commentCountText.isNotBlank()) commentCountText else "Comments",
                containerColor = YtElevatedBg,
                contentColor = YtTextPrimary,
                tag = "yt_player_comments_btn",
                onClick = onOpenComments
            )
            PlayerActionPill(
                icon = Icons.Filled.Download,
                label = "Download",
                containerColor = ElegantLavender.copy(alpha = 0.2f),
                contentColor = ElegantLavender,
                tag = "yt_player_save_chip_btn",
                onClick = onDownload
            )
            PlayerActionPill(
                icon = Icons.Filled.HighQuality,
                label = qualityLabel,
                containerColor = if (qualityLabel != "Auto") AccentCyan.copy(alpha = 0.2f) else YtElevatedBg,
                contentColor = if (qualityLabel != "Auto") AccentCyan else YtTextPrimary,
                tag = "yt_player_quality_btn",
                onClick = onOpenQualityPicker
            )
            PlayerActionPill(
                icon = Icons.Filled.OpenInBrowser,
                label = "Browser",
                containerColor = YtElevatedBg,
                contentColor = YtTextPrimary,
                tag = "yt_player_open_browser_chip",
                onClick = onOpenInBrowser
            )
        }

        // Expandable clean description box
        AnimatedVisibility(
            visible = expandDescription && description.isNotBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = YtElevatedBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 19.sp,
                        fontSize = 13.sp
                    ),
                    color = YtTextPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.padding(14.dp)
                )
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
        shape = RoundedCornerShape(12.dp),
        color = YtElevatedBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("yt_player_comments_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Comments",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = YtTextPrimary
                )
                if (commentCountText.isNotBlank()) {
                    Text(
                        text = commentCountText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = YtTextSecondary
                    )
                }
            }

            when (commentsState) {
                is CommentsUiState.Success -> {
                    val top = commentsState.comments.firstOrNull()
                    if (top != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CommentAvatar(name = top.author, avatarUrl = top.authorAvatarUrl, sizeDp = 24)
                            Text(
                                text = top.text,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = YtTextPrimary.copy(alpha = 0.9f),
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
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = YtCardBg,
        modifier = modifier
            .fillMaxSize()
            .testTag("yt_comments_sheet")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle YouTube bottom-sheet drag handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(YtBorder)
                )
            }

            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (commentCountText.isNotBlank()) "Comments  $commentCountText" else "Comments",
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
            HorizontalDivider(color = YtBorder.copy(alpha = 0.7f))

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
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(commentsState.comments, key = { it.id }) { comment ->
                                CommentItemRow(comment = comment)
                                HorizontalDivider(
                                    color = YtBorder.copy(alpha = 0.4f),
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
                    color = YtTextSecondary,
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
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp, fontSize = 13.5.sp),
                color = YtTextPrimary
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
private fun PlayerActionPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
