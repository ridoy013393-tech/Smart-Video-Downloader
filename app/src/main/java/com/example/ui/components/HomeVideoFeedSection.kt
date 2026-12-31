package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.FeedCategory
import com.example.data.remote.FeedVideoItem
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.isAppDarkTheme
import kotlin.math.abs

@Composable
fun FeedCategoryChipsRow(
    selectedCategory: FeedCategory,
    customQuery: String?,
    onSelectCategory: (FeedCategory) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(FeedCategory.entries, key = { it.name }) { category ->
            val isSelected = customQuery.isNullOrBlank() && selectedCategory == category
            val bg by animateColorAsState(
                targetValue = if (isSelected) ElegantTextPrimary else ElegantDarkSurface,
                label = "chip_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) ElegantDarkBg else ElegantTextPrimary,
                label = "chip_fg"
            )

            Surface(
                onClick = { onSelectCategory(category) },
                shape = RoundedCornerShape(8.dp),
                color = bg,
                border = if (isSelected || isDark) null else BorderStroke(0.5.dp, ElegantDarkBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .testTag("feed_chip_${category.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (category == FeedCategory.SHORT_CLIPS) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFFF3B30),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        item(key = "chip_refresh") {
            Surface(
                onClick = onRefresh,
                shape = RoundedCornerShape(8.dp),
                color = ElegantDarkSurface,
                border = if (isDark) null else BorderStroke(0.5.dp, ElegantDarkBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .testTag("feed_refresh_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh videos",
                        tint = ElegantTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FeedVideoCard(
    item: FeedVideoItem,
    onPlay: (FeedVideoItem) -> Unit,
    onDownload: (FeedVideoItem) -> Unit,
    onShare: (FeedVideoItem) -> Unit = {},
    onCopyLink: (FeedVideoItem) -> Unit = {},
    onOpenInBrowser: (FeedVideoItem) -> Unit = {},
    backgroundColor: Color = ElegantDarkBg,
    primaryTextColor: Color = ElegantTextPrimary,
    secondaryTextColor: Color = ElegantTextSecondary,
    dividerColor: Color = ElegantDarkBorder.copy(alpha = 0.35f),
    modifier: Modifier = Modifier
) {
    val avatarColor = remember(item.author) { getAvatarColor(item.author) }
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable { onPlay(item) }
            .testTag("feed_video_card_${item.videoId}")
    ) {
        // Full-bleed edge-to-edge 16:9 YouTube thumbnail stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ElegantDarkCard),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle bottom gradient scrim for duration legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f))
                        )
                    )
            )

            // Subtle frosted play indicator
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White.copy(alpha = 0.96f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Crisp YouTube duration pill (LIVE red or dark translucent timestamp)
            if (item.durationText.isNotBlank()) {
                val isLive = item.durationText.equals("LIVE", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (isLive) Color(0xFFFF0000) else Color.Black.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = item.durationText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Authentic YouTube metadata row below thumbnail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Circular channel monogram avatar
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.author.trim().take(1).uppercase().ifBlank { "Y" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = primaryTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                val metaLine = remember(item.author, item.viewCountText, item.publishedText) {
                    buildList {
                        if (item.author.isNotBlank()) add(item.author)
                        if (item.viewCountText.isNotBlank()) {
                            val v = item.viewCountText.trim()
                            add(if (v.contains("view", ignoreCase = true)) v else "$v views")
                        }
                        if (item.publishedText.isNotBlank()) add(item.publishedText)
                    }.joinToString("  •  ")
                }

                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = secondaryTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact likes / comments strip only when present
                if (item.likeCountText.isNotBlank() || item.commentCountText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (item.likeCountText.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ThumbUp,
                                    contentDescription = null,
                                    tint = ElegantTextSecondary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = item.likeCountText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = ElegantTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        if (item.commentCountText.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Comment,
                                    contentDescription = null,
                                    tint = ElegantTextSecondary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = item.commentCountText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = ElegantTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Minimal 1-tap Download icon button (YouTube-clean spacing)
            IconButton(
                onClick = { onDownload(item) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("feed_download_btn_${item.videoId}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Download ${item.title}",
                    tint = ElegantLavender,
                    modifier = Modifier.size(21.dp)
                )
            }

            // Classic YouTube 3-dot More menu
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("feed_more_btn_${item.videoId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options",
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = ElegantDarkSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("ডাউনলোড করুন", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                tint = ElegantLavender
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDownload(item)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("শেয়ার করুন", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                tint = AccentCyan
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onShare(item)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("লিংক কপি করুন", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = ElegantTextSecondary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onCopyLink(item)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("ব্রাউজারে খুলুন", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.OpenInBrowser,
                                contentDescription = null,
                                tint = ElegantTextSecondary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenInBrowser(item)
                        }
                    )
                }
            }
        }

        // Subtle hairline divider between feed videos for clean airy scrolling
        HorizontalDivider(
            color = dividerColor,
            thickness = 1.dp
        )
    }
}

@Composable
fun FeedLoadingSkeletonCard(modifier: Modifier = Modifier) {
    val baseColor = ElegantDarkBorder.copy(alpha = if (isAppDarkTheme) 0.32f else 0.48f)
    val highlightColor = ElegantDarkSurface.copy(alpha = if (isAppDarkTheme) 0.92f else 0.95f)
    val transition = rememberInfiniteTransition(label = "feed_shimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -300f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "feed_shimmer_x"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(shimmerX, 0f),
        end = Offset(shimmerX + 420f, 180f)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ElegantDarkBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(shimmerBrush)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(shimmerBrush)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmerBrush)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmerBrush)
                )
            }
        }
        HorizontalDivider(
            color = ElegantDarkBorder.copy(alpha = 0.3f),
            thickness = 1.dp
        )
    }
}

@Composable
fun FeedErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElegantDarkSurface,
        border = BorderStroke(1.dp, ElegantDarkBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = null,
                tint = ElegantError,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ElegantTextPrimary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentCyan,
                    contentColor = ElegantDarkBg
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("feed_retry_button")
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
}

private val AVATAR_COLORS = listOf(
    Color(0xFFEF4444),
    Color(0xFF3B82F6),
    Color(0xFF10B981),
    Color(0xFF8B5CF6),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF06B6D4)
)

private fun getAvatarColor(name: String): Color {
    val idx = abs(name.hashCode()) % AVATAR_COLORS.size
    return AVATAR_COLORS[idx]
}
