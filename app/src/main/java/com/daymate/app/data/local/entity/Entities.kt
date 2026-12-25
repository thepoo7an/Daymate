package com.daymate.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "repeat_rules",
    indices = [Index("frequency"), Index("timezoneId")]
)
data class RepeatRuleEntity(
    @PrimaryKey val id: String,
    val frequency: String,
    val interval: Int,
    val weekDays: String?,
    val monthDay: Int?,
    val startAt: Long?,
    val endAt: Long?,
    val timezoneId: String
)

@Entity(
    tableName = "appointments",
    indices = [
        Index("startAt"),
        Index("status"),
        Index("deletedAt"),
        Index("repeatRuleId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = RepeatRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["repeatRuleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class AppointmentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val location: String,
    val startAt: Long,
    val endAt: Long?,
    val timezoneId: String,
    val repeatRuleId: String?,
    val preAlertMinutes: String, // CSV e.g. "15,60"
    val status: String,
    val revision: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

@Entity(
    tableName = "reminders",
    indices = [
        Index("triggerAt"),
        Index("isEnabled"),
        Index("deletedAt"),
        Index("repeatRuleId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = RepeatRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["repeatRuleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val scheduleType: String,
    val triggerAt: Long,
    val intervalValue: Int?,
    val intervalUnit: String?,
    val repeatRuleId: String?,
    val startAt: Long?,
    val endAt: Long?,
    val activeDays: String?, // CSV e.g. "0,2,4"
    val soundId: String,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val isEnabled: Boolean,
    val revision: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

@Entity(
    tableName = "alarm_instances",
    indices = [
        Index("reminderId"),
        Index("scheduledAt"),
        Index("status"),
        Index(value = ["reminderId", "scheduledAt"], unique = true)
    ],
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AlarmInstanceEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val scheduledAt: Long,
    val actualTriggeredAt: Long?,
    val status: String,
    val alarmRequestCode: Int,
    val createdAt: Long
)

@Entity(
    tableName = "reminder_history",
    indices = [
        Index("reminderId"),
        Index("actualTriggeredAt")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReminderHistoryEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val reminderTitle: String,
    val scheduledAt: Long,
    val actualTriggeredAt: Long,
    val acknowledgedAt: Long?,
    val actionType: String,
    val snoozedUntil: Long?
)

@Entity(
    tableName = "sync_queue",
    indices = [
        Index("syncStatus"),
        Index("entityType"),
        Index("createdAt")
    ]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payload: String,
    val retryCount: Int,
    val createdAt: Long,
    val lastAttemptAt: Long?,
    val syncStatus: String
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long
)
