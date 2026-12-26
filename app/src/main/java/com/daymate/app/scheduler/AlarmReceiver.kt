package com.daymate.app.scheduler

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.daymate.app.core.common.DayMateLogger
import com.daymate.app.core.common.UuidGen
import com.daymate.app.core.notifications.NotificationChannels
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.ReminderHistoryEntity
import com.daymate.app.data.repository.toDomain
import com.daymate.app.domain.model.AlarmStatus
import com.daymate.app.domain.model.HistoryAction
import com.daymate.app.domain.model.ScheduleType
import com.daymate.app.domain.usecase.RecurrenceCalculator
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    @SuppressLint("WakelockTimeout")
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_TRIGGER_ALARM) return
        val reminderId = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
        val fallbackTitle = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "یادآوری"
        val fallbackDesc = intent.getStringExtra(AlarmScheduler.EXTRA_DESCRIPTION) ?: ""
        val fallbackSound = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true)
        val fallbackVib = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        // Ensure notification channels exist even if the app process was cold-started by AlarmManager.
        NotificationChannels.createAll(context)

        val pm = context.getSystemService(PowerManager::class.java)
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DayMate:AlarmReceiver")?.apply {
                setReferenceCounted(false)
                acquire(25_000L)
            }
        }.getOrNull()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val isAppointmentAlert = reminderId.startsWith("appt_")

                if (isAppointmentAlert) {
                    startAlertServiceOrFallback(
                        context, reminderId, scheduledAt, fallbackTitle, fallbackDesc, fallbackSound, fallbackVib
                    )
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

                // Schedule next occurrence immediately using the already-computed timestamp
                val domain = entity.toDomain()
                if (!isSnooze) {
                    val referenceMs = maxOf(now, scheduledAt)
                    val nextAt = RecurrenceCalculator.calculateNextOccurrence(domain, referenceMs)
                    if (nextAt != null) {
                        db.reminderDao().updateNextTrigger(reminderId, nextAt, now)
                        val outcome = scheduler.scheduleReminderAt(domain, nextAt)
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
                    } else if (
                        domain.scheduleType == ScheduleType.ONE_TIME ||
                        (domain.endAt != null && referenceMs >= domain.endAt)
                    ) {
                        db.reminderDao().setEnabled(reminderId, false, now)
                    }
                }

                startAlertServiceOrFallback(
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
                // Last-resort audible notification so the user never misses an alert due to DB/service errors.
                postFallbackNotification(
                    context = context,
                    reminderId = reminderId,
                    scheduledAt = scheduledAt,
                    title = fallbackTitle,
                    description = fallbackDesc,
                    soundEnabled = fallbackSound,
                    vibrationEnabled = fallbackVib
                )
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }

    private fun startAlertServiceOrFallback(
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
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            DayMateLogger.error("AlarmReceiver", "fgs_start_blocked_posting_fallback", e)
            postFallbackNotification(
                context = context,
                reminderId = reminderId,
                scheduledAt = scheduledAt,
                title = title,
                description = description,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled
            )
        }
    }

    companion object {
        /**
         * Posts an audible, high-priority notification on CHANNEL_REMINDERS (which has sound
         * and vibration enabled) whenever AlarmPlaybackService cannot start in foreground.
         */
        fun postFallbackNotification(
            context: Context,
            reminderId: String,
            scheduledAt: Long,
            title: String,
            description: String,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean
        ) {
            runCatching {
                NotificationChannels.createAll(context)
                val fullScreenIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                    putExtra(AlarmScheduler.EXTRA_TITLE, title)
                    putExtra(AlarmScheduler.EXTRA_DESCRIPTION, description)
                    putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
                }
                val fullScreenPi = PendingIntent.getActivity(
                    context,
                    901,
                    fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val stopIntent = Intent(context, AlarmPlaybackService::class.java).apply {
                    action = AlarmPlaybackService.ACTION_STOP_ALERT
                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                }
                val stopPi = PendingIntent.getService(
                    context,
                    902,
                    stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val snoozeIntent = Intent(context, AlarmPlaybackService::class.java).apply {
                    action = AlarmPlaybackService.ACTION_SNOOZE_ALERT
                    putExtra(AlarmPlaybackService.EXTRA_SNOOZE_MINUTES, 10)
                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                    putExtra(AlarmScheduler.EXTRA_TITLE, title)
                    putExtra(AlarmScheduler.EXTRA_DESCRIPTION, description)
                    putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, soundEnabled)
                    putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, vibrationEnabled)
                }
                val snoozePi = PendingIntent.getService(
                    context,
                    903,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
                    .setSmallIcon(R.drawable.ic_alarm_notification)
                    .setContentTitle(title)
                    .setContentText(description.ifBlank { "برای توقف یا تعویق لمس کنید" })
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true)
                    .addAction(0, context.getString(R.string.action_stop), stopPi)
                    .addAction(0, context.getString(R.string.action_snooze_10), snoozePi)
                    .build()

                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.notify(AlarmPlaybackService.NOTIFICATION_ID, notification)
            }.onFailure { e ->
                DayMateLogger.error("AlarmReceiver", "fallback_notification_failed", e)
            }
        }
    }
}
