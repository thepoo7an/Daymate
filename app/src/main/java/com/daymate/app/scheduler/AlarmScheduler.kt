package com.daymate.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daymate.app.core.common.DayMateLogger
import com.daymate.app.core.permissions.PermissionHelper
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.usecase.RecurrenceCalculator
import kotlin.math.abs

data class ScheduleOutcome(
    val scheduledAtMs: Long,
    val requestCode: Int,
    val usedExactAlarm: Boolean
)

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    /**
     * Deterministic request code derived from reminder UUID so re-scheduling replaces
     * the existing PendingIntent without creating duplicate alarms.
     */
    fun requestCodeFor(reminderId: String): Int = abs(reminderId.hashCode()).coerceAtLeast(1)

    fun preAlertRequestCode(appointmentId: String, minutesBefore: Int): Int =
        abs("${appointmentId}_pre_$minutesBefore".hashCode()).coerceAtLeast(1)

    fun scheduleReminder(reminder: Reminder, nowMs: Long = System.currentTimeMillis()): ScheduleOutcome? {
        val nextAt = RecurrenceCalculator.calculateNextOccurrence(reminder, nowMs) ?: run {
            cancelReminder(reminder.id)
            return null
        }
        return scheduleAt(
            reminderId = reminder.id,
            title = reminder.title,
            description = reminder.description,
            soundEnabled = reminder.soundEnabled,
            vibrationEnabled = reminder.vibrationEnabled,
            scheduledAtMs = nextAt,
            requestCode = requestCodeFor(reminder.id),
            isSnooze = false
        )
    }

    fun scheduleSnooze(
        reminderId: String,
        title: String,
        description: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        snoozeMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduleOutcome? {
        val targetMs = RecurrenceCalculator.calculateSnoozeTime(nowMs, snoozeMinutes)
        val snoozeCode = abs("${reminderId}_snooze".hashCode()).coerceAtLeast(1)
        return scheduleAt(
            reminderId = reminderId,
            title = title,
            description = description,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            scheduledAtMs = targetMs,
            requestCode = snoozeCode,
            isSnooze = true
        )
    }

    fun scheduleAppointmentAlert(
        appointmentId: String,
        title: String,
        minutesBefore: Int,
        triggerAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduleOutcome? {
        if (triggerAtMs <= nowMs) return null
        val label = if (minutesBefore <= 0) title else "$title (${minutesBefore} دقیقه مانده)"
        return scheduleAt(
            reminderId = "appt_$appointmentId",
            title = label,
            description = "یادآوری قرار ملاقات",
            soundEnabled = true,
            vibrationEnabled = true,
            scheduledAtMs = triggerAtMs,
            requestCode = preAlertRequestCode(appointmentId, minutesBefore),
            isSnooze = false
        )
    }

    private fun scheduleAt(
        reminderId: String,
        title: String,
        description: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        scheduledAtMs: Long,
        requestCode: Int,
        isSnooze: Boolean
    ): ScheduleOutcome? {
        val am = alarmManager ?: return null
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAtMs)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_DESCRIPTION, description)
            putExtra(EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(EXTRA_VIBRATION_ENABLED, vibrationEnabled)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = PermissionHelper.hasExactAlarmPermission(context)
        val usedExact = try {
            if (canExact) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                }
                true
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                }
                false
            }
        } catch (se: SecurityException) {
            DayMateLogger.warn("Scheduler", "exact_alarm_denied_fallback", throwable = se)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
            false
        }

        DayMateLogger.info(
            "Scheduler",
            "alarm_scheduled",
            "exact=$usedExact snooze=$isSnooze req=$requestCode"
        )
        return ScheduleOutcome(scheduledAtMs, requestCode, usedExact)
    }

    fun cancelReminder(reminderId: String) {
        val am = alarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_ALARM }
        listOf(requestCodeFor(reminderId), abs("${reminderId}_snooze".hashCode()).coerceAtLeast(1)).forEach { code ->
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun cancelAppointmentAlerts(appointmentId: String, offsets: List<Int>) {
        val am = alarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_ALARM }
        offsets.forEach { offset ->
            val pi = PendingIntent.getBroadcast(
                context,
                preAlertRequestCode(appointmentId, offset),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.daymate.app.ACTION_TRIGGER_ALARM"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DESCRIPTION = "extra_description"
        const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
        const val EXTRA_VIBRATION_ENABLED = "extra_vibration_enabled"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
