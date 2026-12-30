package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppUpdateInfo
import com.example.data.model.UpdateDownloadState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.AppConfig

/**
 * Sleek floating top-of-screen banner that slides down automatically whenever
 * a newer release is available on GitHub Releases or the update server.
 */
@Composable
fun FloatingUpdateBanner(
    visible: Boolean,
    updateInfo: AppUpdateInfo?,
    onOpenDetails: () -> Unit,
    onOpenDownloadPage: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && updateInfo != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f)
        ) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val info = updateInfo ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ElegantDarkSurface,
            border = BorderStroke(
                1.2.dp,
                Brush.horizontalGradient(
                    colors = listOf(ElegantLavender, Color(0xFF9C72CF), ElegantLavender)
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenDetails)
                .testTag("floating_update_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ElegantDeepPlum.copy(alpha = 0.92f),
                                ElegantDarkSurface
                            )
                        )
                    )
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = ElegantLavender.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.7f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "New update available",
                            tint = ElegantLavender,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "আপডেট চলে আসছে • v${info.latestVersionName}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = ElegantTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ক্লিক করে GitHub থেকে ডাউনলোড করুন",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = ElegantLavenderLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Button(
                    onClick = onOpenDownloadPage,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("floating_update_banner_button")
                ) {
                    Text(
                        text = "আপডেট",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("floating_update_banner_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss update banner",
                        tint = ElegantTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    downloadState: UpdateDownloadState,
    onStartDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenUrl: ((String) -> Unit)? = null,
    onOpenReleasePage: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentVersion = AppConfig.getDisplayVersion(context)
    val currentBuild = AppConfig.getDisplayBuildNumber(context)

    fun openSafeBrowserLink(rawUrl: String) {
        val trimmed = rawUrl.trim()
        val url = if (trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            AppConfig.GITHUB_RELEASES_PAGE_URL
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open link: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val hasDistinctReleasePage = updateInfo.releasePageUrl.isNotBlank() &&
        updateInfo.releasePageUrl.trim() != updateInfo.apkDownloadUrl.trim()

    AlertDialog(
        onDismissRequest = {
            if (!updateInfo.isForceUpdate && downloadState !is UpdateDownloadState.Downloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateInfo.isForceUpdate,
            dismissOnClickOutside = !updateInfo.isForceUpdate
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = ElegantDeepPlum,
                    border = BorderStroke(1.5.dp, ElegantLavender),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "App Update",
                            tint = ElegantLavender,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            updateInfo.updateTitle.isNotBlank() -> updateInfo.updateTitle
                            updateInfo.isForceUpdate -> "Update Required!"
                            else -> "নতুন আপডেট চলে আসছে!"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = ElegantTextPrimary
                    )
                    Text(
                        text = buildString {
                            append("Version ${updateInfo.latestVersionName}")
                            if (updateInfo.sourceLabel.isNotBlank()) {
                                append(" • ${updateInfo.sourceLabel}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ElegantLavenderLight,
                        fontSize = 12.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (updateInfo.updateMessage.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElegantLavender.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = updateInfo.updateMessage,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = ElegantTextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Version comparison badge row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElegantDarkCard)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CURRENT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = ElegantTextMuted
                        )
                        Text(
                            text = "v$currentVersion ($currentBuild)",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = ElegantTextSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        tint = ElegantLavender,
                        modifier = Modifier.size(20.dp)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "LATEST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = ElegantLavender
                        )
                        Text(
                            text = buildString {
                                append("v${updateInfo.latestVersionName}")
                                if (updateInfo.latestVersionCode > 0) {
                                    append(" (${updateInfo.latestVersionCode})")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = ElegantLavender
                        )
                    }
                }

                // Reassurance badge for in-place update
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElegantSuccess.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ElegantSuccess.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = ElegantSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "আগের অ্যাপ আনইনস্টল করতে হবে না — সরাসরি আপডেট হয়ে যাবে।",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 16.sp
                            ),
                            color = ElegantSuccess
                        )
                    }
                }

                // Release Notes
                if (updateInfo.releaseNotes.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "WHAT'S NEW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = ElegantLavender
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDarkCard,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = updateInfo.releaseNotes,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = ElegantTextSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Download Progress or Status State
                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ElegantDeepPlum.copy(alpha = 0.4f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading update...",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ElegantTextPrimary
                                )
                                Text(
                                    text = "${downloadState.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ElegantLavender
                                )
                            }

                            LinearProgressIndicator(
                                progress = { downloadState.progressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = ElegantLavender,
                                trackColor = ElegantDarkCard
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatBytes(downloadState.downloadedBytes) +
                                        if (downloadState.totalBytes > 0) " / ${formatBytes(downloadState.totalBytes)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextMuted
                                )
                                Text(
                                    text = downloadState.speedFormatted,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ElegantLavenderLight
                                )
                            }
                        }
                    }

                    is UpdateDownloadState.Completed -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantSuccess.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, ElegantSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.InstallMobile,
                                    contentDescription = null,
                                    tint = ElegantSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Update downloaded! Ready to install.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ElegantSuccess
                                )
                            }
                        }
                    }

                    is UpdateDownloadState.Failed -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantError.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, ElegantError.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = ElegantError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Download error: ${downloadState.error}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantError
                                )
                            }
                        }
                    }

                    else -> {}
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Primary Action Button: Open GitHub APK download file directly
                Button(
                    onClick = {
                        if (onOpenUrl != null) {
                            onOpenUrl(updateInfo.apkDownloadUrl)
                        } else {
                            openSafeBrowserLink(updateInfo.apkDownloadUrl)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_update_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (updateInfo.updateButtonText.isNotBlank()) {
                            updateInfo.updateButtonText
                        } else {
                            "GitHub থেকে ডাউনলোড করুন"
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }

                if (hasDistinctReleasePage) {
                    OutlinedButton(
                        onClick = {
                            if (onOpenReleasePage != null) {
                                onOpenReleasePage()
                            } else {
                                openSafeBrowserLink(updateInfo.releasePageUrl)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElegantLavender),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_github_release_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GitHub Release পেজ খুলুন",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!updateInfo.isForceUpdate && downloadState !is UpdateDownloadState.Downloading) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dismiss_update_dialog_button")
                ) {
                    Text(
                        text = if (updateInfo.laterButtonText.isNotBlank()) updateInfo.laterButtonText else "Later",
                        color = ElegantTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("app_update_dialog")
    )
}

private val ElegantLavenderLight = Color(0xFFD4BEE4)

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
