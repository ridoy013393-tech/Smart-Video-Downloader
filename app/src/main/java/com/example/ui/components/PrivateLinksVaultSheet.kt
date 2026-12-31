package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PrivateLinkItem
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.isAppDarkTheme
import java.util.Locale

/**
 * Hidden, PIN-locked Private Links Vault.
 * Contains zero pre-populated URLs — users manage, reorder, search, and open
 * their own private bookmarks safely behind the app's SHA-256 4-digit PIN.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateLinksVaultSheet(
    hasPin: Boolean,
    privateLinks: List<PrivateLinkItem>,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onAddLink: (title: String, url: String, category: String) -> Boolean,
    onRemoveLink: (String) -> Unit,
    onMoveLink: (id: String, moveUp: Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = isAppDarkTheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isUnlocked by remember { mutableStateOf(false) }
    var isCreatingPin by remember { mutableStateOf(!hasPin) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showAddForm by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<PrivateLinkItem?>(null) }

    fun submitDigit(d: String) {
        if (pinInput.length >= 4) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pinError = null
        pinInput += d
        if (pinInput.length == 4) {
            if (isCreatingPin) {
                val first = firstPin
                if (first == null) {
                    firstPin = pinInput
                    pinInput = ""
                } else if (first == pinInput) {
                    onSetPin(pinInput)
                    isCreatingPin = false
                    isUnlocked = true
                    pinInput = ""
                    firstPin = null
                } else {
                    pinError = "পিন দুটি মেলেনি। আবার দিন।"
                    pinInput = ""
                    firstPin = null
                }
            } else {
                if (onVerifyPin(pinInput)) {
                    isUnlocked = true
                    pinInput = ""
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    pinError = "ভুল পিন! আবার চেষ্টা করুন।"
                    pinInput = ""
                }
            }
        }
    }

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
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("private_links_vault_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = ElegantLavender,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when {
                            isUnlocked -> "Private Vault (${privateLinks.size})"
                            isCreatingPin && firstPin == null -> "নতুন ৪ সংখ্যার পিন সেট করুন"
                            isCreatingPin -> "পিনটি নিশ্চিত করুন"
                            else -> "Private Vault"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isUnlocked) {
                        IconButton(
                            onClick = { showAddForm = !showAddForm },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("private_vault_toggle_add_btn")
                        ) {
                            Icon(
                                imageVector = if (showAddForm) Icons.Filled.Close else Icons.Filled.Add,
                                contentDescription = if (showAddForm) "Hide form" else "Add link",
                                tint = ElegantLavender
                            )
                        }
                        IconButton(
                            onClick = {
                                isUnlocked = false
                                showAddForm = false
                                searchQuery = ""
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Lock now",
                                tint = ElegantTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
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

            if (!isUnlocked) {
                // PIN Keypad Gate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        repeat(4) { idx ->
                            val filled = idx < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) ElegantLavender else ElegantDarkBorder)
                            )
                        }
                    }

                    Text(
                        text = pinError ?: if (isCreatingPin) {
                            "ব্যক্তিগত লিংক লুকিয়ে রাখতে ৪ ডিজিট পিন সেট করুন।"
                        } else {
                            "লুকানো লিংক দেখতে পিন দিন।"
                        },
                        color = if (!pinError.isNullOrBlank()) ElegantError else ElegantTextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )

                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("", "0", "del")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEach { key ->
                                    when (key) {
                                        "" -> Spacer(modifier = Modifier.size(58.dp))
                                        "del" -> Surface(
                                            onClick = {
                                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            },
                                            shape = CircleShape,
                                            color = ElegantDarkCard,
                                            modifier = Modifier.size(58.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Delete",
                                                    tint = ElegantTextPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        else -> Surface(
                                            onClick = { submitDigit(key) },
                                            shape = CircleShape,
                                            color = ElegantDarkCard,
                                            border = BorderStroke(1.dp, ElegantDarkBorder),
                                            modifier = Modifier.size(58.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = ElegantTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Collapsible Add Private Link Form
                AnimatedVisibility(visible = showAddForm || privateLinks.isEmpty()) {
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
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = {
                                    titleInput = it
                                    formError = null
                                },
                                label = { Text("লিংকের নাম") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElegantLavender,
                                    unfocusedBorderColor = ElegantDarkBorder,
                                    focusedTextColor = ElegantTextPrimary,
                                    unfocusedTextColor = ElegantTextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("private_link_title_input")
                            )

                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = {
                                    urlInput = it
                                    formError = null
                                },
                                label = { Text("ওয়েবসাইট লিংক (https://...)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Next
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentCyan,
                                    unfocusedBorderColor = ElegantDarkBorder,
                                    focusedTextColor = ElegantTextPrimary,
                                    unfocusedTextColor = ElegantTextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("private_link_url_input")
                            )

                            OutlinedTextField(
                                value = categoryInput,
                                onValueChange = { categoryInput = it },
                                label = { Text("ক্যাটাগরি (ঐচ্ছিক)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElegantLavender,
                                    unfocusedBorderColor = ElegantDarkBorder,
                                    focusedTextColor = ElegantTextPrimary,
                                    unfocusedTextColor = ElegantTextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!formError.isNullOrBlank()) {
                                Text(
                                    text = formError.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElegantError
                                )
                            }

                            Button(
                                onClick = {
                                    val t = titleInput.trim()
                                    val u = urlInput.trim()
                                    if (t.isBlank()) {
                                        formError = "নাম লিখুন।"
                                        return@Button
                                    }
                                    if (u.isBlank()) {
                                        formError = "সঠিক লিংক দিন।"
                                        return@Button
                                    }
                                    if (onAddLink(t, u, categoryInput.trim())) {
                                        titleInput = ""
                                        urlInput = ""
                                        categoryInput = ""
                                        formError = null
                                        showAddForm = false
                                        Toast.makeText(context, "ভল্টে সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
                                    } else {
                                        formError = "সঠিক লিংক দিন (যেমন: https://example.com)।"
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
                                    .testTag("private_link_save_btn")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ভল্টে সেভ করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Quick search when 3+ links saved
                if (privateLinks.size >= 3) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("লিংক খুঁজুন...") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = ElegantTextMuted)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElegantLavender,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantTextPrimary,
                            unfocusedTextColor = ElegantTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val filtered = remember(privateLinks, searchQuery) {
                    val q = searchQuery.trim()
                    if (q.isBlank()) privateLinks
                    else privateLinks.filter {
                        it.title.contains(q, ignoreCase = true) ||
                            it.url.contains(q, ignoreCase = true) ||
                            it.category.contains(q, ignoreCase = true)
                    }
                }

                if (privateLinks.isNotEmpty()) {
                    if (filtered.isEmpty()) {
                        Text(
                            text = "কোনো লিংক পাওয়া যায়নি।",
                            color = ElegantTextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(filtered, key = { _, item -> item.id }) { index, item ->
                                val serialLabel = String.format(Locale.US, "%02d", index + 1)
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
                                                onOpenUrl(item.url)
                                            }
                                            .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Serial Badge
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ElegantDeepPlum),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = serialLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = ElegantLavender
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = ElegantTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (item.category.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = AccentCyan.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = item.category,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                            color = AccentCyan,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = item.url.removePrefix("https://").removePrefix("http://"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ElegantTextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        var menuExpanded by remember { mutableStateOf(false) }
                                        Box {
                                            IconButton(
                                                onClick = { menuExpanded = true },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.MoreVert,
                                                    contentDescription = "Link options",
                                                    tint = ElegantTextSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false },
                                                containerColor = ElegantDarkSurface
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("খুলুন", color = ElegantTextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = AccentCyan)
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onDismiss()
                                                        onOpenUrl(item.url)
                                                    }
                                                )
                                                if (searchQuery.isBlank() && index > 0) {
                                                    DropdownMenuItem(
                                                        text = { Text("উপরে নিন", color = ElegantTextPrimary) },
                                                        leadingIcon = {
                                                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = ElegantLavender)
                                                        },
                                                        onClick = {
                                                            menuExpanded = false
                                                            onMoveLink(item.id, true)
                                                        }
                                                    )
                                                }
                                                if (searchQuery.isBlank() && index < filtered.lastIndex) {
                                                    DropdownMenuItem(
                                                        text = { Text("নিচে নিন", color = ElegantTextPrimary) },
                                                        leadingIcon = {
                                                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = ElegantLavender)
                                                        },
                                                        onClick = {
                                                            menuExpanded = false
                                                            onMoveLink(item.id, false)
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("মুছে ফেলুন", color = ElegantError) },
                                                    leadingIcon = {
                                                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = ElegantError)
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        pendingDelete = item
                                                    }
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
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = ElegantDarkSurface,
            title = { Text("লিংকটি মুছে ফেলবেন?", color = ElegantTextPrimary) },
            text = {
                Text(
                    text = "\"${target.title}\" ভল্ট থেকে স্থায়ীভাবে মুছে যাবে।",
                    color = ElegantTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveLink(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantError)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("বাতিল", color = ElegantLavender)
                }
            }
        )
    }
}
