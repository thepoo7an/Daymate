package com.daymate.app.data.repository

import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.local.entity.ReminderHistoryEntity
import com.daymate.app.data.local.entity.RepeatRuleEntity
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.AppointmentStatus
import com.daymate.app.domain.model.HistoryAction
import com.daymate.app.domain.model.IntervalUnit
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ReminderHistoryItem
import com.daymate.app.domain.model.RepeatFrequency
import com.daymate.app.domain.model.RepeatRule
import com.daymate.app.domain.model.ScheduleType

fun AppointmentEntity.toDomain(): Appointment = Appointment(
    id = id,
    title = title,
    description = description,
    location = location,
    startAt = startAt,
    endAt = endAt,
    timezoneId = timezoneId,
    repeatRuleId = repeatRuleId,
    preAlertMinutes = preAlertMinutes.split(",").mapNotNull { it.trim().toIntOrNull() },
    status = enumValues<AppointmentStatus>().firstOrNull { it.name == status } ?: AppointmentStatus.SCHEDULED,
    revision = revision,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun Appointment.toEntity(): AppointmentEntity = AppointmentEntity(
    id = id,
    title = title.trim(),
    description = description.trim(),
    location = location.trim(),
    startAt = startAt,
    endAt = endAt,
    timezoneId = timezoneId,
    repeatRuleId = repeatRuleId,
    preAlertMinutes = preAlertMinutes.distinct().sorted().joinToString(","),
    status = status.name,
    revision = revision,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    title = title,
    description = description,
    scheduleType = enumValues<ScheduleType>().firstOrNull { it.name == scheduleType } ?: ScheduleType.ONE_TIME,
    triggerAt = triggerAt,
    intervalValue = intervalValue,
    intervalUnit = intervalUnit?.let { raw -> enumValues<IntervalUnit>().firstOrNull { it.name == raw } },
    repeatRuleId = repeatRuleId,
    startAt = startAt,
    endAt = endAt,
    activeDays = activeDays.orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() },
    soundId = soundId,
    soundEnabled = soundEnabled,
    vibrationEnabled = vibrationEnabled,
    enabled = isEnabled,
    revision = revision,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    title = title.trim(),
    description = description.trim(),
    scheduleType = scheduleType.name,
    triggerAt = triggerAt,
    intervalValue = intervalValue,
    intervalUnit = intervalUnit?.name,
    repeatRuleId = repeatRuleId,
    startAt = startAt,
    endAt = endAt,
    activeDays = activeDays.distinct().sorted().joinToString(",").ifEmpty { null },
    soundId = soundId,
    soundEnabled = soundEnabled,
    vibrationEnabled = vibrationEnabled,
    isEnabled = enabled,
    revision = revision,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun RepeatRuleEntity.toDomain(): RepeatRule = RepeatRule(
    id = id,
    frequency = enumValues<RepeatFrequency>().firstOrNull { it.name == frequency } ?: RepeatFrequency.DAILY,
    interval = interval,
    weekDays = weekDays.orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() },
    monthDay = monthDay,
    startAt = startAt,
    endAt = endAt,
    timezoneId = timezoneId
)

fun RepeatRule.toEntity(): RepeatRuleEntity = RepeatRuleEntity(
    id = id,
    frequency = frequency.name,
    interval = interval,
    weekDays = weekDays.joinToString(",").ifEmpty { null },
    monthDay = monthDay,
    startAt = startAt,
    endAt = endAt,
    timezoneId = timezoneId
)

fun ReminderHistoryEntity.toDomain(): ReminderHistoryItem = ReminderHistoryItem(
    id = id,
    reminderId = reminderId,
    reminderTitle = reminderTitle,
    scheduledAt = scheduledAt,
    actualTriggeredAt = actualTriggeredAt,
    acknowledgedAt = acknowledgedAt,
    actionType = enumValues<HistoryAction>().firstOrNull { it.name == actionType } ?: HistoryAction.TRIGGERED,
    snoozedUntil = snoozedUntil
)
