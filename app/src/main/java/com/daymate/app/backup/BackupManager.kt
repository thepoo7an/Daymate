package com.daymate.app.backup

import android.content.Context
import androidx.room.withTransaction
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AppSettingEntity
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.local.entity.RepeatRuleEntity
import com.daymate.app.domain.usecase.ConflictResolver
import com.daymate.app.domain.usecase.ConflictWinner
import com.daymate.app.scheduler.RescheduleManager
import com.daymate.app.widget.WidgetUpdater
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local JSON backup & restore.
 * Explicitly excludes transient alarm_instances and sync_queue records.
 */
@JsonClass(generateAdapter = true)
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = "1.0.0",
    val exportedAt: Long,
    val repeatRules: List<BackupRepeatRule> = emptyList(),
    val appointments: List<BackupAppointment> = emptyList(),
    val reminders: List<BackupReminder> = emptyList(),
    val settings: List<BackupSetting> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@JsonClass(generateAdapter = true)
data class BackupRepeatRule(
    val id: String,
    val frequency: String,
    val interval: Int,
    val weekDays: String? = null,
    val monthDay: Int? = null,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val timezoneId: String
)

@JsonClass(generateAdapter = true)
data class BackupAppointment(
    val id: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startAt: Long,
    val endAt: Long? = null,
    val timezoneId: String,
    val repeatRuleId: String? = null,
    val preAlertMinutes: String = "15",
    val status: String = "SCHEDULED",
    val revision: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@JsonClass(generateAdapter = true)
data class BackupReminder(
    val id: String,
    val title: String,
    val description: String = "",
    val scheduleType: String,
    val triggerAt: Long,
    val intervalValue: Int? = null,
    val intervalUnit: String? = null,
    val repeatRuleId: String? = null,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val activeDays: String? = null,
    val soundId: String = "default_chime",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val isEnabled: Boolean = true,
    val revision: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@JsonClass(generateAdapter = true)
data class BackupSetting(
    val key: String,
    val value: String,
    val updatedAt: Long
)

data class RestoreSummary(
    val appointmentsRestored: Int,
    val remindersRestored: Int,
    val skippedDuplicates: Int
)

class BackupManager(
    private val context: Context,
    private val db: DayMateDatabase
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val rules = db.repeatRuleDao().getAll().map {
            BackupRepeatRule(it.id, it.frequency, it.interval, it.weekDays, it.monthDay, it.startAt, it.endAt, it.timezoneId)
        }
        val appts = db.appointmentDao().getAllIncludingDeleted().map {
            BackupAppointment(
                it.id, it.title, it.description, it.location, it.startAt, it.endAt,
                it.timezoneId, it.repeatRuleId, it.preAlertMinutes, it.status,
                it.revision, it.createdAt, it.updatedAt, it.deletedAt
            )
        }
        val reminders = db.reminderDao().getAllIncludingDeleted().map {
            BackupReminder(
                it.id, it.title, it.description, it.scheduleType, it.triggerAt,
                it.intervalValue, it.intervalUnit, it.repeatRuleId, it.startAt, it.endAt,
                it.activeDays, it.soundId, it.soundEnabled, it.vibrationEnabled,
                it.isEnabled, it.revision, it.createdAt, it.updatedAt, it.deletedAt
            )
        }
        val settings = db.appSettingDao().getAll().map {
            BackupSetting(it.key, it.value, it.updatedAt)
        }
        adapter.toJson(
            BackupPayload(
                schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAt = System.currentTimeMillis(),
                repeatRules = rules,
                appointments = appts,
                reminders = reminders,
                settings = settings
            )
        )
    }

    fun parseAndValidate(json: String): Result<BackupPayload> {
        return try {
            val payload = adapter.fromJson(json)
                ?: return Result.failure(IllegalArgumentException("فایل پشتیبان خالی یا نامعتبر است."))
            if (payload.schemaVersion < 1 || payload.schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION) {
                return Result.failure(IllegalArgumentException("نسخه فایل پشتیبان (${payload.schemaVersion}) پشتیبانی نمی‌شود."))
            }
            if (payload.appointments.any { it.id.isBlank() || it.title.isBlank() }) {
                return Result.failure(IllegalArgumentException("ساختار قرارهای ملاقات در فایل پشتیبان ناقص است."))
            }
            if (payload.reminders.any { it.id.isBlank() || it.title.isBlank() }) {
                return Result.failure(IllegalArgumentException("ساختار یادآوری‌ها در فایل پشتیبان ناقص است."))
            }
            Result.success(payload)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("خطا در خواندن فایل JSON: ${e.localizedMessage}"))
        }
    }

    suspend fun importFromJson(json: String): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        val payload = parseAndValidate(json).getOrElse { return@withContext Result.failure(it) }
        var restoredAppts = 0
        var restoredReminders = 0
        var skipped = 0

        try {
            db.withTransaction {
                payload.repeatRules.forEach { r ->
                    db.repeatRuleDao().upsert(
                        RepeatRuleEntity(
                            r.id, r.frequency, r.interval, r.weekDays,
                            r.monthDay, r.startAt, r.endAt, r.timezoneId
                        )
                    )
                }

                payload.appointments.forEach { a ->
                    val existing = db.appointmentDao().getById(a.id)
                    val shouldWrite = existing == null || ConflictResolver.resolve(
                        localRevision = existing.revision,
                        localUpdatedAt = existing.updatedAt,
                        localDeletedAt = existing.deletedAt,
                        remoteRevision = a.revision,
                        remoteUpdatedAt = a.updatedAt,
                        remoteDeletedAt = a.deletedAt
                    ) == ConflictWinner.REMOTE
                    if (shouldWrite) {
                        db.appointmentDao().upsert(
                            AppointmentEntity(
                                a.id, a.title, a.description, a.location, a.startAt, a.endAt,
                                a.timezoneId, a.repeatRuleId, a.preAlertMinutes, a.status,
                                a.revision, a.createdAt, a.updatedAt, a.deletedAt
                            )
                        )
                        restoredAppts++
                    } else {
                        skipped++
                    }
                }

                payload.reminders.forEach { r ->
                    val existing = db.reminderDao().getById(r.id)
                    val shouldWrite = existing == null || ConflictResolver.resolve(
                        localRevision = existing.revision,
                        localUpdatedAt = existing.updatedAt,
                        localDeletedAt = existing.deletedAt,
                        remoteRevision = r.revision,
                        remoteUpdatedAt = r.updatedAt,
                        remoteDeletedAt = r.deletedAt
                    ) == ConflictWinner.REMOTE
                    if (shouldWrite) {
                        db.reminderDao().upsert(
                            ReminderEntity(
                                r.id, r.title, r.description, r.scheduleType, r.triggerAt,
                                r.intervalValue, r.intervalUnit, r.repeatRuleId, r.startAt, r.endAt,
                                r.activeDays, r.soundId, r.soundEnabled, r.vibrationEnabled,
                                r.isEnabled, r.revision, r.createdAt, r.updatedAt, r.deletedAt
                            )
                        )
                        restoredReminders++
                    } else {
                        skipped++
                    }
                }

                payload.settings.forEach { s ->
                    db.appSettingDao().put(AppSettingEntity(s.key, s.value, s.updatedAt))
                }
            }

            RescheduleManager(context).rescheduleAll("backup_restore")
            WidgetUpdater.refreshAll(context)
            Result.success(RestoreSummary(restoredAppts, restoredReminders, skipped))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
