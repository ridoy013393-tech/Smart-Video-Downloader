package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.model.MediaType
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
import com.example.ui.theme.WarningAmber
import com.example.util.FileUtils

@Composable
fun HistoryItemCard(
    entity: DownloadEntity,
    onPlay: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onRename: (DownloadEntity) -> Unit,
    onDelete: (DownloadEntity) -> Unit,
    onRedownload: (DownloadEntity) -> Unit,
    onInfo: (DownloadEntity) -> Unit,
    onToggleFavorite: ((DownloadEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onPlay(entity) }
            .testTag("history_item_${entity.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = ElegantDarkSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, if (entity.isFavorite) WarningAmber.copy(alpha = 0.4f) else ElegantDarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail with Play overlay (compact & neat)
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
                    // Play icon overlay
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (entity.mediaType == MediaType.AUDIO) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = if (entity.mediaType == MediaType.AUDIO) ElegantSuccess else ElegantLavender,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Favorite badge over thumbnail
                if (entity.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorite",
                            tint = WarningAmber,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Details Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    color = ElegantTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = ElegantDeepPlum,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = entity.format.uppercase(),
                            color = ElegantLavender,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }

                    Text(
                        text = "•",
                        color = ElegantTextSecondary,
                        fontSize = 9.sp
                    )

                    Text(
                        text = FileUtils.formatFileSize(entity.downloadedBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = ElegantTextSecondary,
                        fontSize = 10.sp
                    )

                    if (!entity.quality.isNullOrBlank()) {
                        Text(
                            text = "•",
                            color = ElegantTextSecondary,
                            fontSize = 9.sp
                        )
                        Text(
                            text = entity.quality,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextSecondary,
                            fontSize = 10.sp
                        )
                    }

                    Text(
                        text = "•",
                        color = ElegantTextMuted,
                        fontSize = 9.sp
                    )

                    Text(
                        text = FileUtils.formatDateTime(entity.completedAt ?: entity.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = ElegantTextMuted,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Action Buttons: Compact Play + Favorite + Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = { onToggleFavorite(entity) },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("favorite_button_${entity.id}")
                    ) {
                        Icon(
                            imageVector = if (entity.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (entity.isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (entity.isFavorite) WarningAmber else ElegantTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Quick Play Button - Clean and proportionate
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ElegantLavender),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = { onPlay(entity) },
                        modifier = Modifier.size(32.dp).testTag("play_button_${entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = ElegantDeepPlum,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // More Options Menu
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(32.dp).testTag("more_menu_${entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More Options",
                            tint = ElegantTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(ElegantDarkSurface)
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Video / Audio", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ElegantLavender)
                        },
                        onClick = {
                            showMenu = false
                            onPlay(entity)
                        }
                    )

                    if (onToggleFavorite != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (entity.isFavorite) "Remove from Favorites" else "Add to Favorites",
                                    color = if (entity.isFavorite) WarningAmber else ElegantTextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (entity.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (entity.isFavorite) WarningAmber else ElegantLavender
                                )
                            },
                            onClick = {
                                showMenu = false
                                onToggleFavorite(entity)
                            }
                        )
                    }

                    DropdownMenuItem(
                        text = { Text("Share File", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = ElegantLavender)
                        },
                        onClick = {
                            showMenu = false
                            onShare(entity)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Rename File", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null, tint = ElegantLavender)
                        },
                        onClick = {
                            showMenu = false
                            onRename(entity)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("File Info", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = ElegantLavender)
                        },
                        onClick = {
                            showMenu = false
                            onInfo(entity)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Redownload", color = ElegantTextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = ElegantLavender)
                        },
                        onClick = {
                            showMenu = false
                            onRedownload(entity)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Delete", color = ElegantError) },
                        leadingIcon = {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = ElegantError)
                        },
                        onClick = {
                            showMenu = false
                            onDelete(entity)
                        }
                    )
                }
            }
        }
    }
}
}
