package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomShortcut
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.isAppDarkTheme

private data class PopularPresetSite(
    val label: String,
    val url: String,
    val colorHex: Long
)

private val POPULAR_PRESET_SITES = listOf(
    PopularPresetSite("Pinterest", "https://www.pinterest.com", 0xFFE60023),
    PopularPresetSite("X / Twitter", "https://x.com", 0xFF1F2937),
    PopularPresetSite("Reddit", "https://www.reddit.com", 0xFFFF4500),
    PopularPresetSite("Vimeo", "https://vimeo.com", 0xFF1AB7EA),
    PopularPresetSite("SoundCloud", "https://soundcloud.com", 0xFFFF5500),
    PopularPresetSite("Dailymotion", "https://www.dailymotion.com", 0xFF0066DC)
)

private val SHORTCUT_COLORS = listOf(
    0xFF7C3AED, 0xFF0EA5E9, 0xFFE11D48, 0xFF10B981, 0xFFF59E0B, 0xFF6366F1
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OthersShortcutsBottomSheet(
    customShortcuts: List<CustomShortcut>,
    onAddShortcut: (label: String, url: String, colorHex: Long) -> Boolean,
    onRemoveShortcut: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenPrivateVault: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isAppDarkTheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ElegantDarkSurface,
        contentColor = ElegantTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Others & Shortcuts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                    Text(
                        text = "যেকোনো লিংক দিয়ে নিজের শর্টকাট তৈরি করুন",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElegantTextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onDismiss()
                            onOpenPrivateVault()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("others_private_vault_lock_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Private Vault",
                            tint = ElegantTextMuted.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = ElegantTextSecondary
                        )
                    }
                }
            }

            // 1. Add Custom Shortcut Form
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ElegantDarkBg,
                border = BorderStroke(1.dp, ElegantDarkBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddLink,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "নতুন শর্টকাট যোগ করুন",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantTextPrimary
                        )
                    }

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            errorMsg = null
                        },
                        label = { Text("নাম (যেমন: My Site)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElegantLavender,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantTextPrimary,
                            unfocusedTextColor = ElegantTextPrimary,
                            focusedLabelColor = ElegantLavender,
                            unfocusedLabelColor = ElegantTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_shortcut_name_input")
                    )

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            errorMsg = null
                        },
                        label = { Text("লিংক (যেমন: example.com)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantTextPrimary,
                            unfocusedTextColor = ElegantTextPrimary,
                            focusedLabelColor = AccentCyan,
                            unfocusedLabelColor = ElegantTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_shortcut_url_input")
                    )

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantError
                        )
                    }

                    Button(
                        onClick = {
                            val label = nameInput.trim()
                            val url = urlInput.trim()
                            if (label.isBlank()) {
                                errorMsg = "অনুগ্রহ করে শর্টকাটের একটি নাম লিখুন।"
                                return@Button
                            }
                            if (url.isBlank()) {
                                errorMsg = "অনুগ্রহ করে একটি সঠিক লিংক দিন।"
                                return@Button
                            }
                            val color = SHORTCUT_COLORS[customShortcuts.size % SHORTCUT_COLORS.size]
                            val ok = onAddShortcut(label, url, color)
                            if (ok) {
                                nameInput = ""
                                urlInput = ""
                                errorMsg = null
                                Toast.makeText(context, "\"$label\" শর্টকাট যোগ হয়েছে", Toast.LENGTH_SHORT).show()
                            } else {
                                errorMsg = "সঠিক ওয়েবসাইট লিংক দিন (যেমন: https://example.com)।"
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantLavender,
                            contentColor = if (isDark) ElegantDeepPlum else Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("custom_shortcut_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("শর্টকাট যোগ করুন", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 2. Quick Tools (Moved here from Home to keep Home ultra-clean)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Tools",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElegantTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OtherQuickToolTile(
                        icon = Icons.Filled.Favorite,
                        label = "Saved",
                        tint = Color(0xFFFF4D6D),
                        onClick = {
                            onDismiss()
                            onOpenSaved()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OtherQuickToolTile(
                        icon = Icons.Filled.Layers,
                        label = "Batch Links",
                        tint = AccentCyan,
                        onClick = {
                            onDismiss()
                            onOpenBatch()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OtherQuickToolTile(
                        icon = Icons.Filled.AutoAwesome,
                        label = "AI Helper",
                        tint = ElegantLavender,
                        onClick = {
                            onDismiss()
                            onOpenAi()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Popular Sites (1-tap open or pin to Home)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Popular Sites",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElegantTextSecondary
                )
                POPULAR_PRESET_SITES.forEach { preset ->
                    val alreadyPinned = customShortcuts.any { it.url.equals(preset.url, ignoreCase = true) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElegantDarkBg,
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onOpenUrl(preset.url)
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(preset.colorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.label.first().uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ElegantTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = preset.url.removePrefix("https://www.").removePrefix("https://"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (!alreadyPinned) {
                                        val ok = onAddShortcut(preset.label.substringBefore(" "), preset.url, preset.colorHex)
                                        if (ok) {
                                            Toast.makeText(context, "${preset.label} হোমে যোগ হয়েছে", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        onDismiss()
                                        onOpenUrl(preset.url)
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (alreadyPinned) Icons.Filled.OpenInNew else Icons.Filled.Add,
                                    contentDescription = if (alreadyPinned) "Open" else "Pin to Home",
                                    tint = if (alreadyPinned) ElegantTextMuted else ElegantLavender,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Manage Custom Shortcuts
            if (customShortcuts.isNotEmpty()) {
                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your Shortcuts (${customShortcuts.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextSecondary
                    )
                    customShortcuts.forEach { shortcut ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onOpenUrl(shortcut.url)
                                    }
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(shortcut.colorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = shortcut.label.firstOrNull()?.uppercase() ?: "?",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shortcut.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElegantTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = shortcut.url.removePrefix("https://").removePrefix("http://"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElegantTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveShortcut(shortcut.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove shortcut",
                                        tint = ElegantError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherQuickToolTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = ElegantDarkBg,
        border = BorderStroke(1.dp, ElegantDarkBorder),
        modifier = modifier.height(68.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = ElegantTextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
