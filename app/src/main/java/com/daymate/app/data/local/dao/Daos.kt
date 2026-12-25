package com.daymate.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.AppSettingEntity
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.local.entity.ReminderHistoryEntity
import com.daymate.app.data.local.entity.RepeatRuleEntity
import com.daymate.app.data.local.entity.SyncQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RepeatRuleDao {
    @Query("SELECT * FROM repeat_rules")
    suspend fun getAll(): List<RepeatRuleEntity>

    @Query("SELECT * FROM repeat_rules WHERE id = :id")
    suspend fun getById(id: String): RepeatRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RepeatRuleEntity)

    @Query("DELETE FROM repeat_rules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments WHERE deletedAt IS NULL ORDER BY startAt ASC")
    fun observeActive(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments WHERE deletedAt IS NULL ORDER BY startAt ASC")
    suspend fun getActiveList(): List<AppointmentEntity>

    @Query("SELECT * FROM appointments")
    suspend fun getAllIncludingDeleted(): List<AppointmentEntity>

    @Query("SELECT * FROM appointments WHERE id = :id")
    suspend fun getById(id: String): AppointmentEntity?

    @Query("SELECT * FROM appointments WHERE deletedAt IS NULL AND startAt BETWEEN :fromMs AND :toMs ORDER BY startAt ASC")
    fun observeInRange(fromMs: Long, toMs: Long): Flow<List<AppointmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(appointment: AppointmentEntity)

    @Update
    suspend fun update(appointment: AppointmentEntity)

    @Query("UPDATE appointments SET deletedAt = :deletedAt, updatedAt = :deletedAt, revision = revision + 1 WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL ORDER BY triggerAt ASC")
    fun observeActive(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL AND isEnabled = 1 ORDER BY triggerAt ASC")
    suspend fun getEnabledList(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL ORDER BY triggerAt ASC")
    suspend fun getActiveList(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllIncludingDeleted(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Query("UPDATE reminders SET isEnabled = :enabled, updatedAt = :updatedAt, revision = revision + 1 WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE reminders SET triggerAt = :triggerAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNextTrigger(id: String, triggerAt: Long, updatedAt: Long)

    @Query("UPDATE reminders SET deletedAt = :deletedAt, isEnabled = 0, updatedAt = :deletedAt, revision = revision + 1 WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)
}

@Dao
interface AlarmInstanceDao {
    @Query("SELECT * FROM alarm_instances WHERE reminderId = :reminderId ORDER BY scheduledAt DESC")
    suspend fun getForReminder(reminderId: String): List<AlarmInstanceEntity>

    @Query("SELECT * FROM alarm_instances WHERE reminderId = :reminderId AND scheduledAt = :scheduledAt LIMIT 1")
    suspend fun findExact(reminderId: String, scheduledAt: Long): AlarmInstanceEntity?

    @Query("SELECT * FROM alarm_instances WHERE status = 'SCHEDULED'")
    suspend fun getScheduled(): List<AlarmInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(instance: AlarmInstanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(instance: AlarmInstanceEntity)

    @Query("UPDATE alarm_instances SET status = :status, actualTriggeredAt = :triggeredAt WHERE reminderId = :reminderId AND scheduledAt = :scheduledAt")
    suspend fun markTriggered(reminderId: String, scheduledAt: Long, status: String, triggeredAt: Long)

    @Query("UPDATE alarm_instances SET status = 'CANCELLED' WHERE reminderId = :reminderId AND status = 'SCHEDULED'")
    suspend fun cancelScheduledForReminder(reminderId: String)

    @Query("DELETE FROM alarm_instances WHERE scheduledAt < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)
}

@Dao
interface ReminderHistoryDao {
    @Query("SELECT * FROM reminder_history ORDER BY actualTriggeredAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<ReminderHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: ReminderHistoryEntity)

    @Query("UPDATE reminder_history SET acknowledgedAt = :ackAt, actionType = :actionType, snoozedUntil = :snoozedUntil WHERE reminderId = :reminderId AND actualTriggeredAt = (SELECT MAX(actualTriggeredAt) FROM reminder_history WHERE reminderId = :reminderId)")
    suspend fun updateLatestAction(
        reminderId: String,
        ackAt: Long?,
        actionType: String,
        snoozedUntil: Long?
    )
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY createdAt ASC LIMIT 100")
    suspend fun getPending(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE syncStatus IN ('PENDING', 'FAILED')")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("UPDATE sync_queue SET syncStatus = :status, retryCount = :retryCount, lastAttemptAt = :attemptAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, retryCount: Int, attemptAt: Long)

    @Query("DELETE FROM sync_queue WHERE syncStatus = 'SYNCED' AND createdAt < :olderThanMs")
    suspend fun pruneSynced(olderThanMs: Long)

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}

@Dao
interface AppSettingDao {
    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettingEntity>

    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    suspend fun getValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: AppSettingEntity)
}
