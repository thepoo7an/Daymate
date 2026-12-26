package com.daymate.app.data.repository

import android.content.Context
import com.daymate.app.core.common.UuidGen
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.local.entity.SyncQueueEntity
import com.daymate.app.data.local.preferences.UserPreferences
import com.daymate.app.data.remote.firebase.DayMateCloudRepository
import com.daymate.app.data.remote.firebase.SyncSummary
import com.daymate.app.data.sync.SyncWorker
import com.daymate.app.domain.model.AlarmStatus
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.AppointmentStatus
import com.daymate.app.domain.model.HistoryAction
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ReminderHistoryItem
import com.daymate.app.domain.model.SyncStatus
import com.daymate.app.domain.usecase.ConflictWinner
import com.daymate.app.domain.usecase.RecurrenceCalculator
import com.daymate.app.domain.usecase.ReminderValidator
import com.daymate.app.domain.usecase.ValidationResult
import com.daymate.app.scheduler.AlarmScheduler
import com.daymate.app.scheduler.RescheduleManager
import com.daymate.app.scheduler.ScheduleMethod
import com.daymate.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.TimeZone

data class SaveReminderResult(
    val reminder: Reminder,
    val scheduledAtMs: Long?,
    val usedExactAlarm: Boolean,
    val scheduleMethod: ScheduleMethod?
)

/**
 * Single offline-first repository coordinating Room persistence, AlarmScheduler,
 * optional cloud sync queue, and Glance widget refresh.
 * Never requires internet connectivity or Firebase authentication for local operations.
 */
class DayMateRepository(
    private val context: Context,
    private val db: DayMateDatabase,
    private val prefs: UserPreferences,
    private val scheduler: AlarmScheduler,
    private val cloudRepo: DayMateCloudRepository
) {

    val appointments: Flow<List<Appointment>> = db.appointmentDao().observeActive()
        .map { list -> list.map { it.toDomain() } }

    val reminders: Flow<List<Reminder>> = db.reminderDao().observeActive()
        .map { list -> list.map { it.toDomain() } }

    val history: Flow<List<ReminderHistoryItem>> = db.reminderHistoryDao().observeRecent()
        .map { list -> list.map { it.toDomain() } }

    val pendingSyncCount: Flow<Int> = db.syncQueueDao().observePendingCount()

    suspend fun saveReminder(reminder: Reminder): Result<SaveReminderResult> {
        val validation = ReminderValidator.validateReminder(reminder)
        if (validation is ValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.messageFa))
        }

        val now = System.currentTimeMillis()
        val existing = db.reminderDao().getById(reminder.id)
        val nextOccurrence = if (reminder.enabled) {
            RecurrenceCalculator.calculateNextOccurrence(reminder, now)
                ?: return Result.failure(
                    IllegalArgumentException(
                        "زمان انتخاب‌شده گذشته است یا در روزهای فعال قرار ندارد؛ لطفاً تاریخ، ساعت یا روزهای فعال را اصلاح کنید."
                    )
                )
        } else null

        val prepared = reminder.copy(
            title = reminder.title.trim(),
            description = reminder.description.trim(),
            triggerAt = nextOccurrence ?: reminder.triggerAt,
            revision = (existing?.revision ?: 0) + 1,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deletedAt = null
        )

        db.reminderDao().upsert(prepared.toEntity())
        scheduler.cancelReminder(prepared.id)
        db.alarmInstanceDao().cancelScheduledForReminder(prepared.id)

        val outcome = if (prepared.enabled && nextOccurrence != null) {
            scheduler.scheduleReminderAt(prepared, nextOccurrence)?.also { scheduled ->
                db.alarmInstanceDao().insertIgnore(
                    AlarmInstanceEntity(
                        id = UuidGen.newId(),
                        reminderId = prepared.id,
                        scheduledAt = scheduled.scheduledAtMs,
                        actualTriggeredAt = null,
                        status = AlarmStatus.SCHEDULED.name,
                        alarmRequestCode = scheduled.requestCode,
                        createdAt = now
                    )
                )
            }
        } else null

        maybeQueueSync("REMINDER", prepared.id, if (existing == null) "CREATE" else "UPDATE")
        WidgetUpdater.refreshAll(context)
        return Result.success(
            SaveReminderResult(
                reminder = prepared,
                scheduledAtMs = outcome?.scheduledAtMs,
                usedExactAlarm = outcome?.usedExactAlarm ?: false,
                scheduleMethod = outcome?.method
            )
        )
    }

    suspend fun toggleReminder(id: String, enabled: Boolean): Result<SaveReminderResult> {
        val entity = db.reminderDao().getById(id)
            ?: return Result.failure(IllegalArgumentException("یادآوری پیدا نشد."))
        val now = System.currentTimeMillis()
        val domain = entity.toDomain().copy(enabled = enabled, updatedAt = now, revision = entity.revision + 1)
        val nextAt = if (enabled) {
            RecurrenceCalculator.calculateNextOccurrence(domain, now)
                ?: return Result.failure(
                    IllegalArgumentException(
                        "این یادآوری در گذشته قرار دارد یا بازه آن تمام شده است. لطفاً آن را ویرایش کنید."
                    )
                )
        } else null

        val updated = domain.copy(triggerAt = nextAt ?: domain.triggerAt)
        db.reminderDao().upsert(updated.toEntity())
        scheduler.cancelReminder(id)
        db.alarmInstanceDao().cancelScheduledForReminder(id)
        val outcome = if (enabled && nextAt != null) {
            scheduler.scheduleReminderAt(updated, nextAt)?.also { scheduled ->
                db.alarmInstanceDao().insertIgnore(
                    AlarmInstanceEntity(
                        id = UuidGen.newId(),
                        reminderId = id,
                        scheduledAt = scheduled.scheduledAtMs,
                        actualTriggeredAt = null,
                        status = AlarmStatus.SCHEDULED.name,
                        alarmRequestCode = scheduled.requestCode,
                        createdAt = now
                    )
                )
            }
        } else null
        maybeQueueSync("REMINDER", id, "UPDATE")
        WidgetUpdater.refreshAll(context)
        return Result.success(
            SaveReminderResult(
                reminder = updated,
                scheduledAtMs = outcome?.scheduledAtMs,
                usedExactAlarm = outcome?.usedExactAlarm ?: false,
                scheduleMethod = outcome?.method
            )
        )
    }

    suspend fun snoozeReminder(id: String, minutes: Int) {
        val entity = db.reminderDao().getById(id) ?: return
        val outcome = scheduler.scheduleSnooze(
            reminderId = entity.id,
            title = entity.title,
            description = entity.description,
            soundEnabled = entity.soundEnabled,
            vibrationEnabled = entity.vibrationEnabled,
            snoozeMinutes = minutes
        ) ?: return
        db.reminderHistoryDao().updateLatestAction(
            reminderId = id,
            ackAt = null,
            actionType = HistoryAction.SNOOZED.name,
            snoozedUntil = outcome.scheduledAtMs
        )
    }

    suspend fun acknowledgeReminder(id: String) {
        val now = System.currentTimeMillis()
        db.reminderHistoryDao().updateLatestAction(
            reminderId = id,
            ackAt = now,
            actionType = HistoryAction.ACKNOWLEDGED.name,
            snoozedUntil = null
        )
    }

    suspend fun deleteReminder(id: String) {
        val now = System.currentTimeMillis()
        scheduler.cancelReminder(id)
        db.alarmInstanceDao().cancelScheduledForReminder(id)
        db.reminderDao().softDelete(id, now)
        maybeQueueSync("REMINDER", id, "DELETE")
        WidgetUpdater.refreshAll(context)
    }

    suspend fun saveAppointment(appointment: Appointment): Result<Appointment> {
        val validation = ReminderValidator.validateAppointment(appointment)
        if (validation is ValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.messageFa))
        }
        val now = System.currentTimeMillis()
        val existing = db.appointmentDao().getById(appointment.id)
        if (existing != null) {
            scheduler.cancelAppointmentAlerts(existing.id, existing.toDomain().preAlertMinutes)
        }

        val prepared = appointment.copy(
            title = appointment.title.trim(),
            description = appointment.description.trim(),
            location = appointment.location.trim(),
            timezoneId = appointment.timezoneId.ifBlank { TimeZone.getDefault().id },
            revision = (existing?.revision ?: 0) + 1,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deletedAt = null
        )

        db.appointmentDao().upsert(prepared.toEntity())
        if (prepared.status == AppointmentStatus.SCHEDULED) {
            prepared.preAlertMinutes.forEach { offset ->
                val triggerAt = prepared.startAt - offset * 60_000L
                if (triggerAt > now) {
                    scheduler.scheduleAppointmentAlert(prepared.id, prepared.title, offset, triggerAt, now)
                }
            }
        }
        maybeQueueSync("APPOINTMENT", prepared.id, if (existing == null) "CREATE" else "UPDATE")
        WidgetUpdater.refreshAll(context)
        return Result.success(prepared)
    }

    suspend fun deleteAppointment(id: String) {
        val existing = db.appointmentDao().getById(id) ?: return
        scheduler.cancelAppointmentAlerts(id, existing.toDomain().preAlertMinutes)
        db.appointmentDao().softDelete(id, System.currentTimeMillis())
        maybeQueueSync("APPOINTMENT", id, "DELETE")
        WidgetUpdater.refreshAll(context)
    }

    private suspend fun maybeQueueSync(entityType: String, entityId: String, operation: String) {
        val p = prefs.current()
        if (!p.accountConnected || !p.cloudSyncEnabled || !p.consentAccepted) return
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                id = UuidGen.newId(),
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payload = "",
                retryCount = 0,
                createdAt = System.currentTimeMillis(),
                lastAttemptAt = null,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        SyncWorker.enqueueOneTime(context)
    }

    /**
     * Full bidirectional optional cloud sync with conflict resolution.
     * Preserves local records and never deletes user data without matching soft-delete revision.
     */
    suspend fun syncNowWithCloud(): Result<SyncSummary> {
        val p = prefs.current()
        if (!p.accountConnected || !p.consentAccepted) {
            return Result.failure(IllegalStateException("ابتدا حساب کاربری را متصل کرده و رضایت همگام‌سازی را تأیید کنید."))
        }
        var uploaded = 0
        var downloaded = 0

        val localReminders = db.reminderDao().getAllIncludingDeleted().associateBy { it.id }
        val localAppts = db.appointmentDao().getAllIncludingDeleted().associateBy { it.id }

        // 1. Download remote state and merge safely
        val remoteReminders = cloudRepo.fetchRemoteReminders().getOrElse { return Result.failure(it) }
        val remoteRemindersMap = remoteReminders.associateBy { it.id }
        for (remote in remoteReminders) {
            val local = localReminders[remote.id]
            val shouldApplyRemote = if (local == null) {
                true
            } else {
                cloudRepo.pickWinnerForReminder(local, remote) == ConflictWinner.REMOTE
            }
            if (shouldApplyRemote) {
                db.reminderDao().upsert(
                    ReminderEntity(
                        id = remote.id,
                        title = remote.title,
                        description = remote.description,
                        scheduleType = remote.scheduleType,
                        triggerAt = remote.triggerAt,
                        intervalValue = remote.intervalValue?.toInt(),
                        intervalUnit = remote.intervalUnit,
                        repeatRuleId = remote.repeatRuleId,
                        startAt = remote.startAt,
                        endAt = remote.endAt,
                        activeDays = remote.activeDays,
                        soundId = remote.soundId,
                        soundEnabled = remote.soundEnabled,
                        vibrationEnabled = remote.vibrationEnabled,
                        isEnabled = remote.enabled,
                        revision = remote.revision.toInt(),
                        createdAt = remote.createdAtMs,
                        updatedAt = remote.updatedAtMs,
                        deletedAt = remote.deletedAtMs
                    )
                )
                downloaded++
            }
        }

        val remoteAppts = cloudRepo.fetchRemoteAppointments().getOrElse { return Result.failure(it) }
        val remoteApptsMap = remoteAppts.associateBy { it.id }
        for (remote in remoteAppts) {
            val local = localAppts[remote.id]
            val shouldApplyRemote = if (local == null) {
                true
            } else {
                cloudRepo.pickWinnerForAppointment(local, remote) == ConflictWinner.REMOTE
            }
            if (shouldApplyRemote) {
                db.appointmentDao().upsert(
                    AppointmentEntity(
                        id = remote.id,
                        title = remote.title,
                        description = remote.description,
                        location = remote.location,
                        startAt = remote.startAt,
                        endAt = remote.endAt,
                        timezoneId = remote.timezoneId,
                        repeatRuleId = remote.repeatRuleId,
                        preAlertMinutes = remote.preAlertMinutes,
                        status = remote.status,
                        revision = remote.revision.toInt(),
                        createdAt = remote.createdAtMs,
                        updatedAt = remote.updatedAtMs,
                        deletedAt = remote.deletedAtMs
                    )
                )
                downloaded++
            }
        }

        // 2. Upload local records that are absent or win conflict resolution
        for (local in localReminders.values) {
            val remote = remoteRemindersMap[local.id]
            if (remote == null || cloudRepo.pickWinnerForReminder(local, remote) == ConflictWinner.LOCAL) {
                cloudRepo.uploadReminder(local).onSuccess { uploaded++ }
            }
        }
        for (local in localAppts.values) {
            val remote = remoteApptsMap[local.id]
            if (remote == null || cloudRepo.pickWinnerForAppointment(local, remote) == ConflictWinner.LOCAL) {
                cloudRepo.uploadAppointment(local).onSuccess { uploaded++ }
            }
        }

        val now = System.currentTimeMillis()
        prefs.setLastSyncAt(now)
        db.syncQueueDao().clearAll()

        if (downloaded > 0) {
            RescheduleManager(context).rescheduleAll("cloud_sync_restore")
            WidgetUpdater.refreshAll(context)
        }

        return Result.success(SyncSummary(uploaded, downloaded, now))
    }
}
