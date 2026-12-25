package com.daymate.app.scheduler

import android.content.Context
import com.daymate.app.core.common.DayMateLogger
import com.daymate.app.core.common.UuidGen
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.repository.toDomain
import com.daymate.app.domain.model.AlarmStatus
import com.daymate.app.domain.model.AppointmentStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Rebuilds all active reminder and upcoming appointment pre-alert schedules
 * from local Room storage without requiring internet connectivity.
 */
class RescheduleManager(private val context: Context) {

    suspend fun rescheduleAll(reason: String) = withContext(Dispatchers.IO) {
        val db = DayMateDatabase.getInstance(context)
        val scheduler = AlarmScheduler(context)
        val now = System.currentTimeMillis()
        var reminderCount = 0
        var apptCount = 0

        val enabledReminders = db.reminderDao().getEnabledList()
        for (entity in enabledReminders) {
            val domain = entity.toDomain()
            scheduler.cancelReminder(domain.id)
            db.alarmInstanceDao().cancelScheduledForReminder(domain.id)
            val outcome = scheduler.scheduleReminder(domain, now)
            if (outcome != null) {
                db.reminderDao().updateNextTrigger(domain.id, outcome.scheduledAtMs, now)
                db.alarmInstanceDao().insertIgnore(
                    AlarmInstanceEntity(
                        id = UuidGen.newId(),
                        reminderId = domain.id,
                        scheduledAt = outcome.scheduledAtMs,
                        actualTriggeredAt = null,
                        status = AlarmStatus.SCHEDULED.name,
                        alarmRequestCode = outcome.requestCode,
                        createdAt = now
                    )
                )
                reminderCount++
            }
        }

        val appointments = db.appointmentDao().getActiveList()
        for (apptEntity in appointments) {
            val appt = apptEntity.toDomain()
            if (appt.status != AppointmentStatus.SCHEDULED) continue
            appt.preAlertMinutes.forEach { offset ->
                val triggerAt = appt.startAt - offset * 60_000L
                if (triggerAt > now) {
                    scheduler.scheduleAppointmentAlert(appt.id, appt.title, offset, triggerAt, now)
                    apptCount++
                }
            }
        }

        // Prune old alarm instances older than 14 days
        db.alarmInstanceDao().pruneOlderThan(now - 14L * 24L * 3_600_000L)
        DayMateLogger.info("Reschedule", "completed", "reason=$reason reminders=$reminderCount appts=$apptCount")
    }
}
