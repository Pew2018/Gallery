package org.fossify.gallery.next.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar
import java.util.TimeZone
import org.fossify.gallery.next.R

/**
 * Date and time for "fix capture date" (D079).
 *
 * Two steps because a [DatePicker] and a [TimePicker] do not fit one dialog: the calendar alone
 * is about 480dp tall and the clock about 300dp. The date comes first, its confirm button moves
 * on to the clock, and the clock's confirm is what applies — the picker is opened from the
 * action sheet, so nothing is written until the user has seen both.
 *
 * [initialEpochMs] seeds both steps with what the file already carries (its capture date, else
 * its modified date), so a wrong day only needs the day corrected.
 */
@Composable
fun FixTakenAtDialog(
    initialEpochMs: Long,
    onDismiss: () -> Unit,
    onApply: (takenAtEpochMs: Long) -> Unit,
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
    var pickingTime by remember { mutableStateOf(false) }

    val pickedDay = dateState.selectedDateMillis
    if (!pickingTime) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    enabled = pickedDay != null,
                    onClick = { pickingTime = true },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        ) {
            DatePicker(
                state = dateState,
                // The default title resolves against the system locale, which can differ from
                // the language picked inside the app.
                title = {
                    Text(
                        text = stringResource(R.string.action_fix_taken),
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    } else {
        // A plain AlertDialog is too narrow for the clock, so the window is sized here and the
        // surface is drawn the way DatePickerDialog draws it. The clock carries its own 24dp
        // padding, so only the header and the buttons are inset here.
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = stringResource(R.string.action_fix_taken),
                            modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        TimePicker(state = timeState)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // "Cancel" drops the whole fix rather than walking back to the
                            // calendar: a back label would be a new string in ten languages.
                            TextButton(onClick = onDismiss) {
                                Text(text = stringResource(R.string.album_cancel))
                            }
                            TextButton(
                                enabled = pickedDay != null,
                                onClick = {
                                    val day = pickedDay ?: return@TextButton
                                    onApply(combine(day, timeState.hour, timeState.minute, zone))
                                },
                            ) {
                                Text(text = stringResource(R.string.action_confirm))
                            }
                        }
                    }
                }
            }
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
