package com.daymate.app.presentation.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.common.UuidGen
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.domain.model.IntervalUnit
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ScheduleType
import com.daymate.app.domain.usecase.RecurrenceCalculator
import com.daymate.app.presentation.components.NumberStepperField
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorSheet(
    existing: Reminder?,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialCal = remember(existing) {
        Calendar.getInstance().apply {
            timeInMillis = existing?.triggerAt ?: (System.currentTimeMillis() + 10 * 60_000L)
        }
    }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var scheduleType by remember(existing) { mutableStateOf(existing?.scheduleType ?: ScheduleType.ONE_TIME) }
    var date by remember(existing) {
        mutableStateOf(
            if (existing != null) JalaliDate.fromEpochMillis(existing.triggerAt) else JalaliDate.today()
        )
    }
    var hour by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }
    var intervalValue by remember(existing) { mutableIntStateOf(existing?.intervalValue ?: 15) }
    var intervalUnit by remember(existing) { mutableStateOf(existing?.intervalUnit ?: IntervalUnit.MINUTES) }
    var activeDays by remember(existing) { mutableStateOf(existing?.activeDays?.toSet() ?: setOf(0, 1, 2, 3, 4)) }
    var soundEnabled by remember(existing) { mutableStateOf(existing?.soundEnabled ?: true) }
    var vibrationEnabled by remember(existing) { mutableStateOf(existing?.vibrationEnabled ?: true) }
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val tzId = TimeZone.getDefault().id
    val candidateReminder = remember(
        title, description, scheduleType, date, hour, minute, intervalValue, intervalUnit, activeDays, soundEnabled, vibrationEnabled, enabled
    ) {
        val triggerMs = JalaliCalendarEngine.toEpochMillis(date, hour, minute, 0, tzId)
        val now = System.currentTimeMillis()
        Reminder(
            id = existing?.id ?: UuidGen.newId(),
            title = title.trim(),
            description = description.trim(),
            scheduleType = scheduleType,
            triggerAt = triggerMs,
            intervalValue = when (scheduleType) {
                ScheduleType.INTERVAL_MINUTES, ScheduleType.INTERVAL_HOURS, ScheduleType.TIME_WINDOW -> intervalValue
                else -> null
            },
            intervalUnit = when (scheduleType) {
                ScheduleType.INTERVAL_MINUTES -> IntervalUnit.MINUTES
                ScheduleType.INTERVAL_HOURS -> IntervalUnit.HOURS
                ScheduleType.TIME_WINDOW -> intervalUnit
                else -> null
            },
            startAt = if (scheduleType == ScheduleType.TIME_WINDOW) triggerMs else null,
            endAt = if (scheduleType == ScheduleType.TIME_WINDOW) triggerMs + 8 * 3_600_000L else null,
            activeDays = if (scheduleType == ScheduleType.CUSTOM_WEEKDAYS || scheduleType == ScheduleType.TIME_WINDOW) activeDays.sorted() else emptyList(),
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            enabled = enabled,
            revision = existing?.revision ?: 1,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
    }

    val previewNext = remember(candidateReminder) {
        RecurrenceCalculator.calculateNextOccurrence(candidateReminder, System.currentTimeMillis())
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "افزودن یادآوری جدید" else "ویرایش یادآوری",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (existing != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(existing.id); onDismiss() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف یادآوری", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حذف")
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("عنوان یادآوری") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("توضیحات (اختیاری)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Text("نوع تکرار", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScheduleType.entries.forEach { st ->
                    FilterChip(
                        selected = scheduleType == st,
                        onClick = {
                            scheduleType = st
                            if (st == ScheduleType.INTERVAL_HOURS) intervalValue = intervalValue.coerceIn(1, 24)
                            if (st == ScheduleType.INTERVAL_MINUTES) intervalValue = intervalValue.coerceIn(1, 180)
                        },
                        label = { Text(st.labelFa) },
                        modifier = Modifier.testTag("schedule_type_${st.name.lowercase()}")
                    )
                }
            }

            if (scheduleType == ScheduleType.INTERVAL_MINUTES) {
                Text(
                    text = "یادآوری دقیقه‌ای تحت محدودیت Doze و صرفه‌جویی باتری اندروید قرار دارد و دقت دقیقه‌به‌دقیقه در همه وضعیت‌ها تضمین نمی‌شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (scheduleType == ScheduleType.INTERVAL_MINUTES ||
                scheduleType == ScheduleType.INTERVAL_HOURS ||
                scheduleType == ScheduleType.TIME_WINDOW
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    NumberStepperField(
                        label = if (scheduleType == ScheduleType.INTERVAL_HOURS) "فاصله (ساعت)" else "فاصله (دقیقه)",
                        value = intervalValue,
                        min = 1,
                        max = if (scheduleType == ScheduleType.INTERVAL_HOURS) 168 else 180,
                        onValueChange = { intervalValue = it }
                    )
                }
            }

            if (scheduleType == ScheduleType.CUSTOM_WEEKDAYS) {
                Text("روزهای فعال هفته", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JalaliDate.WEEKDAY_SHORT.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = idx in activeDays,
                            onClick = {
                                activeDays = if (idx in activeDays) activeDays - idx else activeDays + idx
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { date = date.plusDays(-1) }) { Text("روز قبل") }
                Text(
                    text = "${date.weekdayName()}، ${date.formatLong()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { date = date.plusDays(1) }) { Text("روز بعد") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NumberStepperField("ساعت", hour, 0, 23, { hour = it })
                NumberStepperField("دقیقه", minute, 0, 59, { minute = it })
            }

            if (previewNext != null) {
                Text(
                    text = "نوبت بعدی: ${DayMateTimeFormatter.formatDateTime(previewNext, useJalali = true, is24Hour = true)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("پخش مداوم صدای زنگ تا تأیید", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = soundEnabled, onCheckedChange = { soundEnabled = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("لرزش هنگام هشدار", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = vibrationEnabled, onCheckedChange = { vibrationEnabled = it })
            }

            if (errorMsg != null) {
                Text(text = errorMsg!!, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMsg = "لطفاً عنوان یادآوری را وارد کنید."
                        return@Button
                    }
                    onSave(candidateReminder)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("reminder_save_button")
            ) {
                Text("ذخیره و زمان‌بندی یادآوری", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
