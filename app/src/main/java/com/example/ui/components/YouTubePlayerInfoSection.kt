package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.CommentsUiState
import com.example.data.remote.VideoComment
import com.example.ui.theme.AccentCyan
import kotlinx.coroutines.delay
import kotlin.math.abs

internal val YtStageBg = Color(0xFF0F0F0F)
internal val YtCardBg = Color(0xFF1F1F1F)
internal val YtElevatedBg = Color(0xFF212121)
internal val YtTextPrimary = Color(0xFFF1F1F1)
internal val YtTextSecondary = Color(0xFFAAAAAA)
internal val YtBorder = Color(0xFF333333)
internal val YtRed = Color(0xFFFF0000)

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
    isPlaying: Boolean,
    isMuted: Boolean,
    playbackRate: Float,
    qualityLabel: String,
    isFavorite: Boolean = false,
    autoPlayNext: Boolean = true,
    sleepTimerLabel: String? = null,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onToggleAutoPlayNext: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onChangePlaybackRate: (Float) -> Unit,
    onToggleAudioMode: () -> Unit,
    onOpenQualityPicker: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenComments: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    var expandDescription by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var speedSubmenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Bold Video Title + Single-Line Handle/Views/Likes/Date/more Strip (matches screenshot exactly)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = description.isNotBlank() || author.isNotBlank()) {
                    expandDescription = !expandDescription
                },
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title.ifBlank { "YouTube Video" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    lineHeight = 25.sp
                ),
                color = YtTextPrimary,
                maxLines = if (expandDescription) 8 else 2,
                overflow = TextOverflow.Ellipsis
            )

            val handleText = remember(author) {
                val clean = author.trim()
                when {
                    clean.isBlank() -> ""
                    clean.startsWith("@") -> clean
                    else -> "@${clean.replace(" ", "")}"
                }
            }

            val metaAnnotated = remember(handleText, viewCountText, likeCountText, publishedText, description, expandDescription) {
                buildAnnotatedString {
                    if (handleText.isNotBlank()) {
                        withStyle(SpanStyle(color = YtTextPrimary, fontWeight = FontWeight.Medium)) {
                            append(handleText)
                        }
                    }
                    val parts = buildList {
                        if (viewCountText.isNotBlank()) {
                            val v = viewCountText.trim()
                            add(if (v.contains("view", ignoreCase = true)) v else "$v views")
                        }
                        if (likeCountText.isNotBlank()) {
                            val l = likeCountText.trim()
                            add(if (l.contains("like", ignoreCase = true)) l else "$l likes")
                        }
                        if (publishedText.isNotBlank()) {
                            add(publishedText.trim())
                        }
                    }
                    if (parts.isNotEmpty()) {
                        if (handleText.isNotBlank()) append("  ")
                        withStyle(SpanStyle(color = YtTextSecondary)) {
                            append(parts.joinToString("  "))
                        }
                    }
                    if (description.isNotBlank()) {
                        append("  ")
                        withStyle(SpanStyle(color = YtTextPrimary, fontWeight = FontWeight.SemiBold)) {
                            append(if (expandDescription) "less" else "more")
                        }
                    }
                }
            }

            if (metaAnnotated.isNotEmpty()) {
                Text(
                    text = metaAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    ),
                    maxLines = if (expandDescription) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Clean Channel Avatar + White Action Pill + Minimal White Icon Row (exact screenshot geometry)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Channel avatar + crisp white Download pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CommentAvatar(
                    name = author.ifBlank { "YouTube" },
                    avatarUrl = "",
                    sizeDp = 36
                )

                Surface(
                    onClick = onDownload,
                    shape = CircleShape,
                    color = Color(0xFFF1F1F1),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("yt_player_save_chip_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download",
                            tint = Color(0xFF0F0F0F),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Download",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = Color(0xFF0F0F0F),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Right: Sleek minimalist white icon controls (Favorite, Audio, Share, More)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("yt_player_favorite_btn")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Save to favorites",
                        tint = if (isFavorite) Color(0xFFFF4D6D) else YtTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onToggleAudioMode,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("yt_player_audio_mode_btn")
                ) {
                    Icon(
                        imageVector = if (isAudioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                        contentDescription = if (isAudioOnly) "Switch to video" else "Audio mode (screen off)",
                        tint = if (isAudioOnly) Color(0xFF4ADE80) else YtTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("yt_player_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share video",
                        tint = YtTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = {
                            speedSubmenuExpanded = false
                            moreMenuExpanded = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("yt_player_more_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "More player options",
                            tint = YtTextPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false },
                        containerColor = YtCardBg
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isPlaying) "পজ করুন" else "চালু করুন", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = YtTextPrimary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onTogglePlayPause()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isMuted) "আনমিউট করুন" else "মিউট করুন", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = null,
                                    tint = YtTextPrimary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onToggleMute()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("স্পিড (${formatPlaybackSpeed(playbackRate)})", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = null,
                                    tint = AccentCyan
                                )
                            },
                            onClick = {
                                speedSubmenuExpanded = !speedSubmenuExpanded
                            }
                        )
                        if (speedSubmenuExpanded) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                                val selected = kotlin.math.abs(playbackRate - rate) < 0.05f
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "    ${formatPlaybackSpeed(rate)}",
                                            color = if (selected) AccentCyan else YtTextSecondary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                                    onClick = {
                                        moreMenuExpanded = false
                                        speedSubmenuExpanded = false
                                        onChangePlaybackRate(rate)
                                    }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("কোয়ালিটি ($qualityLabel)", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.HighQuality,
                                    contentDescription = null,
                                    tint = YtTextPrimary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onOpenQualityPicker()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (sleepTimerLabel != null) "স্লিপ টাইমার ($sleepTimerLabel)" else "স্লিপ টাইমার",
                                    color = if (sleepTimerLabel != null) Color(0xFF4ADE80) else YtTextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = if (sleepTimerLabel != null) Color(0xFF4ADE80) else YtTextPrimary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onOpenSleepTimer()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (autoPlayNext) "অটো-প্লে পরের ভিডিও: চালু" else "অটো-প্লে পরের ভিডিও: বন্ধ",
                                    color = if (autoPlayNext) AccentCyan else YtTextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = null,
                                    tint = if (autoPlayNext) AccentCyan else YtTextSecondary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onToggleAutoPlayNext()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("ফুলস্ক্রিন", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = null,
                                    tint = YtTextPrimary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onEnterFullscreen()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("লিংক কপি করুন", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    tint = YtTextSecondary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onCopyLink()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("ব্রাউজারে খুলুন", color = YtTextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.OpenInBrowser,
                                    contentDescription = null,
                                    tint = YtTextSecondary
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onOpenInBrowser()
                            }
                        )
                    }
                }
            }
        }

        // Expandable Description Panel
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
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (commentCountText.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Comments: $commentCountText",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = YtTextPrimary,
                                modifier = Modifier.clickable(onClick = onOpenComments)
                            )
                        }
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 19.sp,
                            fontSize = 13.sp
                        ),
                        color = YtTextPrimary.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

private fun formatPlaybackSpeed(rate: Float): String {
    return if (rate == 1.0f) "Normal" else "${rate}x"
}

@Composable
internal fun YouTubeCommentsPreviewCard(
    commentCountText: String,
    commentsState: CommentsUiState,
    onOpenComments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewComments = remember(commentsState) {
        (commentsState as? CommentsUiState.Success)?.comments?.take(3).orEmpty()
    }
    var activeDot by remember(previewComments) { mutableIntStateOf(0) }

    // Gently cycle through top 3 preview comments like native YouTube carousel
    LaunchedEffect(previewComments.size) {
        if (previewComments.size > 1) {
            while (true) {
                delay(5500L)
                activeDot = (activeDot + 1) % previewComments.size
            }
        }
    }

    Surface(
        onClick = onOpenComments,
        shape = RoundedCornerShape(14.dp),
        color = YtElevatedBg,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("yt_player_comments_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Comments",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        ),
                        color = YtTextPrimary
                    )
                    if (commentCountText.isNotBlank()) {
                        Text(
                            text = commentCountText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = YtTextSecondary
                        )
                    }
                }

                // Exact YouTube screenshot 3-dot pill indicator (elongated white pill + muted dots)
                val dotCount = if (previewComments.size > 1) previewComments.size else 3
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(dotCount) { idx ->
                        val isActive = idx == (activeDot % dotCount)
                        Box(
                            modifier = Modifier
                                .width(if (isActive) 14.dp else 5.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isActive) YtTextPrimary else YtTextSecondary.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
            }

            when (commentsState) {
                is CommentsUiState.Success -> {
                    val active = previewComments.getOrNull(activeDot % previewComments.size.coerceAtLeast(1))
                    if (active != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CommentAvatar(name = active.author, avatarUrl = active.authorAvatarUrl, sizeDp = 26)
                            Text(
                                text = active.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                ),
                                color = YtTextPrimary.copy(alpha = 0.92f),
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
                        text = "ট্যাপ করে দর্শকদের কমেন্ট পড়ুন।",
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
            // Drag handle pill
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
internal fun CommentAvatar(name: String, avatarUrl: String, sizeDp: Int) {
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
