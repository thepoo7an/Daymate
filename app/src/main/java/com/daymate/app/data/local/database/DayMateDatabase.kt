package com.daymate.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.daymate.app.data.local.dao.AlarmInstanceDao
import com.daymate.app.data.local.dao.AppSettingDao
import com.daymate.app.data.local.dao.AppointmentDao
import com.daymate.app.data.local.dao.ReminderDao
import com.daymate.app.data.local.dao.ReminderHistoryDao
import com.daymate.app.data.local.dao.RepeatRuleDao
import com.daymate.app.data.local.dao.SyncQueueDao
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.AppSettingEntity
import com.daymate.app.data.local.entity.AppointmentEntity
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.local.entity.ReminderHistoryEntity
import com.daymate.app.data.local.entity.RepeatRuleEntity
import com.daymate.app.data.local.entity.SyncQueueEntity

/**
 * Primary offline-first source of truth for DayMate.
 * Never uses fallbackToDestructiveMigration() in production.
 */
@Database(
    entities = [
        RepeatRuleEntity::class,
        AppointmentEntity::class,
        ReminderEntity::class,
        AlarmInstanceEntity::class,
        ReminderHistoryEntity::class,
        SyncQueueEntity::class,
        AppSettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DayMateDatabase : RoomDatabase() {
    abstract fun repeatRuleDao(): RepeatRuleDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun reminderDao(): ReminderDao
    abstract fun alarmInstanceDao(): AlarmInstanceDao
    abstract fun reminderHistoryDao(): ReminderHistoryDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun appSettingDao(): AppSettingDao

    companion object {
        const val DB_NAME = "daymate.db"

        /** Register explicit schema migrations here as version increments. */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var INSTANCE: DayMateDatabase? = null

        fun getInstance(context: Context): DayMateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DayMateDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
