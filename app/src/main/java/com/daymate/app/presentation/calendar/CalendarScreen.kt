package com.daymate.app.presentation.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daymate.app.core.common.PersianDigits
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.UserPrefs
import com.daymate.app.presentation.components.EmptyStateCard
import com.daymate.app.presentation.components.SectionHeader

private enum class CalendarViewMode(val labelFa: String) {
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه")
}

@Composable
fun CalendarScreen(
    appointments: List<Appointment>,
    reminders: List<Reminder>,
    prefs: UserPrefs,
    onAddAppointmentForDate: (JalaliDate) -> Unit,
    onAppointmentClick: (Appointment) -> Unit,
    onReminderClick: (Reminder) -> Unit,
    onToggleCalendarType: (CalendarType) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTHLY) }
    var selectedDate by remember { mutableStateOf(JalaliDate.today()) }
    var displayedMonth by remember { mutableStateOf(JalaliDate(selectedDate.year, selectedDate.month, 1)) }

    val apptDates = remember(appointments) {
        appointments.map { JalaliDate.fromEpochMillis(it.startAt, it.timezoneId) }.toSet()
    }
    val reminderDates = remember(reminders) {
        reminders.filter { it.enabled }.map { JalaliDate.fromEpochMillis(it.triggerAt) }.toSet()
    }

    val selectedDayAppointments = remember(appointments, selectedDate) {
        appointments.filter { JalaliDate.fromEpochMillis(it.startAt, it.timezoneId) == selectedDate }
            .sortedBy { it.startAt }
    }
    val selectedDayReminders = remember(reminders, selectedDate) {
        reminders.filter { it.enabled && JalaliDate.fromEpochMillis(it.triggerAt) == selectedDate }
            .sortedBy { it.triggerAt }
    }

    val useJalali = prefs.calendarType == CalendarType.JALALI

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "calendar_toolbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "تقویم",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = useJalali,
                            onClick = { onToggleCalendarType(CalendarType.JALALI) },
                            label = { Text("شمسی") },
                            modifier = Modifier.testTag("calendar_mode_jalali")
                        )
                        FilterChip(
                            selected = !useJalali,
                            onClick = { onToggleCalendarType(CalendarType.GREGORIAN) },
                            label = { Text("میلادی") },
                            modifier = Modifier.testTag("calendar_mode_gregorian")
                        )
                    }
                }
            }

            item(key = "view_mode_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalendarViewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = viewMode == mode,
                            onClick = { viewMode = mode },
                            label = { Text(mode.labelFa) },
                            modifier = Modifier.testTag("calendar_view_${mode.name.lowercase()}")
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            val t = JalaliDate.today()
                            selectedDate = t
                            displayedMonth = JalaliDate(t.year, t.month, 1)
                        }
                    ) {
                        Icon(Icons.Filled.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("امروز")
                    }
                }
            }

            item(key = "calendar_grid") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        // Header navigation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    when (viewMode) {
                                        CalendarViewMode.MONTHLY -> displayedMonth = displayedMonth.plusMonths(-1)
                                        CalendarViewMode.WEEKLY -> selectedDate = selectedDate.plusDays(-7)
                                        CalendarViewMode.DAILY -> selectedDate = selectedDate.plusDays(-1)
                                    }
                                },
                                modifier = Modifier.testTag("calendar_prev_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "قبلی")
                            }

                            val titleText = when (viewMode) {
                                CalendarViewMode.MONTHLY -> if (useJalali) {
                                    "${displayedMonth.monthName()} ${PersianDigits.toPersian(displayedMonth.year)}"
                                } else {
                                    val g = displayedMonth.toGregorian()
                                    "${g.monthName()} ${g.year}"
                                }
                                CalendarViewMode.WEEKLY -> {
                                    val weekStart = selectedDate.plusDays(-selectedDate.dayOfWeekIndex())
                                    val weekEnd = weekStart.plusDays(6)
                                    if (useJalali) {
                                        "${PersianDigits.toPersian(weekStart.day)} تا ${weekEnd.formatLong()}"
                                    } else {
                                        "${weekStart.toGregorian().day} - ${weekEnd.toGregorian().formatLong()}"
                                    }
                                }
                                CalendarViewMode.DAILY -> if (useJalali) {
                                    "${selectedDate.weekdayName()}، ${selectedDate.formatLong()}"
                                } else {
                                    "${selectedDate.weekdayName()}، ${selectedDate.toGregorian().formatLong()}"
                                }
                            }

                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )

                            IconButton(
                                onClick = {
                                    when (viewMode) {
                                        CalendarViewMode.MONTHLY -> displayedMonth = displayedMonth.plusMonths(1)
                                        CalendarViewMode.WEEKLY -> selectedDate = selectedDate.plusDays(7)
                                        CalendarViewMode.DAILY -> selectedDate = selectedDate.plusDays(1)
                                    }
                                },
                                modifier = Modifier.testTag("calendar_next_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "بعدی")
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (viewMode != CalendarViewMode.DAILY) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                JalaliDate.WEEKDAY_SHORT.forEach { dayLabel ->
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        when (viewMode) {
                            CalendarViewMode.MONTHLY -> {
                                val firstDayOffset = displayedMonth.dayOfWeekIndex()
                                val monthLen = JalaliCalendarEngine.jalaliMonthLength(displayedMonth.year, displayedMonth.month)
                                val totalCells = firstDayOffset + monthLen
                                val rows = (totalCells + 6) / 7
                                val today = JalaliDate.today()

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (r in 0 until rows) {
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            for (c in 0 until 7) {
                                                val idx = r * 7 + c
                                                val dayNum = idx - firstDayOffset + 1
                                                if (dayNum in 1..monthLen) {
                                                    val cellDate = JalaliDate(displayedMonth.year, displayedMonth.month, dayNum)
                                                    DayCell(
                                                        label = if (useJalali) PersianDigits.toPersian(dayNum) else cellDate.toGregorian().day.toString(),
                                                        isSelected = cellDate == selectedDate,
                                                        isToday = cellDate == today,
                                                        hasAppt = cellDate in apptDates,
                                                        hasReminder = cellDate in reminderDates,
                                                        onClick = { selectedDate = cellDate },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                } else {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            CalendarViewMode.WEEKLY -> {
                                val weekStart = selectedDate.plusDays(-selectedDate.dayOfWeekIndex())
                                val today = JalaliDate.today()
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (d in 0..6) {
                                        val cellDate = weekStart.plusDays(d)
                                        DayCell(
                                            label = if (useJalali) PersianDigits.toPersian(cellDate.day) else cellDate.toGregorian().day.toString(),
                                            isSelected = cellDate == selectedDate,
                                            isToday = cellDate == today,
                                            hasAppt = cellDate in apptDates,
                                            hasReminder = cellDate in reminderDates,
                                            onClick = { selectedDate = cellDate },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            CalendarViewMode.DAILY -> {
                                Text(
                                    text = if (useJalali) {
                                        "معادل میلادی: ${selectedDate.toGregorian().formatLong()}"
                                    } else {
                                        "معادل شمسی: ${selectedDate.formatLong()}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            item(key = "selected_day_header") {
                SectionHeader(
                    title = if (useJalali) "رویدادهای ${selectedDate.formatLong()}" else "Events on ${selectedDate.toGregorian().formatLong()}",
                    icon = Icons.Filled.Event,
                    trailing = {
                        TextButton(
                            onClick = { onAddAppointmentForDate(selectedDate) },
                            modifier = Modifier.testTag("calendar_add_appt_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("قرار جدید")
                        }
                    }
                )
            }

            if (selectedDayAppointments.isEmpty() && selectedDayReminders.isEmpty()) {
                item(key = "selected_day_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.Event,
                        title = "رویدادی برای این روز ثبت نشده است",
                        subtitle = "برای ثبت قرار ملاقات روی «قرار جدید» بزنید."
                    )
                }
            } else {
                items(selectedDayAppointments, key = { "cal_appt_${it.id}" }) { appt ->
                    Surface(
                        onClick = { onAppointmentClick(appt) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(appt.title, style = MaterialTheme.typography.titleMedium)
                                if (appt.location.isNotBlank()) {
                                    Text(appt.location, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                DayMateTimeFormatter.formatTime(appt.startAt, prefs.is24HourClock, useJalali),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                items(selectedDayReminders, key = { "cal_rem_${it.id}" }) { rem ->
                    Surface(
                        onClick = { onReminderClick(rem) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.title, style = MaterialTheme.typography.titleMedium)
                                Text(rem.scheduleType.labelFa, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                DayMateTimeFormatter.formatTime(rem.triggerAt, prefs.is24HourClock, useJalali),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    label: String,
    isSelected: Boolean,
    isToday: Boolean,
    hasAppt: Boolean,
    hasReminder: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer
        else -> androidx.compose.ui.graphics.Color.Transparent
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
            )
            if (hasAppt || hasReminder) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (hasAppt) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary)
                        )
                    }
                    if (hasReminder) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}
