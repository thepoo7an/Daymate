package com.daymate.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.daymate.app.core.common.DayMateLogger
import com.daymate.app.core.common.UuidGen
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.ReminderHistoryEntity
import com.daymate.app.data.repository.toDomain
import com.daymate.app.domain.model.AlarmStatus
import com.daymate.app.domain.model.HistoryAction
import com.daymate.app.domain.usecase.RecurrenceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_TRIGGER_ALARM) return
        val reminderId = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
        val fallbackTitle = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "یادآوری"
        val fallbackDesc = intent.getStringExtra(AlarmScheduler.EXTRA_DESCRIPTION) ?: ""
        val fallbackSound = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true)
        val fallbackVib = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val isAppointmentAlert = reminderId.startsWith("appt_")

                if (isAppointmentAlert) {
                    startAlertService(context, reminderId, scheduledAt, fallbackTitle, fallbackDesc, fallbackSound, fallbackVib)
                    return@launch
                }

                val db = DayMateDatabase.getInstance(context)
                val entity = db.reminderDao().getById(reminderId)
                if (entity == null || entity.deletedAt != null || !entity.isEnabled) {
                    DayMateLogger.info("AlarmReceiver", "skipped_missing_or_disabled")
                    return@launch
                }

                // Idempotent duplicate check using AlarmInstanceEntity
                val existing = db.alarmInstanceDao().findExact(reminderId, scheduledAt)
                if (!isSnooze && existing != null && existing.status != AlarmStatus.SCHEDULED.name) {
                    DayMateLogger.warn("AlarmReceiver", "duplicate_alarm_ignored")
                    return@launch
                }

                val scheduler = AlarmScheduler(context)
                if (existing == null) {
                    db.alarmInstanceDao().insertIgnore(
                        AlarmInstanceEntity(
                            id = UuidGen.newId(),
                            reminderId = reminderId,
                            scheduledAt = scheduledAt,
                            actualTriggeredAt = now,
                            status = AlarmStatus.TRIGGERED.name,
                            alarmRequestCode = scheduler.requestCodeFor(reminderId),
                            createdAt = now
                        )
                    )
                } else {
                    db.alarmInstanceDao().markTriggered(reminderId, scheduledAt, AlarmStatus.TRIGGERED.name, now)
                }

                db.reminderHistoryDao().insert(
                    ReminderHistoryEntity(
                        id = UuidGen.newId(),
                        reminderId = reminderId,
                        reminderTitle = entity.title,
                        scheduledAt = scheduledAt,
                        actualTriggeredAt = now,
                        acknowledgedAt = null,
                        actionType = HistoryAction.TRIGGERED.name,
                        snoozedUntil = null
                    )
                )

                // Schedule next occurrence immediately for recurring reminders
                val domain = entity.toDomain()
                if (!isSnooze) {
                    val nextAt = RecurrenceCalculator.calculateNextOccurrence(domain, maxOf(now, scheduledAt))
                    if (nextAt != null) {
                        db.reminderDao().updateNextTrigger(reminderId, nextAt, now)
                        val outcome = scheduler.scheduleReminder(domain.copy(triggerAt = nextAt), now)
                        if (outcome != null) {
                            db.alarmInstanceDao().insertIgnore(
                                AlarmInstanceEntity(
                                    id = UuidGen.newId(),
                                    reminderId = reminderId,
                                    scheduledAt = outcome.scheduledAtMs,
                                    actualTriggeredAt = null,
                                    status = AlarmStatus.SCHEDULED.name,
                                    alarmRequestCode = outcome.requestCode,
                                    createdAt = now
                                )
                            )
                        }
                    } else if (domain.scheduleType.name == "ONE_TIME") {
                        db.reminderDao().setEnabled(reminderId, false, now)
                    }
                }

                startAlertService(
                    context = context,
                    reminderId = entity.id,
                    scheduledAt = scheduledAt,
                    title = entity.title,
                    description = entity.description,
                    soundEnabled = entity.soundEnabled,
                    vibrationEnabled = entity.vibrationEnabled
                )
            } catch (e: Exception) {
                DayMateLogger.error("AlarmReceiver", "alarm_handling_failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun startAlertService(
        context: Context,
        reminderId: String,
        scheduledAt: Long,
        title: String,
        description: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        val serviceIntent = Intent(context, AlarmPlaybackService::class.java).apply {
            action = AlarmPlaybackService.ACTION_START_ALERT
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_DESCRIPTION, description)
            putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, vibrationEnabled)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
