package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadEntity
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantError
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.util.FileUtils

@Composable
fun RenameFileDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newTitle by remember { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Rename File", fontWeight = FontWeight.Bold, color = ElegantTextPrimary)
        },
        text = {
            Column {
                Text(
                    "Enter a new title for this file:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElegantTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("File Name", color = ElegantTextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ElegantTextPrimary,
                        unfocusedTextColor = ElegantTextPrimary,
                        focusedBorderColor = ElegantLavender,
                        unfocusedBorderColor = ElegantDarkBorder,
                        cursorColor = ElegantLavender
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_input_field")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newTitle.isNotBlank()) {
                        onConfirm(newTitle.trim())
                    }
                },
                enabled = newTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElegantLavender,
                    contentColor = ElegantDeepPlum
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_rename_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ElegantLavender)
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun DeleteConfirmDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    var alsoDeleteFile by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                tint = ElegantError,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text("Delete Download?", fontWeight = FontWeight.Bold, color = ElegantTextPrimary)
        },
        text = {
            Column {
                Text(
                    text = "Are you sure you want to remove \"$title\"?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElegantTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = alsoDeleteFile,
                        onCheckedChange = { alsoDeleteFile = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ElegantLavender,
                            checkmarkColor = ElegantDeepPlum,
                            uncheckedColor = ElegantDarkBorder
                        ),
                        modifier = Modifier.testTag("delete_file_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Also delete file from storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElegantTextPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(alsoDeleteFile) },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantError),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ElegantLavender)
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun FileInfoDialog(
    entity: DownloadEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Info, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(30.dp))
        },
        title = {
            Text("File Information", fontWeight = FontWeight.Bold, color = ElegantTextPrimary)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoRow("Title", entity.title)
                InfoRow("Format", entity.format.uppercase())
                if (!entity.quality.isNullOrBlank()) {
                    InfoRow("Quality", entity.quality)
                }
                if (entity.totalBytes > 0) {
                    InfoRow("File Size", FileUtils.formatFileSize(entity.totalBytes))
                }
                if (!entity.duration.isNullOrBlank()) {
                    InfoRow("Duration", entity.duration)
                }
                InfoRow("Downloaded At", FileUtils.formatDateTime(entity.completedAt ?: entity.createdAt))
                if (!entity.filePath.isNullOrBlank()) {
                    InfoRow("Storage Location", entity.filePath)
                }
                InfoRow("Source URL", entity.originalVideoUrl)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ElegantLavender, contentColor = ElegantDeepPlum),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ElegantLavender,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = ElegantTextPrimary,
            fontSize = 13.sp
        )
    }
}

@Composable
fun LegalSafetyDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Security, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(30.dp))
        },
        title = {
            Text("Legal & Content Safety", fontWeight = FontWeight.Bold, color = ElegantTextPrimary)
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Smart Video Downloader is intended only for personal and lawful use. Users are responsible for respecting the copyright and intellectual property rights of content owners.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElegantTextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "• Download only public content that you have rights to access or for offline personal viewing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElegantTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• This application does NOT bypass DRM, encryption, or access controls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElegantTextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ElegantLavender, contentColor = ElegantDeepPlum),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("I Understand", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(24.dp)
    )
}
