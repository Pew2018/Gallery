package org.fossify.gallery.next.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.TimeZone
import org.fossify.gallery.next.R

/**
 * Date and time for "fix capture date" (D079, D083).
 *
 * [DatePickerDialog] is the same window family as an alert: the dim sits behind it, so the
 * status and navigation bars stay the activity's edge-to-edge bars, and the platform pans the
 * card with the keyboard. A fullscreen window that painted its own bars left those bands
 * undimmed, and snapping alignment off a boolean IME inset dropped the pan animation.
 *
 * Calendar, typed date, and clock stay in this one dialog. Nothing here animates its own size;
 * the window wraps the current step, and the keyboard motion belongs to the platform.
 *
 * [initialEpochMs] seeds every state with what the file already carries (its capture date, else
 * its modified date), so a wrong day only needs the day corrected.
 */
@Composable
fun FixTakenAtDialog(
    initialEpochMs: Long,
    onDismiss: () -> Unit,
    onApply: (takenAtEpochMs: Long, setModifiedTime: Boolean) -> Unit,
) {
    val zone = remember { TimeZone.getDefault() }
    val initial = remember(initialEpochMs) { localCalendar(initialEpochMs, zone) }
    val dateState = rememberDatePickerState(
        // The date picker works in UTC days; hand it the day the local zone is on.
        initialSelectedDateMillis = dayInUtc(initial, zone),
    )
    val context = LocalContext.current
    val timeState = rememberTimePickerState(
        initialHour = initial.get(Calendar.HOUR_OF_DAY),
        initialMinute = initial.get(Calendar.MINUTE),
        is24Hour = DateFormat.is24HourFormat(context),
    )
    var typing by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var setModifiedTime by remember { mutableStateOf(false) }
    var typed by remember(initialEpochMs) { mutableStateOf(TypedDate.fromUtcDay(dayInUtc(initial, zone))) }
    val typedDay = typed.toUtcDay()
    val pickedDay = if (typing) typedDay else dateState.selectedDateMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            AppTextButton(
                enabled = pickedDay != null,
                onClick = {
                    if (!pickingTime) {
                        pickingTime = true
                    } else {
                        val day = pickedDay
                        if (day != null) {
                            onApply(
                                combine(day, timeState.hour, timeState.minute, zone),
                                setModifiedTime,
                            )
                        }
                    }
                },
            ) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    ) {
        Header(
            pickingTime = pickingTime,
            typing = typing,
            onToggleTyping = {
                if (typing) {
                    // Leaving typed input: carry the typed day, if it is a real
                    // one, so the calendar opens on it.
                    typedDay?.let { dateState.selectedDateMillis = it }
                } else {
                    // Entering it: start from whatever the calendar is showing.
                    dateState.selectedDateMillis?.let {
                        typed = TypedDate.fromUtcDay(it)
                    }
                }
                typing = !typing
            },
            onBackToCalendar = { pickingTime = false },
        )
        when {
            pickingTime -> ClockStep(
                timeState = timeState,
                setModifiedTime = setModifiedTime,
                onSetModifiedTime = { setModifiedTime = it },
            )
            typing -> TypedStep(
                typed = typed,
                typedDay = typedDay,
                onChange = { typed = it },
            )
            // No built-in title (ours is above) and no mode toggle: the
            // calendar is the only thing this state shows.
            else -> DatePicker(
                state = dateState,
                showModeToggle = false,
                title = null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Header(
    pickingTime: Boolean,
    typing: Boolean,
    onToggleTyping: () -> Unit,
    onBackToCalendar: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 8.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.action_fix_taken),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (pickingTime) {
            AppTextButton(onClick = onBackToCalendar) {
                Text(text = stringResource(R.string.search_back))
            }
        } else {
            AppTextButton(onClick = onToggleTyping) {
                Text(
                    text = stringResource(
                        if (typing) R.string.search_back else R.string.action_fix_taken_manual,
                    ),
                )
            }
        }
    }
}

private data class TypedDate(val year: String, val month: String, val day: String) {
    fun toUtcDay(): Long? = typedDateUtc(
        year = year.toIntOrNull(),
        month = month.toIntOrNull(),
        day = day.toIntOrNull(),
    )

    companion object {
        /** The typed fields for the UTC day [utcMillis], zero-padded as the picker shows it. */
        fun fromUtcDay(utcMillis: Long): TypedDate {
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = utcMillis
            }
            return TypedDate(
                year = utc.get(Calendar.YEAR).toString(),
                month = (utc.get(Calendar.MONTH) + 1).toString().padStart(2, '0'),
                day = utc.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0'),
            )
        }
    }
}

@Composable
private fun TypedStep(
    typed: TypedDate,
    typedDay: Long?,
    onChange: (TypedDate) -> Unit,
) {
    // Year first in most of the world, but not all of it: the fields follow the locale's own
    // order, so the same three numbers do not move around between languages.
    val context = LocalContext.current
    val order = remember(context) { DateFormat.getDateFormatOrder(context) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DatePickerDefaults.DatePickerHeadline(
            selectedDateMillis = typedDay,
            displayMode = DisplayMode.Input,
            dateFormatter = DatePickerDefaults.dateFormatter(),
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            order.forEachIndexed { index, symbol ->
                val value = when (symbol) {
                    'y' -> typed.year
                    'M' -> typed.month
                    else -> typed.day
                }
                val onValueChange: (String) -> Unit = when (symbol) {
                    'y' -> { next -> onChange(typed.copy(year = next.take(4))) }
                    'M' -> { next -> onChange(typed.copy(month = next.take(2))) }
                    else -> { next -> onChange(typed.copy(day = next.take(2))) }
                }
                AppOutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(if (symbol == 'y') 1.5f else 1f),
                    singleLine = true,
                    // No label: the three boxes are the year, month and day of the date above
                    // them, and a label per box would be three more strings in ten languages.
                    isError = typedDay == null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (index == order.lastIndex) ImeAction.Done else ImeAction.Next,
                    ),
                )
            }
        }
        if (typedDay == null) {
            Text(
                text = stringResource(R.string.action_fix_taken_invalid_date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ClockStep(
    timeState: TimePickerState,
    setModifiedTime: Boolean,
    onSetModifiedTime: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Given the sheet's full width, the dial lays out from the start edge and the
            // left numerals meet the corner clip. Measure it at its own width, then centre.
            TimePicker(
                state = timeState,
                layoutType = TimePickerLayoutType.Vertical,
                modifier = Modifier.wrapContentWidth(unbounded = true),
            )
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.action_fix_taken_set_modified),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            AppSwitch(checked = setModifiedTime, onCheckedChange = onSetModifiedTime)
        }
    }
}

/** [epochMs] as a calendar in [zone]. */
private fun localCalendar(epochMs: Long, zone: TimeZone): Calendar =
    Calendar.getInstance(zone).apply { timeInMillis = epochMs }

/**
 * The local year/month/day of [local] expressed as the UTC midnight the date picker expects.
 *
 * Reading the day out of a local calendar and re-stamping it as UTC is what keeps the picker on
 * the day the user is looking at, instead of a day earlier or later by the zone offset.
 */
internal fun dayInUtc(local: Calendar, zone: TimeZone): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.set(
        local.get(Calendar.YEAR),
        local.get(Calendar.MONTH),
        local.get(Calendar.DAY_OF_MONTH),
        0,
        0,
        0,
    )
    return utc.timeInMillis
}

/**
 * The UTC midnight of [year]-[month]-[day], or null when that day does not exist.
 *
 * Typed input cannot be trusted to be a date: 31 April passes any per-field range check, and a
 * typed month of 13 has to be rejected rather than rolled into January, which is what a lenient
 * [Calendar] does.
 */
internal fun typedDateUtc(year: Int?, month: Int?, day: Int?): Long? {
    if (year == null || month == null || day == null) return null
    if (year !in TypedYearRange) return null
    if (month !in 1..12 || day !in 1..31) return null
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.isLenient = false
    utc.set(year, month - 1, day, 0, 0, 0)
    return try {
        utc.timeInMillis
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** The year range the picker itself offers, so a typed year cannot land where it cannot go. */
private val TypedYearRange = 1900..2100

/** The instant [hour]:[minute] of the day [dayUtcMillis] names, read in [zone]. */
internal fun combine(dayUtcMillis: Long, hour: Int, minute: Int, zone: TimeZone): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dayUtcMillis }
    val local = Calendar.getInstance(zone)
    local.clear()
    local.set(
        utc.get(Calendar.YEAR),
        utc.get(Calendar.MONTH),
        utc.get(Calendar.DAY_OF_MONTH),
        hour,
        minute,
        0,
    )
    return local.timeInMillis
}
