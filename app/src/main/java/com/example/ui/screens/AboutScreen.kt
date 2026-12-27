package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UpdateCheckState
import com.example.ui.MainViewModel
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantPlumLight
import com.example.ui.theme.ElegantSuccess
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.AppConfig

@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHiddenBot: () -> Unit = {},
    viewModel: MainViewModel? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appVersion = remember { AppConfig.getDisplayVersion(context) }
    val buildNumber = remember { AppConfig.getDisplayBuildNumber(context) }

    val updateState by viewModel?.updateCheckState?.collectAsState() ?: remember { mutableStateOf(UpdateCheckState.Idle) }
    val socialSection by viewModel?.socialSectionInfo?.collectAsState() ?: remember { mutableStateOf(null) }

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMs by remember { mutableLongStateOf(0L) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("about_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero App Header Card (AppHeader handles title & back navigation)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("about_app_hero_card"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = ElegantDarkSurface
            ),
            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // App Logo Icon Badge
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ElegantDeepPlum,
                    border = BorderStroke(2.dp, ElegantLavender.copy(alpha = 0.5f)),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = "App Logo",
                            tint = ElegantLavender,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = AppConfig.APP_NAME,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = ElegantTextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElegantLavender.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastVersionTapMs > 2500L) {
                                versionTapCount = 1
                            } else {
                                versionTapCount += 1
                            }
                            lastVersionTapMs = now
                            if (versionTapCount >= 5) {
                                versionTapCount = 0
                                onNavigateToHiddenBot()
                            }
                        }
                        .testTag("about_version_badge")
                ) {
                    Text(
                        text = "Version $appVersion (Build $buildNumber)",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = ElegantPlumLight
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Check for Updates action button
                if (viewModel != null) {
                    OutlinedButton(
                        onClick = {
                            if (updateState is UpdateCheckState.UpdateAvailable) {
                                viewModel.openUpdateDialog()
                            } else {
                                viewModel.checkForUpdates(silent = false)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = when (updateState) {
                                is UpdateCheckState.UpdateAvailable -> ElegantLavender.copy(alpha = 0.15f)
                                else -> Color.Transparent
                            },
                            contentColor = ElegantLavender
                        ),
                        border = BorderStroke(
                            1.dp,
                            when (updateState) {
                                is UpdateCheckState.UpdateAvailable -> ElegantLavender
                                else -> ElegantDarkBorder
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("about_check_updates_button")
                    ) {
                        when (updateState) {
                            is UpdateCheckState.Checking -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = ElegantLavender
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking for updates...", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            is UpdateCheckState.UpdateAvailable -> {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "New Update Available! (v${(updateState as UpdateCheckState.UpdateAvailable).updateInfo.latestVersionName})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ElegantLavender
                                )
                            }
                            is UpdateCheckState.LatestVersionInstalled -> {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    tint = ElegantSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "App is up to date (v$appVersion)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ElegantSuccess
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("CHECK FOR UPDATES", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = AppConfig.APP_DESCRIPTION,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 20.sp,
                        fontSize = 13.sp
                    ),
                    color = ElegantTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Developer Profile Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("developer_profile_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ElegantDeepPlum,
                        border = BorderStroke(1.5.dp, ElegantLavender),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Developer Avatar",
                                tint = ElegantLavender,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Developer Information",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = ElegantLavender
                        )
                        Text(
                            text = AppConfig.DEVELOPER_NAME,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = ElegantTextPrimary
                        )
                        Text(
                            text = AppConfig.DEVELOPER_EMAIL,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(14.dp))

                // Contact Developer Button
                Button(
                    onClick = {
                        AppConfig.openDeveloperEmail(
                            context = context,
                            subject = AppConfig.SUPPORT_EMAIL_SUBJECT
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("contact_developer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CONTACT DEVELOPER",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 12.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Export / Download APK Button
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            com.example.util.FileUtils.exportApkAsync(context)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ElegantLavender
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("export_download_apk_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "EXPORT / DOWNLOAD APK",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 12.sp
                        )
                    )
                }
            }
        }

        // App Information Details Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_info_details_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "APP INFORMATION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = ElegantLavender
                )

                InfoRow(label = "App Name", value = AppConfig.APP_NAME)
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f))

                InfoRow(label = "Developer", value = AppConfig.DEVELOPER_NAME)
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f))

                InfoRow(label = "Contact Email", value = AppConfig.DEVELOPER_EMAIL)
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f))

                InfoRow(label = "App Version", value = "v$appVersion")
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f))

                InfoRow(label = "Build Number", value = buildNumber)
            }
        }

        // Support & Help Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("need_help_support_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = ElegantDeepPlum,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SupportAgent,
                                contentDescription = "Support",
                                tint = ElegantLavender,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Need Help?",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = ElegantTextPrimary
                        )
                        Text(
                            text = "Have a problem or found a bug? Contact the developer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            AppConfig.openDeveloperEmail(
                                context = context,
                                subject = AppConfig.SUPPORT_EMAIL_SUBJECT
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantDeepPlum,
                            contentColor = ElegantLavender
                        ),
                        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("email_support_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Email Support", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    Button(
                        onClick = { AppConfig.openBugReportEmail(context) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantDarkCard,
                            contentColor = ElegantTextPrimary
                        ),
                        border = BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("report_problem_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = null,
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Report Bug", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Dynamic Firebase Social Community Section
        val activeSocial = socialSection
        if (activeSocial != null && activeSocial.enabled && activeSocial.links.isNotEmpty()) {
            val validLinks = activeSocial.links.filter { it.enabled && it.url.isNotBlank() }
            if (validLinks.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("social_community_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
                    border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text(
                                text = activeSocial.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = ElegantLavender
                            )
                            if (activeSocial.subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = activeSocial.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            validLinks.forEach { item ->
                                val icon = when (item.id.lowercase()) {
                                    "telegram" -> Icons.Filled.Send
                                    "youtube" -> Icons.Filled.Subscriptions
                                    "facebook" -> Icons.Filled.Public
                                    else -> Icons.Filled.OpenInBrowser
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ElegantDarkCard,
                                    border = BorderStroke(1.dp, ElegantDarkBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                context.startActivity(intent)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Could not open link: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ElegantDeepPlum,
                                            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.6f)),
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = item.title,
                                                    tint = ElegantLavender,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = ElegantTextPrimary
                                            )
                                            if (item.description.isNotBlank()) {
                                                Text(
                                                    text = item.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ElegantTextMuted,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        Icon(
                                            imageVector = Icons.Filled.OpenInBrowser,
                                            contentDescription = null,
                                            tint = ElegantLavender,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // App Links & Quick Actions List
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_links_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            border = BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                AboutLinkItem(
                    icon = Icons.Filled.SystemUpdate,
                    title = "Check for Updates",
                    subtitle = when (updateState) {
                        is UpdateCheckState.Checking -> "Checking Firebase for new versions..."
                        is UpdateCheckState.UpdateAvailable -> "Update available (v${(updateState as UpdateCheckState.UpdateAvailable).updateInfo.latestVersionName}) • Tap to install"
                        is UpdateCheckState.LatestVersionInstalled -> "You are on the latest version (v$appVersion)"
                        is UpdateCheckState.Error -> "Could not connect to update server • Tap to retry"
                        else -> "Check Firebase for latest updates"
                    },
                    onClick = {
                        if (updateState is UpdateCheckState.UpdateAvailable) {
                            viewModel?.openUpdateDialog()
                        } else {
                            viewModel?.checkForUpdates(silent = false)
                        }
                    },
                    tag = "about_check_updates_item"
                )

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))

                AboutLinkItem(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Zero data collection guarantee",
                    onClick = { showPrivacyDialog = true },
                    tag = "about_privacy_policy_item"
                )

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))

                AboutLinkItem(
                    icon = Icons.Filled.Gavel,
                    title = "Terms & Conditions",
                    subtitle = "Application usage & fair use guidelines",
                    onClick = { showTermsDialog = true },
                    tag = "about_terms_item"
                )

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))

                AboutLinkItem(
                    icon = Icons.AutoMirrored.Filled.Help,
                    title = "Help & Support",
                    subtitle = "Frequently asked questions and guides",
                    onClick = { showHelpDialog = true },
                    tag = "about_help_item"
                )

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))

                AboutLinkItem(
                    icon = Icons.Filled.Star,
                    title = "Rate App",
                    subtitle = "Rate Smart Video Downloader on Play Store",
                    onClick = { AppConfig.openRateApp(context) },
                    tag = "about_rate_app_item"
                )

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))

                AboutLinkItem(
                    icon = Icons.Filled.Share,
                    title = "Share App",
                    subtitle = "Share with friends & colleagues",
                    onClick = { AppConfig.shareApp(context) },
                    tag = "about_share_app_item"
                )
            }
        }

        // App Credits & Copyright Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Designed & Developed by",
                style = MaterialTheme.typography.bodySmall,
                color = ElegantTextMuted,
                fontSize = 12.sp
            )
            Text(
                text = AppConfig.DEVELOPER_NAME,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = ElegantLavender
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = AppConfig.MADE_WITH_LOVE,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = ElegantTextSecondary,
                fontSize = 13.sp
            )
            Text(
                text = AppConfig.COPYRIGHT_TEXT,
                style = MaterialTheme.typography.labelSmall,
                color = ElegantTextMuted,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // Privacy Policy Dialog
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy", color = ElegantTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Your Privacy is 100% Protected", fontWeight = FontWeight.Bold, color = ElegantLavender)
                    Text(
                        "1. Zero Tracking & Telemetry: Smart Video Downloader does NOT collect, monitor, or upload any personal data, searches, download history, or media files to any server.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        "2. On-Device Storage: All files and database entries remain strictly inside your device's local storage and MediaStore library.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        "3. Clipboard Safety: Clipboard inspection only processes supported video links locally without transmitting clipboard content.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    )
                ) {
                    Text("Close")
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // Terms & Conditions Dialog
    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms & Conditions", color = ElegantTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Fair Use Guidelines", fontWeight = FontWeight.Bold, color = ElegantLavender)
                    Text(
                        "1. Personal Use: This application is provided for personal, educational, and backup purposes only.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        "2. Copyright Compliance: Users are responsible for respecting the copyright and intellectual property rights of content creators and platforms.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        "3. Disclaimer: The developer (${AppConfig.DEVELOPER_NAME}) does not host, stream, or distribute any video content. All streams are retrieved directly by client request.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showTermsDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    )
                ) {
                    Text("I Understand")
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // Help & Support Dialog
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Help & Support", color = ElegantTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("How to Download Videos?", fontWeight = FontWeight.Bold, color = ElegantLavender)
                    Text(
                        "• Copy the video link from any app (YouTube, Facebook, TikTok, Instagram, etc.).\n• Paste into the URL box or tap 'Paste from Clipboard'.\n• Select your preferred Video/Audio quality and start downloading.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text("Batch Downloads:", fontWeight = FontWeight.Bold, color = ElegantLavender)
                    Text(
                        "• Paste multiple links separated by newlines to queue all downloads together.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                    Text("Direct Support:", fontWeight = FontWeight.Bold, color = ElegantLavender)
                    Text(
                        "• Need further help? Contact ${AppConfig.DEVELOPER_EMAIL}.",
                        color = ElegantTextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHelpDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    )
                ) {
                    Text("Close")
                }
            },
            containerColor = ElegantDarkSurface
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ElegantTextSecondary,
            fontSize = 13.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = ElegantTextPrimary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun AboutLinkItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ElegantDeepPlum,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElegantLavender,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = ElegantTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ElegantTextSecondary,
                fontSize = 11.sp
            )
        }
    }
}
