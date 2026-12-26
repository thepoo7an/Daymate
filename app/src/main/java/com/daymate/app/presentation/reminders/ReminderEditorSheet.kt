package com.daymate.app.presentation.reminders

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.daymate.app.core.common.UuidGen
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.core.permissions.PermissionHelper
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
    onDelete: ((String) -> Unit)? = null,
    onPermissionChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val draftId = remember(existing) { existing?.id ?: UuidGen.newId() }
    val initialCal = remember(existing) {
        Calendar.getInstance().apply {
            timeInMillis = existing?.startAt
                ?: existing?.triggerAt
                ?: (System.currentTimeMillis() + 10 * 60_000L)
        }
    }
    val initialEndCal = remember(existing) {
        Calendar.getInstance().apply {
            timeInMillis = existing?.endAt ?: (initialCal.timeInMillis + 4 * 3_600_000L)
        }
    }

    var notificationsGranted by remember { mutableStateOf(PermissionHelper.hasNotificationPermission(context)) }
    var exactAlarmsGranted by remember { mutableStateOf(PermissionHelper.hasExactAlarmPermission(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        onPermissionChanged()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = PermissionHelper.hasNotificationPermission(context)
                exactAlarmsGranted = PermissionHelper.hasExactAlarmPermission(context)
                onPermissionChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var scheduleType by remember(existing) { mutableStateOf(existing?.scheduleType ?: ScheduleType.ONE_TIME) }
    var date by remember(existing) {
        mutableStateOf(
            if (existing != null) JalaliDate.fromEpochMillis(existing.startAt ?: existing.triggerAt) else JalaliDate.today()
        )
    }
    var hour by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }
    var endHour by remember(existing) { mutableIntStateOf(initialEndCal.get(Calendar.HOUR_OF_DAY)) }
    var endMinute by remember(existing) { mutableIntStateOf(initialEndCal.get(Calendar.MINUTE)) }
    var intervalValue by remember(existing) { mutableIntStateOf(existing?.intervalValue ?: 30) }
    var intervalUnit by remember(existing) { mutableStateOf(existing?.intervalUnit ?: IntervalUnit.MINUTES) }
    // Default to ALL 7 days so Thursday and Friday are never silently skipped.
    var activeDays by remember(existing) {
        mutableStateOf(
            existing?.activeDays?.takeIf { it.isNotEmpty() }?.toSet() ?: setOf(0, 1, 2, 3, 4, 5, 6)
        )
    }
    var soundEnabled by remember(existing) { mutableStateOf(existing?.soundEnabled ?: true) }
    var vibrationEnabled by remember(existing) { mutableStateOf(existing?.vibrationEnabled ?: true) }
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val tzId = TimeZone.getDefault().id
    val isOvernightWindow = remember(scheduleType, date, hour, minute, endHour, endMinute) {
        if (scheduleType != ScheduleType.TIME_WINDOW) false
        else {
            val s = JalaliCalendarEngine.toEpochMillis(date, hour, minute, 0, tzId)
            val e = JalaliCalendarEngine.toEpochMillis(date, endHour, endMinute, 0, tzId)
            e <= s
        }
    }

    val candidateReminder = remember(
        draftId, title, description, scheduleType, date, hour, minute, endHour, endMinute,
        intervalValue, intervalUnit, activeDays, soundEnabled, vibrationEnabled, enabled
    ) {
        val startMs = JalaliCalendarEngine.toEpochMillis(date, hour, minute, 0, tzId)
        val rawEndMs = JalaliCalendarEngine.toEpochMillis(date, endHour, endMinute, 0, tzId)
        val endMs = if (rawEndMs <= startMs) {
            JalaliCalendarEngine.toEpochMillis(date.plusDays(1), endHour, endMinute, 0, tzId)
        } else {
            rawEndMs
        }
        val now = System.currentTimeMillis()
        Reminder(
            id = draftId,
            title = title.trim(),
            description = description.trim(),
            scheduleType = scheduleType,
            triggerAt = startMs,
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
            startAt = if (scheduleType == ScheduleType.TIME_WINDOW) startMs else null,
            endAt = if (scheduleType == ScheduleType.TIME_WINDOW) endMs else null,
            activeDays = if (scheduleType == ScheduleType.CUSTOM_WEEKDAYS || scheduleType == ScheduleType.TIME_WINDOW) {
                activeDays.sorted()
            } else emptyList(),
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

            if (!notificationsGranted || !exactAlarmsGranted) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = "هشدار مجوزها",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "برای زنگ‌خوردن مطمئن، مجوزهای زیر لازم است:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.fillMaxWidth().testTag("grant_notifications_inline_btn")
                            ) {
                                Text("فعال‌سازی مجوز اعلان‌ها")
                            }
                        }
                        if (!exactAlarmsGranted) {
                            OutlinedButton(
                                onClick = { PermissionHelper.openExactAlarmSettings(context) },
                                modifier = Modifier.fillMaxWidth().testTag("grant_exact_alarm_inline_btn")
                            ) {
                                Text("فعال‌سازی مجوز زنگ دقیق")
                            }
                        }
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
                            errorMsg = null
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
                    text = "یادآوری دقیقه‌ای در صورت خاموش بودن مجوز «زنگ دقیق» یا فعال بودن محدودیت باتری سامسونگ ممکن است با تأخیر اجرا شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (scheduleType == ScheduleType.TIME_WINDOW) {
                Text("واحد فاصله تکرار در بازه زمانی", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = intervalUnit == IntervalUnit.MINUTES,
                        onClick = {
                            intervalUnit = IntervalUnit.MINUTES
                            intervalValue = intervalValue.coerceIn(1, 180)
                        },
                        label = { Text("دقیقه") },
                        modifier = Modifier.testTag("window_unit_minutes")
                    )
                    FilterChip(
                        selected = intervalUnit == IntervalUnit.HOURS,
                        onClick = {
                            intervalUnit = IntervalUnit.HOURS
                            intervalValue = intervalValue.coerceIn(1, 24)
                        },
                        label = { Text("ساعت") },
                        modifier = Modifier.testTag("window_unit_hours")
                    )
                }
            }

            if (scheduleType == ScheduleType.INTERVAL_MINUTES ||
                scheduleType == ScheduleType.INTERVAL_HOURS ||
                scheduleType == ScheduleType.TIME_WINDOW
            ) {
                val isHours = scheduleType == ScheduleType.INTERVAL_HOURS ||
                    (scheduleType == ScheduleType.TIME_WINDOW && intervalUnit == IntervalUnit.HOURS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    NumberStepperField(
                        label = if (isHours) "فاصله (ساعت)" else "فاصله (دقیقه)",
                        value = intervalValue,
                        min = 1,
                        max = if (isHours) 168 else 180,
                        onValueChange = { intervalValue = it; errorMsg = null }
                    )
                }
            }

            if (scheduleType == ScheduleType.CUSTOM_WEEKDAYS || scheduleType == ScheduleType.TIME_WINDOW) {
                Text("روزهای فعال هفته", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JalaliDate.WEEKDAY_SHORT.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = idx in activeDays,
                            onClick = {
                                activeDays = if (idx in activeDays) activeDays - idx else activeDays + idx
                                errorMsg = null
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
                TextButton(onClick = { date = date.plusDays(-1); errorMsg = null }) { Text("روز قبل") }
                Text(
                    text = "${date.weekdayName()}، ${date.formatLong()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { date = date.plusDays(1); errorMsg = null }) { Text("روز بعد") }
            }

            if (scheduleType == ScheduleType.TIME_WINDOW) {
                Text("زمان شروع بازه", style = MaterialTheme.typography.labelLarge)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NumberStepperField("ساعت", hour, 0, 23, { hour = it; errorMsg = null })
                NumberStepperField("دقیقه", minute, 0, 59, { minute = it; errorMsg = null })
            }

            if (scheduleType == ScheduleType.TIME_WINDOW) {
                Text(
                    text = if (isOvernightWindow) "زمان پایان بازه (روز بعد)" else "زمان پایان بازه",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isOvernightWindow) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    NumberStepperField("ساعت پایان", endHour, 0, 23, { endHour = it; errorMsg = null })
                    NumberStepperField("دقیقه پایان", endMinute, 0, 59, { endMinute = it; errorMsg = null })
                }
            }

            // Explicit scheduling preview or clear blocker error
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (enabled && previewNext == null) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (enabled && previewNext == null) Icons.Filled.Warning else Icons.Filled.AlarmOn,
                        contentDescription = null,
                        tint = if (enabled && previewNext == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = when {
                            !enabled -> "این یادآوری غیرفعال ذخیره خواهد شد."
                            previewNext != null -> "نوبت بعدی زنگ: ${DayMateTimeFormatter.formatDateTime(previewNext, useJalali = true, is24Hour = true)}"
                            else -> "زمان انتخاب‌شده گذشته است یا در روزهای فعال قرار ندارد؛ هیچ هشداری زمان‌بندی نمی‌شود!"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled && previewNext == null) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (existing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("فعال بودن یادآوری", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = enabled, onCheckedChange = { enabled = it; errorMsg = null })
                }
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
                    if ((scheduleType == ScheduleType.CUSTOM_WEEKDAYS || scheduleType == ScheduleType.TIME_WINDOW) && activeDays.isEmpty()) {
                        errorMsg = "لطفاً حداقل یک روز از هفته را انتخاب کنید."
                        return@Button
                    }
                    val currentNext = RecurrenceCalculator.calculateNextOccurrence(candidateReminder, System.currentTimeMillis())
                    if (enabled && currentNext == null) {
                        errorMsg = "زمان انتخاب‌شده گذشته است یا در روزهای فعال قرار ندارد؛ لطفاً ساعت/تاریخ را جلوتر ببرید."
                        return@Button
                    }
                    onPermissionChanged()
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
