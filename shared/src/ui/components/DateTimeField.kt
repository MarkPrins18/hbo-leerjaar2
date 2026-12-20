package nl.carsharing.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.clear_date_time
import nl.carsharing.app.resources.clear_time
import nl.carsharing.app.resources.date_time_placeholder
import nl.carsharing.app.resources.common_cancel
import nl.carsharing.app.resources.common_ok
import nl.carsharing.app.resources.select_date_time
import nl.carsharing.app.resources.select_time
import nl.carsharing.app.resources.time_placeholder
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Close
import nl.carsharing.app.ui.icons.DateRange
import nl.carsharing.app.ui.icons.Schedule
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.util.DateTimeFormat
import nl.carsharing.app.ui.util.formatTime
import nl.carsharing.app.ui.util.jsonSaver
import org.jetbrains.compose.resources.stringResource

private const val MILLIS_PER_DAY = 86_400_000L

@Composable
fun DateTimeField(
    value: LocalDateTime?,
    onValueChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onClearClick: (() -> Unit)? = null
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var pickedDate by rememberSaveable(stateSaver = jsonSaver<LocalDate?>()) { mutableStateOf(null) }

    PickerField(
        text = value?.let { DateTimeFormat.format(it) } ?: "",
        placeholder = stringResource(Res.string.date_time_placeholder),
        icon = AppIcons.DateRange,
        selectLabel = stringResource(Res.string.select_date_time),
        clearLabel = stringResource(Res.string.clear_date_time),
        onClick = { showDatePicker = true },
        onClearClick = onClearClick.takeIf { value != null },
        isError = isError,
        modifier = modifier
    )

    if (showDatePicker) {
        DatePickerPopup(
            initial = value?.date,
            onConfirm = { date ->
                showDatePicker = false
                pickedDate = date
            },
            onDismiss = { showDatePicker = false }
        )
    }

    pickedDate?.let { date ->
        TimePickerPopup(
            initial = value?.time,
            onConfirm = { time ->
                pickedDate = null
                onValueChange(LocalDateTime(date, time))
            },
            onDismiss = { pickedDate = null }
        )
    }
}

@Composable
fun TimeField(
    value: LocalTime?,
    onValueChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onClearClick: (() -> Unit)? = null
) {
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    PickerField(
        text = value?.let(::formatTime).orEmpty(),
        placeholder = stringResource(Res.string.time_placeholder),
        icon = AppIcons.Schedule,
        selectLabel = stringResource(Res.string.select_time),
        clearLabel = stringResource(Res.string.clear_time),
        onClick = { showTimePicker = true },
        onClearClick = onClearClick.takeIf { value != null },
        isError = isError,
        modifier = modifier
    )

    if (showTimePicker) {
        TimePickerPopup(
            initial = value,
            onConfirm = { time ->
                showTimePicker = false
                onValueChange(time)
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

/** Read-only field that opens a picker; with [onClearClick] the icon becomes a clear button. */
@Composable
private fun PickerField(
    text: String,
    placeholder: String,
    icon: ImageVector,
    selectLabel: String,
    clearLabel: String,
    onClick: () -> Unit,
    onClearClick: (() -> Unit)?,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        CompactTextField(
            value = text,
            onValueChange = { },
            readOnly = true,
            placeholder = placeholder,
            isError = isError,
            trailingIcon = {
                if (onClearClick != null) {
                    Spacer(Modifier.size(18.dp))
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = selectLabel,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(onClickLabel = selectLabel, role = Role.Button, onClick = onClick)
        )
        // On top of the overlay above, so a tap on the icon clears instead of opening the picker.
        if (onClearClick != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(34.dp)
                    .clickable(role = Role.Button, onClick = onClearClick)
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = clearLabel,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerPopup(
    initial: LocalDate?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.let { it.toEpochDays() * MILLIS_PER_DAY }
    )
    val colors = MaterialTheme.colorScheme
    val pickerColors = DatePickerDefaults.colors(
        containerColor = colors.surface,
        selectedDayContainerColor = colors.primaryContainer,
        selectedDayContentColor = colors.onPrimaryContainer,
        selectedYearContainerColor = colors.primaryContainer,
        selectedYearContentColor = colors.onPrimaryContainer,
        todayDateBorderColor = colors.outline,
        todayContentColor = colors.onSurface
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = pickerColors,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onConfirm(LocalDate.fromEpochDays((it / MILLIS_PER_DAY).toInt()))
                    }
                },
                enabled = state.selectedDateMillis != null
            ) { Text(stringResource(Res.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        }
    ) {
        DatePicker(state = state, colors = pickerColors)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerPopup(
    initial: LocalTime?,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initial?.hour ?: 10,
        initialMinute = initial?.minute ?: 0,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime(state.hour, state.minute)) }) {
                Text(stringResource(Res.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = MaterialTheme.colorScheme.surfaceVariant,
                    timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    timeSelectorContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun DateTimeFieldPreview() {
    CarSharingTheme {
        var value by remember { mutableStateOf<LocalDateTime?>(LocalDateTime(2026, 11, 20, 10, 0)) }
        DateTimeField(value = value, onValueChange = { value = it }, onClearClick = { value = null })
    }
}

@Preview(showBackground = true)
@Composable
private fun TimeFieldPreview() {
    CarSharingTheme {
        var value by remember { mutableStateOf<LocalTime?>(null) }
        TimeField(value = value, onValueChange = { value = it }, onClearClick = { value = null })
    }
}
