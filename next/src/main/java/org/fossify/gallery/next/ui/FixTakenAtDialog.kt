package org.fossify.gallery.next.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        FixTakenAtDialogM2(
            typing = typing,
            pickingTime = pickingTime,
            typed = typed,
            typedDay = typedDay,
            pickedDay = pickedDay,
            selectedDay = dateState.selectedDateMillis,
            onTypedChange = { typed = it },
            onSelectDay = { dateState.selectedDateMillis = it },
            onToggleTyping = {
                if (typing) {
                    typedDay?.let { dateState.selectedDateMillis = it }
                } else {
                    dateState.selectedDateMillis?.let { typed = TypedDate.fromUtcDay(it) }
                }
                typing = !typing
            },
            onBackToCalendar = { pickingTime = false },
            timeState = timeState,
            setModifiedTime = setModifiedTime,
            onSetModifiedTime = { setModifiedTime = it },
            onDismiss = onDismiss,
            onConfirm = {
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
        )
        return
    }
    FixTakenAtDialogM3E(
        typing = typing,
        pickingTime = pickingTime,
        typed = typed,
        typedDay = typedDay,
        pickedDay = pickedDay,
        dateState = dateState,
        onTypedChange = { typed = it },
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
        timeState = timeState,
        setModifiedTime = setModifiedTime,
        onSetModifiedTime = { setModifiedTime = it },
        onDismiss = onDismiss,
        onConfirm = {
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
    )
}

@Composable
private fun FixTakenAtDialogM3E(
    typing: Boolean,
    pickingTime: Boolean,
    typed: TypedDate,
    typedDay: Long?,
    pickedDay: Long?,
    dateState: DatePickerState,
    onTypedChange: (TypedDate) -> Unit,
    onToggleTyping: () -> Unit,
    onBackToCalendar: () -> Unit,
    timeState: TimePickerState,
    setModifiedTime: Boolean,
    onSetModifiedTime: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        AppDialogSystemBars()
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp, max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Header(
                    pickingTime = pickingTime,
                    typing = typing,
                    onToggleTyping = onToggleTyping,
                    onBackToCalendar = onBackToCalendar,
                )
                when {
                    pickingTime -> ClockStep(
                        timeState = timeState,
                        setModifiedTime = setModifiedTime,
                        onSetModifiedTime = onSetModifiedTime,
                    )
                    typing -> TypedStep(
                        typed = typed,
                        typedDay = typedDay,
                        onChange = onTypedChange,
                    )
                    else -> DatePicker(
                        state = dateState,
                        showModeToggle = false,
                        title = null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = onDismiss) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTextButton(
                        onClick = onConfirm,
                        enabled = pickedDay != null,
                    ) {
                        Text(text = stringResource(R.string.action_confirm))
                    }
                }
            }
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
            .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.action_fix_taken),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
            .padding(start = 24.dp, top = 8.dp, end = 24.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DatePickerDefaults.DatePickerHeadline(
            selectedDateMillis = typedDay,
            displayMode = DisplayMode.Input,
            dateFormatter = DatePickerDefaults.dateFormatter(),
            modifier = Modifier.padding(bottom = 2.dp),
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
                val fieldLabel = stringResource(
                    when (symbol) {
                        'y' -> R.string.edit_date_year
                        'M' -> R.string.edit_date_month
                        else -> R.string.edit_date_day
                    },
                )
                AppOutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(if (symbol == 'y') 1.5f else 1f),
                    label = { Text(text = fieldLabel) },
                    fluentLabel = fieldLabel,
                    singleLine = true,
                    isError = typedDay == null,
                    // Fluent TextField shows its error line inside the field; report the shared
                    // invalid-date message once on the day field.
                    fluentErrorText = if (symbol == 'd' && typedDay == null) {
                        stringResource(R.string.action_fix_taken_invalid_date)
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (index == order.lastIndex) ImeAction.Done else ImeAction.Next,
                    ),
                )
            }
        }
        if (typedDay == null && LocalThemeStyle.current != ThemeStyle.Fluent) {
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
                .padding(top = 4.dp, bottom = 8.dp),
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
                .toggleable(
                    value = setModifiedTime,
                    role = Role.Switch,
                    onValueChange = onSetModifiedTime,
                )
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.action_fix_taken_set_modified),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            AppSwitch(checked = setModifiedTime, onCheckedChange = null)
        }
    }
}

@Composable
private fun FixTakenAtDialogM2(
    typing: Boolean,
    pickingTime: Boolean,
    typed: TypedDate,
    typedDay: Long?,
    pickedDay: Long?,
    selectedDay: Long?,
    onTypedChange: (TypedDate) -> Unit,
    onSelectDay: (Long) -> Unit,
    onToggleTyping: () -> Unit,
    onBackToCalendar: () -> Unit,
    timeState: TimePickerState,
    setModifiedTime: Boolean,
    onSetModifiedTime: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val m2 = M2MaterialTheme.colors
    val actionLabel = when {
        pickingTime -> stringResource(R.string.search_back)
        typing -> stringResource(R.string.search_back)
        else -> stringResource(R.string.action_fix_taken_manual)
    }
    val action = if (pickingTime) onBackToCalendar else onToggleTyping
    Dialog(onDismissRequest = onDismiss) {
        AppDialogSystemBars()
        M2DialogEntrance {
        M2Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp, max = 420.dp),
            shape = RoundedCornerShape(4.dp),
            color = m2.surface,
            elevation = 24.dp,
        ) {
            M2LayerLocals {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp, top = 8.dp)
                            .heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.action_fix_taken),
                            style = M2MaterialTheme.typography.h6,
                            color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        AppTextButton(onClick = action) {
                            Text(text = actionLabel)
                        }
                    }
                    when {
                        pickingTime -> ClockStepM2(
                            timeState = timeState,
                            setModifiedTime = setModifiedTime,
                            onSetModifiedTime = onSetModifiedTime,
                        )
                        typing -> TypedStepM2(
                            typed = typed,
                            typedDay = typedDay,
                            onChange = onTypedChange,
                        )
                        else -> CalendarStepM2(
                            selectedDay = selectedDay ?: pickedDay,
                            onSelectDay = onSelectDay,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppTextButton(onClick = onDismiss) {
                            Text(text = stringResource(R.string.album_cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AppTextButton(onClick = onConfirm, enabled = pickedDay != null) {
                            Text(text = stringResource(R.string.action_confirm))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CalendarStepM2(
    selectedDay: Long?,
    onSelectDay: (Long) -> Unit,
) {
    val zone = remember { TimeZone.getDefault() }
    val todayUtc = remember(zone) { dayInUtc(localCalendar(System.currentTimeMillis(), zone), zone) }
    val locale = LocalConfiguration.current.locales[0]
    val initial = remember { utcParts(selectedDay ?: todayUtc) }
    var displayMonth by remember { mutableIntStateOf(initial.second) }
    var displayYear by remember { mutableIntStateOf(initial.first) }
    LaunchedEffect(selectedDay) {
        if (selectedDay != null) {
            val parts = utcParts(selectedDay)
            displayYear = parts.first
            displayMonth = parts.second
        }
    }
    val firstDayOfWeek = remember { Calendar.getInstance().firstDayOfWeek }
    val shortWeekdays = remember(locale) { DateFormatSymbols.getInstance(locale).shortWeekdays }
    val monthCalendar = remember(displayYear, displayMonth) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(displayYear, displayMonth, 1, 0, 0, 0)
        }
    }
    val daysInMonth = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leading = (monthCalendar.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    val cellCount = ((leading + daysInMonth + 6) / 7) * 7
    val monthTitle = remember(displayYear, displayMonth, locale) {
        val local = Calendar.getInstance().apply {
            clear()
            set(displayYear, displayMonth, 1, 0, 0, 0)
        }
        val pattern = DateFormat.getBestDateTimePattern(locale, "MMMMy")
        SimpleDateFormat(pattern, locale).format(local.time)
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val m2 = M2MaterialTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconButton(
                onClick = {
                    if (displayMonth == 0) {
                        displayMonth = 11
                        displayYear -= 1
                    } else {
                        displayMonth -= 1
                    }
                },
            ) {
                Icon(
                    imageVector = if (rtl) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft,
                    contentDescription = null,
                )
            }
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleMedium,
                color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            AppIconButton(
                onClick = {
                    if (displayMonth == 11) {
                        displayMonth = 0
                        displayYear += 1
                    } else {
                        displayMonth += 1
                    }
                },
            ) {
                Icon(
                    imageVector = if (rtl) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                    contentDescription = null,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(28.dp),
        ) {
            for (i in 0 until 7) {
                val dow = ((firstDayOfWeek - 1 + i) % 7) + 1
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortWeekdays[dow],
                        style = MaterialTheme.typography.labelSmall,
                        color = m2.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
                        maxLines = 1,
                    )
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            (0 until cellCount).chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                    week.forEach { index ->
                        val day = index - leading + 1
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day in 1..daysInMonth) {
                                val cellUtc = utcDayMillis(displayYear, displayMonth, day)
                                val selected = selectedDay != null && selectedDay == cellUtc
                                val isToday = cellUtc == todayUtc
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) {
                                                Modifier.background(m2.primary)
                                            } else if (isToday) {
                                                Modifier.border(1.dp, m2.secondary, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .selectable(
                                            selected = selected,
                                            role = Role.RadioButton,
                                            onClick = { onSelectDay(cellUtc) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            selected -> m2.onPrimary
                                            isToday -> m2.secondary
                                            else -> m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                                        },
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
private fun TypedStepM2(
    typed: TypedDate,
    typedDay: Long?,
    onChange: (TypedDate) -> Unit,
) {
    val context = LocalContext.current
    val order = remember(context) { DateFormat.getDateFormatOrder(context) }
    val locale = LocalConfiguration.current.locales[0]
    val m2 = M2MaterialTheme.colors
    val headline = typedDay?.let { formatLongDate(it, locale) } ?: "—"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = headline,
            style = M2MaterialTheme.typography.h5,
            color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
                val fieldLabel = stringResource(
                    when (symbol) {
                        'y' -> R.string.edit_date_year
                        'M' -> R.string.edit_date_month
                        else -> R.string.edit_date_day
                    },
                )
                AppOutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(if (symbol == 'y') 1.5f else 1f),
                    label = { Text(text = fieldLabel) },
                    fluentLabel = fieldLabel,
                    singleLine = true,
                    isError = typedDay == null,
                    // Fluent TextField shows its error line inside the field; report the shared
                    // invalid-date message once on the day field.
                    fluentErrorText = if (symbol == 'd' && typedDay == null) {
                        stringResource(R.string.action_fix_taken_invalid_date)
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (index == order.lastIndex) ImeAction.Done else ImeAction.Next,
                    ),
                )
            }
        }
        if (typedDay == null && LocalThemeStyle.current != ThemeStyle.Fluent) {
            Text(
                text = stringResource(R.string.action_fix_taken_invalid_date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ClockStepM2(
    timeState: TimePickerState,
    setModifiedTime: Boolean,
    onSetModifiedTime: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24 = remember(context) { DateFormat.is24HourFormat(context) }
    val amPm = remember(locale) { DateFormatSymbols.getInstance(locale).amPmStrings }
    val hours = remember(is24) {
        if (is24) (0..23).map { it.toString().padStart(2, '0') } else (1..12).map { it.toString() }
    }
    val minutes = remember { (0..59).map { it.toString().padStart(2, '0') } }
    val hourIndex = if (is24) {
        timeState.hour
    } else {
        val h12 = timeState.hour % 12
        (if (h12 == 0) 12 else h12) - 1
    }
    val minuteIndex = timeState.minute.coerceIn(0, 59)
    val amIndex = if (timeState.hour >= 12) 1 else 0
    val roles = LocalM2Roles.current
    val m2 = M2MaterialTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            M2WheelPicker(
                items = hours,
                selectedIndex = hourIndex,
                onSelected = { index ->
                    if (is24) {
                        timeState.hour = index
                    } else {
                        val h12 = index + 1
                        timeState.hour = (h12 % 12) + if (amIndex == 1) 12 else 0
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(4.dp))
            M2WheelPicker(
                items = minutes,
                selectedIndex = minuteIndex,
                onSelected = { index -> timeState.minute = index },
                modifier = Modifier.weight(1f),
            )
            if (!is24) {
                Spacer(modifier = Modifier.width(4.dp))
                M2WheelPicker(
                    items = amPm.take(2),
                    selectedIndex = amIndex,
                    onSelected = { index ->
                        val h12 = timeState.hour % 12
                        val hour12 = if (h12 == 0) 12 else h12
                        timeState.hour = (hour12 % 12) + if (index == 1) 12 else 0
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(1.dp)
                .background(roles.divider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.action_fix_taken_set_modified),
                style = MaterialTheme.typography.bodyLarge,
                color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                modifier = Modifier.weight(1f),
            )
            AppSwitch(checked = setModifiedTime, onCheckedChange = onSetModifiedTime)
        }
    }
}

private fun utcParts(utcMillis: Long): Triple<Int, Int, Int> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
}

private fun utcDayMillis(year: Int, monthZeroBased: Int, day: Int): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(year, monthZeroBased, day, 0, 0, 0)
    return cal.timeInMillis
}

private fun formatLongDate(utcMillis: Long, locale: Locale): String {
    val pattern = DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd")
    val formatter = SimpleDateFormat(pattern, locale)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(utcMillis))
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
