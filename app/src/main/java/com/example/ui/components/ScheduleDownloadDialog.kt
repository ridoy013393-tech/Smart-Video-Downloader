package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadEntity
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ScheduleDownloadDialog(
    entity: DownloadEntity,
    onDismiss: () -> Unit,
    onConfirmSchedule: (downloadId: Long, scheduledTime: Long?, resumeOnWifi: Boolean) -> Unit,
    onCancelSchedule: (downloadId: Long) -> Unit
) {
    val context = LocalContext.current

    // State for Wi-Fi toggle
    var resumeOnWifi by remember { mutableStateOf(entity.resumeOnWifi) }

    // State for Time-based scheduling
    var enableTimeSchedule by remember { mutableStateOf(entity.scheduledTime != null && entity.scheduledTime > System.currentTimeMillis()) }
    
    val initialCalendar = remember {
        Calendar.getInstance().apply {
            if (entity.scheduledTime != null && entity.scheduledTime > System.currentTimeMillis()) {
                timeInMillis = entity.scheduledTime
            } else {
                // Default to 1 hour in future or 12:00 AM midnight
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
            }
        }
    }

    var selectedCalendar by remember { mutableStateOf(initialCalendar) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM, yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ElegantDeepPlum),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = ElegantLavender,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Schedule Download",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextPrimary
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = ElegantTextMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_dialog_content"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Video title summary
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = ElegantDarkBg),
                    border = BorderStroke(1.dp, ElegantDarkBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = entity.title,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ElegantTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entity.quality} • ${entity.format.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElegantTextSecondary
                        )
                    }
                }

                // Option 1: Resume when connected to Wi-Fi
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { resumeOnWifi = !resumeOnWifi },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (resumeOnWifi) ElegantDeepPlum.copy(alpha = 0.4f) else ElegantDarkCard
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (resumeOnWifi) ElegantLavender.copy(alpha = 0.6f) else ElegantDarkBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (resumeOnWifi) ElegantDeepPlum else ElegantDarkBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = if (resumeOnWifi) ElegantLavender else ElegantTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Auto Resume on Wi-Fi",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ElegantTextPrimary
                                )
                                Text(
                                    text = "Pauses now, resumes when Wi-Fi connects",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = resumeOnWifi,
                            onCheckedChange = { resumeOnWifi = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantLavender,
                                checkedTrackColor = ElegantDeepPlum,
                                uncheckedThumbColor = ElegantTextMuted,
                                uncheckedTrackColor = ElegantDarkBg
                            ),
                            modifier = Modifier.testTag("switch_resume_wifi")
                        )
                    }
                }

                // Option 2: Resume at Specific Time
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (enableTimeSchedule) ElegantDeepPlum.copy(alpha = 0.4f) else ElegantDarkCard
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (enableTimeSchedule) ElegantLavender.copy(alpha = 0.6f) else ElegantDarkBorder
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (enableTimeSchedule) ElegantDeepPlum else ElegantDarkBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = if (enableTimeSchedule) ElegantLavender else ElegantTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Resume at Specific Time",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElegantTextPrimary
                                    )
                                    Text(
                                        text = "Download starts automatically on time",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ElegantTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Switch(
                                checked = enableTimeSchedule,
                                onCheckedChange = { enableTimeSchedule = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ElegantLavender,
                                    checkedTrackColor = ElegantDeepPlum,
                                    uncheckedThumbColor = ElegantTextMuted,
                                    uncheckedTrackColor = ElegantDarkBg
                                ),
                                modifier = Modifier.testTag("switch_time_schedule")
                            )
                        }

                        // Date & Time pickers
                        if (enableTimeSchedule) {
                            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Date Selector Button
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            showDatePicker(context, selectedCalendar) { newCal ->
                                                selectedCalendar = newCal
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = ElegantDarkBg),
                                    border = BorderStroke(1.dp, ElegantDarkBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarToday,
                                            contentDescription = null,
                                            tint = ElegantLavender,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = dateFormatter.format(selectedCalendar.time),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = ElegantTextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                // Time Selector Button
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            showTimePicker(context, selectedCalendar) { newCal ->
                                                selectedCalendar = newCal
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = ElegantDarkBg),
                                    border = BorderStroke(1.dp, ElegantDarkBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AccessTime,
                                            contentDescription = null,
                                            tint = ElegantLavender,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = timeFormatter.format(selectedCalendar.time),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = ElegantTextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Preset quick timer buttons (e.g. In 1 Hour, Tonight at Midnight)
                if (enableTimeSchedule) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickScheduleChip(
                            label = "+1 Hour",
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.HOUR_OF_DAY, 1)
                                }
                                selectedCalendar = cal
                            }
                        )

                        QuickScheduleChip(
                            label = "+3 Hours",
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.HOUR_OF_DAY, 3)
                                }
                                selectedCalendar = cal
                            }
                        )

                        QuickScheduleChip(
                            label = "Tonight 12 AM",
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    add(Calendar.DAY_OF_YEAR, 1)
                                }
                                selectedCalendar = cal
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val scheduledTimeMillis = if (enableTimeSchedule) selectedCalendar.timeInMillis else null
                    onConfirmSchedule(entity.id, scheduledTimeMillis, resumeOnWifi)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElegantLavender,
                    contentColor = ElegantDeepPlum
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_schedule_button")
            ) {
                Text("Set Schedule", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (entity.scheduledTime != null || entity.resumeOnWifi) {
                TextButton(
                    onClick = {
                        onCancelSchedule(entity.id)
                        onDismiss()
                    }
                ) {
                    Text("Clear Schedule", color = Color(0xFFE57373))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = ElegantLavender)
                }
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun ScheduleBatchQueueDialog(
    queueCount: Int,
    onDismiss: () -> Unit,
    onConfirmSchedule: (scheduledTime: Long?, resumeOnWifi: Boolean) -> Unit,
    onCancelSchedule: () -> Unit
) {
    val context = LocalContext.current
    var resumeOnWifi by remember { mutableStateOf(false) }
    var enableTimeSchedule by remember { mutableStateOf(true) }

    val initialCalendar = remember {
        Calendar.getInstance().apply {
            // Default to next 2:00 AM off-peak hours
            val currentHour = get(Calendar.HOUR_OF_DAY)
            if (currentHour >= 2) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
    }

    var selectedCalendar by remember { mutableStateOf(initialCalendar) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM, yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElegantDeepPlum,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Schedule Batch",
                            tint = ElegantLavender,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Schedule Batch Queue",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ElegantTextPrimary
                        )
                    )
                    Text(
                        text = "$queueCount items in queue",
                        style = MaterialTheme.typography.bodySmall.copy(color = ElegantLavender)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Off-peak quick presets
                Text(
                    text = "QUICK OFF-PEAK PRESETS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = ElegantLavender,
                        letterSpacing = 0.8.sp
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickScheduleChip("🌙 02:00 AM (Off-peak)") {
                        enableTimeSchedule = true
                        selectedCalendar = Calendar.getInstance().apply {
                            if (get(Calendar.HOUR_OF_DAY) >= 2) add(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 2)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                        }
                    }

                    QuickScheduleChip("🕛 Midnight (12 AM)") {
                        enableTimeSchedule = true
                        selectedCalendar = Calendar.getInstance().apply {
                            if (get(Calendar.HOUR_OF_DAY) >= 0) add(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickScheduleChip("+1 Hour") {
                        enableTimeSchedule = true
                        selectedCalendar = Calendar.getInstance().apply {
                            add(Calendar.HOUR_OF_DAY, 1)
                            set(Calendar.SECOND, 0)
                        }
                    }

                    QuickScheduleChip("+3 Hours") {
                        enableTimeSchedule = true
                        selectedCalendar = Calendar.getInstance().apply {
                            add(Calendar.HOUR_OF_DAY, 3)
                            set(Calendar.SECOND, 0)
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder, thickness = 1.dp)

                // Time picker row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Start at Specified Time",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = ElegantTextPrimary
                            )
                        )
                        Text(
                            text = if (enableTimeSchedule) {
                                "${dateFormatter.format(selectedCalendar.time)} at ${timeFormatter.format(selectedCalendar.time)}"
                            } else {
                                "Disabled (Immediate start)"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = ElegantLavender)
                        )
                    }

                    Switch(
                        checked = enableTimeSchedule,
                        onCheckedChange = { enableTimeSchedule = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ElegantLavender,
                            checkedTrackColor = ElegantDeepPlum,
                            uncheckedThumbColor = ElegantTextMuted,
                            uncheckedTrackColor = ElegantDarkBg
                        )
                    )
                }

                if (enableTimeSchedule) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showDatePicker(context, selectedCalendar) { newCal ->
                                        selectedCalendar = newCal
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = dateFormatter.format(selectedCalendar.time),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = ElegantTextPrimary,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElegantDarkBg,
                            border = BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showTimePicker(context, selectedCalendar) { newCal ->
                                        selectedCalendar = newCal
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = ElegantLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = timeFormatter.format(selectedCalendar.time),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = ElegantTextPrimary,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder, thickness = 1.dp)

                // Wi-Fi Only toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Require Wi-Fi Connection",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = ElegantTextPrimary
                                )
                            )
                        }
                        Text(
                            text = "Queue will only download when connected to Wi-Fi",
                            style = MaterialTheme.typography.bodySmall.copy(color = ElegantTextSecondary),
                            fontSize = 11.sp
                        )
                    }

                    Switch(
                        checked = resumeOnWifi,
                        onCheckedChange = { resumeOnWifi = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ElegantLavender,
                            checkedTrackColor = ElegantDeepPlum,
                            uncheckedThumbColor = ElegantTextMuted,
                            uncheckedTrackColor = ElegantDarkBg
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTime = if (enableTimeSchedule) selectedCalendar.timeInMillis else null
                    onConfirmSchedule(finalTime, resumeOnWifi)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElegantLavender,
                    contentColor = ElegantDeepPlum
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Schedule All ($queueCount)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        onCancelSchedule()
                        onDismiss()
                    }
                ) {
                    Text("Clear All", color = Color(0xFFE57373))
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = ElegantLavender)
                }
            }
        },
        containerColor = ElegantDarkSurface,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun QuickScheduleChip(
    label: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ElegantDeepPlum.copy(alpha = 0.5f)),
        border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.3f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = ElegantLavender,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private fun showDatePicker(
    context: Context,
    calendar: Calendar,
    onDateSelected: (Calendar) -> Unit
) {
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val newCal = Calendar.getInstance().apply {
                timeInMillis = calendar.timeInMillis
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
            }
            onDateSelected(newCal)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun showTimePicker(
    context: Context,
    calendar: Calendar,
    onTimeSelected: (Calendar) -> Unit
) {
    TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val newCal = Calendar.getInstance().apply {
                timeInMillis = calendar.timeInMillis
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
            }
            onTimeSelected(newCal)
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        false
    ).show()
}
