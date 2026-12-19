package com.palmnote.ui.bills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.NoDialogWindowAnimation
import com.palmnote.ui.theme.AccentOrange

@Composable
internal fun BillDateTimeCard(date: Long, onDateChange: (Long) -> Unit) {
    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(12.dp)
    ) {
        DateTimeFields(date = date, onDateChange = onDateChange)
    }
}

@Composable
internal fun TransferMetaCard(
    date: Long,
    note: String,
    onDateChange: (Long) -> Unit,
    onNoteChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DateTimeFields(date = date, onDateChange = onDateChange, splitCards = true)
        ModuleCard(
            tint = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
        ) {
            TransferNoteField(note = note, onNoteChange = onNoteChange)
        }
    }
}
@Composable
private fun TransferNoteField(note: String, onNoteChange: (String) -> Unit) {
    Text(
        text = stringResource(R.string.bill_note_optional),
        fontSize = 10.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    BasicTextField(
        value = note,
        onValueChange = onNoteChange,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        maxLines = 3,
        decorationBox = { inner ->
            Box {
                if (note.isEmpty()) {
                    Text(
                        text = stringResource(R.string.note_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                inner()
            }
        }
    )
}

@Composable
internal fun DateTimeFields(
    date: Long,
    onDateChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    splitCards: Boolean = false
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    DateTimeFieldsRow(
        date = date,
        modifier = modifier,
        splitCards = splitCards,
        onDateClick = { showDatePicker = true },
        onTimeClick = { showTimePicker = true }
    )
    if (showDatePicker) {
        BillDatePickerDialog(
            date = date,
            onDateChange = onDateChange,
            onDismiss = { showDatePicker = false }
        )
    }
    if (showTimePicker) {
        BillTimePickerDialog(
            date = date,
            onDateChange = onDateChange,
            onDismiss = { showTimePicker = false }
        )
    }
}

@Composable
private fun DateTimeFieldsRow(
    date: Long,
    modifier: Modifier,
    splitCards: Boolean,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit
) {
    val context = LocalContext.current
    val dateIcon = Icons.Outlined.CalendarMonth
    val dateLabel = stringResource(R.string.bill_date)
    val dateValue = DateUtils.formatDisplayDate(context, date)
    val timeIcon = Icons.Outlined.Schedule
    val timeLabel = stringResource(R.string.bill_time)
    val timeValue = DateUtils.formatTimeOnly(date)
    if (splitCards) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DateTimeCellCard(dateIcon, dateLabel, dateValue, onDateClick, Modifier.weight(1f))
            DateTimeCellCard(timeIcon, timeLabel, timeValue, onTimeClick, Modifier.weight(1f))
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DateTimeCell(dateIcon, dateLabel, dateValue, onDateClick, Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
            DateTimeCell(timeIcon, timeLabel, timeValue, onTimeClick, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DateTimeCellCard(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModuleCard(
        modifier = modifier,
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
    ) {
        DateTimeCell(icon = icon, label = label, value = value, onClick = onClick, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DateTimeCell(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(21.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 15.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillDatePickerDialog(
    date: Long,
    onDateChange: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val timeZoneOffset = java.util.TimeZone.getDefault().getOffset(date)
    val state = rememberDatePickerState(initialSelectedDateMillis = date + timeZoneOffset)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        tonalElevation = 0.dp,
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { utcDate ->
                    val newDateMidnight = utcDate - java.util.TimeZone.getDefault().getOffset(utcDate)
                    onDateChange(DateUtils.preserveTimeOfDay(date, newDateMidnight))
                }
                onDismiss()
            }) { Text(stringResource(R.string.confirm), color = AccentOrange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold) }
        }
    ) {
        NoDialogWindowAnimation()
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillTimePickerDialog(
    date: Long,
    onDateChange: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val ldt = java.time.Instant.ofEpochMilli(date)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
    val timeState = rememberTimePickerState(
        initialHour = ldt.hour,
        initialMinute = ldt.minute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        confirmButton = {
            TextButton(onClick = {
                val newLdt = ldt.withHour(timeState.hour).withMinute(timeState.minute)
                onDateChange(newLdt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                onDismiss()
            }) { Text(stringResource(R.string.confirm), color = AccentOrange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        },
        text = {
            NoDialogWindowAnimation()
            TimePicker(state = timeState)
        }
    )
}
