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
import com.example.MainActivity
import kotlin.math.abs

enum class ScheduleMethod {
    ALARM_CLOCK,
    EXACT,
    INEXACT_FALLBACK
}

data class ScheduleOutcome(
    val scheduledAtMs: Long,
    val requestCode: Int,
    val usedExactAlarm: Boolean,
    val method: ScheduleMethod = if (usedExactAlarm) ScheduleMethod.EXACT else ScheduleMethod.INEXACT_FALLBACK
)

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    /**
     * Deterministic request code derived from reminder UUID so re-scheduling replaces
     * the existing PendingIntent without creating duplicate alarms.
     */
    fun requestCodeFor(reminderId: String): Int = abs(reminderId.hashCode()).coerceAtLeast(1)

    fun snoozeRequestCodeFor(reminderId: String): Int =
        abs("${reminderId}_snooze".hashCode()).coerceAtLeast(1)

    fun preAlertRequestCode(appointmentId: String, minutesBefore: Int): Int =
        abs("${appointmentId}_pre_$minutesBefore".hashCode()).coerceAtLeast(1)

    fun scheduleReminder(reminder: Reminder, nowMs: Long = System.currentTimeMillis()): ScheduleOutcome? {
        val nextAt = RecurrenceCalculator.calculateNextOccurrence(reminder, nowMs) ?: run {
            cancelReminder(reminder.id)
            return null
        }
        return scheduleReminderAt(reminder, nextAt)
    }

    /**
     * Schedules a reminder at an already-computed [scheduledAtMs] timestamp to avoid
     * duplicate RecurrenceCalculator calls and time-boundary skew.
     */
    fun scheduleReminderAt(reminder: Reminder, scheduledAtMs: Long): ScheduleOutcome? {
        if (!reminder.enabled || reminder.deletedAt != null) {
            cancelReminder(reminder.id)
            return null
        }
        return scheduleAt(
            reminderId = reminder.id,
            title = reminder.title,
            description = reminder.description,
            soundEnabled = reminder.soundEnabled,
            vibrationEnabled = reminder.vibrationEnabled,
            scheduledAtMs = scheduledAtMs,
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
        return scheduleAt(
            reminderId = reminderId,
            title = title,
            description = description,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            scheduledAtMs = targetMs,
            requestCode = snoozeRequestCodeFor(reminderId),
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

        val showIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "reminders")
        }
        val showPi = PendingIntent.getActivity(
            context,
            requestCode,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = PermissionHelper.hasExactAlarmPermission(context)
        val method: ScheduleMethod = if (canExact) {
            try {
                // setAlarmClock is Android's highest-reliability alarm API: exempt from Doze
                // batching and aggressive Samsung One UI background throttling.
                val info = AlarmManager.AlarmClockInfo(scheduledAtMs, showPi)
                am.setAlarmClock(info, pi)
                ScheduleMethod.ALARM_CLOCK
            } catch (e: Exception) {
                DayMateLogger.warn("Scheduler", "alarm_clock_failed_trying_exact", throwable = e)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                    } else {
                        am.setExact(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
                    }
                    ScheduleMethod.EXACT
                } catch (se: SecurityException) {
                    DayMateLogger.warn("Scheduler", "exact_alarm_denied_fallback", throwable = se)
                    scheduleInexactFallback(am, scheduledAtMs, pi)
                    ScheduleMethod.INEXACT_FALLBACK
                }
            }
        } else {
            DayMateLogger.warn("Scheduler", "exact_permission_missing_inexact_fallback")
            scheduleInexactFallback(am, scheduledAtMs, pi)
            ScheduleMethod.INEXACT_FALLBACK
        }

        val usedExact = method == ScheduleMethod.ALARM_CLOCK || method == ScheduleMethod.EXACT
        DayMateLogger.info(
            "Scheduler",
            "alarm_scheduled",
            "method=${method.name} exact=$usedExact snooze=$isSnooze req=$requestCode at=$scheduledAtMs"
        )
        return ScheduleOutcome(scheduledAtMs, requestCode, usedExact, method)
    }

    private fun scheduleInexactFallback(am: AlarmManager, scheduledAtMs: Long, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
        } else {
            am.set(AlarmManager.RTC_WAKEUP, scheduledAtMs, pi)
        }
    }

    fun cancelReminder(reminderId: String) {
        val am = alarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_ALARM }
        listOf(requestCodeFor(reminderId), snoozeRequestCodeFor(reminderId)).forEach { code ->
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
