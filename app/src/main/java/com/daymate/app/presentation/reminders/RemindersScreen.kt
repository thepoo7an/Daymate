package com.daymate.app.presentation.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ReminderHistoryItem
import com.daymate.app.domain.model.ScheduleType
import com.daymate.app.domain.model.UserPrefs
import com.daymate.app.presentation.components.EmptyStateCard

@Composable
fun RemindersScreen(
    reminders: List<Reminder>,
    history: List<ReminderHistoryItem>,
    prefs: UserPrefs,
    onAddReminder: () -> Unit,
    onEditReminder: (Reminder) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onSnoozeReminder: (String, Int) -> Unit,
    onAcknowledgeReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val useJalali = prefs.calendarType == CalendarType.JALALI

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "یادآوری‌ها",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Button(
                    onClick = onAddReminder,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reminders_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("جدید")
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("فعال و زمان‌بندی‌شده (${reminders.size})") },
                    icon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null) },
                    modifier = Modifier.testTag("reminders_tab_active")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("تاریخچه (${history.size})") },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    modifier = Modifier.testTag("reminders_tab_history")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (reminders.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.NotificationsActive,
                                title = "هنوز یادآوری ثبت نشده است",
                                subtitle = "می‌توانید یادآوری یک‌بار، روزانه، هفتگی، ماهانه یا بازه‌ای ایجاد کنید."
                            )
                        }
                    } else {
                        items(reminders, key = { it.id }) { reminder ->
                            ReminderCard(
                                reminder = reminder,
                                prefs = prefs,
                                useJalali = useJalali,
                                onEdit = { onEditReminder(reminder) },
                                onToggle = { onToggleReminder(reminder.id, it) },
                                onSnooze = { onSnoozeReminder(reminder.id, prefs.defaultSnoozeMinutes) },
                                onAcknowledge = { onAcknowledgeReminder(reminder.id) },
                                onDelete = { onDeleteReminder(reminder.id) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (history.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.History,
                                title = "تاریخچه خالی است",
                                subtitle = "پس از به صدا درآمدن یادآوری‌ها، گزارش تأیید یا تعویق اینجا نمایش داده می‌شود."
                            )
                        }
                    } else {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.reminderTitle, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${item.actionType.labelFa} • ${
                                                DayMateTimeFormatter.formatDateTime(item.actualTriggeredAt, useJalali, prefs.is24HourClock)
                                            }",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun ReminderCard(
    reminder: Reminder,
    prefs: UserPrefs,
    useJalali: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSnooze: () -> Unit,
    onAcknowledge: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (reminder.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (reminder.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(reminder.scheduleType.labelFa)
                            if (reminder.scheduleType == ScheduleType.INTERVAL_MINUTES && reminder.intervalValue != null) {
                                append(" (هر ${reminder.intervalValue} دقیقه)")
                            } else if (reminder.scheduleType == ScheduleType.INTERVAL_HOURS && reminder.intervalValue != null) {
                                append(" (هر ${reminder.intervalValue} ساعت)")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = DayMateTimeFormatter.formatDateTime(reminder.triggerAt, useJalali, prefs.is24HourClock),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = onToggle
                )
            }

            if (reminder.scheduleType == ScheduleType.INTERVAL_MINUTES) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "توجه: در حالت صرفه‌جویی باتری و Doze اندروید، اجرای دقیق هر دقیقه تضمین نمی‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onSnooze) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تعویق ${prefs.defaultSnoozeMinutes}د")
                    }
                    TextButton(onClick = onAcknowledge) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تأیید")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف یادآوری",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
