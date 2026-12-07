package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.data.remote.AiImageRepository
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun VideoResultCard(
    metadata: VideoMetadata,
    onDownloadOptionClick: (VideoMetadata, MediaQualityOption) -> Unit,
    modifier: Modifier = Modifier,
    initialFilter: MediaType? = null,
    onAiSummaryClick: ((String, String?, String?) -> Unit)? = null,
    onAiCleanTitle: ((String, (String) -> Unit) -> Unit)? = null,
    isCleaningTitle: Boolean = false
) {
    var selectedFilter by remember(initialFilter) { mutableStateOf<MediaType?>(initialFilter) }
    var currentTitle by remember(metadata.title) { mutableStateOf(metadata.title) }
    var currentThumbnail by remember(metadata.thumbnailUrl) { mutableStateOf(metadata.thumbnailUrl) }
    var isAiArtApplied by remember { mutableStateOf(false) }

    fun triggerDownload(option: MediaQualityOption) {
        val updated = metadata.copy(
            title = currentTitle,
            thumbnailUrl = currentThumbnail
        )
        onDownloadOptionClick(updated, option)
    }

    val hasVideoOptions = metadata.availableFormats.any { it.mediaType == MediaType.VIDEO }
    val hasAudioOptions = metadata.availableFormats.any { it.mediaType == MediaType.AUDIO }

    val filteredOptions = remember(selectedFilter, metadata.availableFormats) {
        if (selectedFilter == null) {
            metadata.availableFormats
        } else {
            metadata.availableFormats.filter { it.mediaType == selectedFilter }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_result_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, ElegantDarkBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Video Thumbnail & Overlay Badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElegantDarkBg)
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(16.dp))
            ) {
                if (!currentThumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = currentThumbnail,
                        contentDescription = "Video Thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElegantDeepPlum, ElegantDarkBg)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                startY = 140f
                            )
                        )
                )

                if (!metadata.sourcePlatform.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .padding(10.dp)
                            .align(Alignment.TopStart),
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = metadata.sourcePlatform,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                if (!metadata.duration.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .padding(10.dp)
                            .align(Alignment.BottomEnd),
                        color = Color.Black.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = metadata.duration,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Video Title
            Text(
                text = currentTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                ),
                color = ElegantTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Author / Subtitle
            val subtitleInfo = when {
                !metadata.author.isNullOrBlank() -> "By ${metadata.author}"
                !metadata.description.isNullOrBlank() -> metadata.description
                else -> "Ready to download"
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitleInfo,
                style = MaterialTheme.typography.bodySmall,
                color = ElegantTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 3-Column Symmetrical AI Tools Row (Zero overflow/wrapping)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ElegantDeepPlum.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isCleaningTitle) {
                            onAiCleanTitle?.invoke(currentTitle) { cleaned ->
                                currentTitle = cleaned
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isCleaningTitle) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = ElegantLavender,
                                strokeWidth = 1.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isCleaningTitle) "Cleaning" else "Clean Title",
                            color = ElegantLavender,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = ElegantDarkCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onAiSummaryClick?.invoke(currentTitle, metadata.author, metadata.sourcePlatform)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Summary",
                            color = AccentCyan,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = ElegantDarkCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isAiArtApplied) WarningAmber.copy(alpha = 0.5f) else ElegantDarkBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val aiArtUrl = AiImageRepository.buildCoverArtUrl(currentTitle)
                            currentThumbnail = aiArtUrl
                            isAiArtApplied = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isAiArtApplied) "Applied" else "Cover Art",
                            color = WarningAmber,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Download Type Section
            val hdOption = metadata.availableFormats.filter { it.mediaType == MediaType.VIDEO }
                .maxByOrNull { opt ->
                    when {
                        opt.quality.contains("2160") || opt.quality.contains("4K", true) -> 2160
                        opt.quality.contains("1440") || opt.quality.contains("2K", true) -> 1440
                        opt.quality.contains("1080") || opt.quality.contains("FHD", true) -> 1080
                        opt.quality.contains("720") || opt.quality.contains("HD", true) -> 720
                        opt.quality.contains("480") -> 480
                        else -> 360
                    }
                } ?: metadata.availableFormats.firstOrNull { it.mediaType == MediaType.VIDEO }

            val sdOption = metadata.availableFormats.filter { it.mediaType == MediaType.VIDEO }
                .firstOrNull { it.quality.contains("480") || it.quality.contains("360") || it.quality.contains("SD", true) }
                ?: metadata.availableFormats.filter { it.mediaType == MediaType.VIDEO }.minByOrNull { opt ->
                    when {
                        opt.quality.contains("360") -> 360
                        opt.quality.contains("480") -> 480
                        opt.quality.contains("720") -> 720
                        opt.quality.contains("1080") -> 1080
                        else -> 500
                    }
                } ?: hdOption

            val audioOption = metadata.availableFormats.firstOrNull { it.mediaType == MediaType.AUDIO }
                ?: metadata.availableFormats.firstOrNull { it.format.equals("mp3", true) || it.format.equals("m4a", true) }
                ?: metadata.availableFormats.firstOrNull()

            Text(
                text = "QUICK DOWNLOAD",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = ElegantTextSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { hdOption?.let { triggerDownload(it) } },
                    enabled = hdOption != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_dl_hd")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.HighQuality, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "HD Video",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = hdOption?.quality?.take(10) ?: "Best",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ElegantDeepPlum.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = { sdOption?.let { triggerDownload(it) } },
                    enabled = sdOption != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantDarkCard,
                        contentColor = ElegantTextPrimary
                    ),
                    border = BorderStroke(1.dp, ElegantDarkBorder),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_dl_sd")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SdStorage, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Standard",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = sdOption?.quality?.take(10) ?: "SD",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ElegantTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = { audioOption?.let { triggerDownload(it) } },
                    enabled = audioOption != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantDeepPlum,
                        contentColor = ElegantLavender
                    ),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_dl_audio")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Audio",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "MP3",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ElegantLavender.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Filter Pills
            if (hasVideoOptions && hasAudioOptions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All (${metadata.availableFormats.size})", style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElegantDeepPlum,
                            selectedLabelColor = ElegantLavender,
                            containerColor = ElegantDarkBg,
                            labelColor = ElegantTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == null,
                            borderColor = ElegantDarkBorder,
                            selectedBorderColor = ElegantLavender
                        )
                    )

                    FilterChip(
                        selected = selectedFilter == MediaType.VIDEO,
                        onClick = { selectedFilter = MediaType.VIDEO },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Video", style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElegantDeepPlum,
                            selectedLabelColor = ElegantLavender,
                            selectedLeadingIconColor = ElegantLavender,
                            containerColor = ElegantDarkBg,
                            labelColor = ElegantTextSecondary,
                            iconColor = ElegantTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == MediaType.VIDEO,
                            borderColor = ElegantDarkBorder,
                            selectedBorderColor = ElegantLavender
                        )
                    )

                    FilterChip(
                        selected = selectedFilter == MediaType.AUDIO,
                        onClick = { selectedFilter = MediaType.AUDIO },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Audio", style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElegantDeepPlum,
                            selectedLabelColor = ElegantLavender,
                            selectedLeadingIconColor = ElegantLavender,
                            containerColor = ElegantDarkBg,
                            labelColor = ElegantTextSecondary,
                            iconColor = ElegantTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == MediaType.AUDIO,
                            borderColor = ElegantDarkBorder,
                            selectedBorderColor = ElegantLavender
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Quality & Formats List
            Text(
                text = "ALL FORMATS (${filteredOptions.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = ElegantTextSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredOptions.forEach { option ->
                    QualityOptionItem(
                        option = option,
                        onClick = { triggerDownload(option) }
                    )
                }
            }
        }
    }
}

@Composable
fun QualityOptionItem(
    option: MediaQualityOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAudio = option.mediaType == MediaType.AUDIO
    val isHd = option.quality.contains("HD", ignoreCase = true) ||
        option.quality.contains("1080", ignoreCase = true) ||
        option.quality.contains("2k", ignoreCase = true) ||
        option.quality.contains("4k", ignoreCase = true)

    val subtitleParts = buildList {
        add(option.format.uppercase())
        if (!option.fileSize.isNullOrBlank()) add(option.fileSize)
        if (option.mediaType == MediaType.VIDEO) {
            add(
                when {
                    option.hasAudio && option.audioUrl != null -> "Audio Merged"
                    option.hasAudio -> "Audio Included"
                    else -> "Video Only"
                }
            )
        }
    }.joinToString(" • ")

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ElegantDarkBg,
        border = BorderStroke(
            1.dp,
            if (isHd) ElegantLavender.copy(alpha = 0.45f) else ElegantDarkBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAudio) ElegantSuccess.copy(alpha = 0.14f) else ElegantDeepPlum
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAudio) Icons.Filled.Audiotrack else Icons.Filled.HighQuality,
                        contentDescription = null,
                        tint = if (isAudio) ElegantSuccess else ElegantLavender,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = option.quality,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isHd) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = ElegantLavender,
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = "HD",
                                    color = ElegantDeepPlum,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = subtitleParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!isAudio && !option.hasAudio) ElegantError else ElegantTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElegantLavender,
                    contentColor = ElegantDeepPlum
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("download_option_${option.quality}_${option.format}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Get",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
