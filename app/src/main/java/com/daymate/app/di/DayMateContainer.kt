package com.daymate.app.di

import android.content.Context
import com.daymate.app.backup.BackupManager
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.preferences.UserPreferences
import com.daymate.app.data.remote.firebase.DayMateCloudRepository
import com.daymate.app.data.repository.DayMateRepository
import com.daymate.app.scheduler.AlarmScheduler
import com.daymate.app.scheduler.RescheduleManager
import com.daymate.app.voice.PersianVoiceManager

/**
 * Manual dependency container for DayMate.
 * Chosen instead of Hilt Gradle plugin to guarantee compatibility with AGP 9.1.1 & Kotlin 2.4.21
 * (documented in DAYMATE_ARCHITECTURE.md & DAYMATE_KNOWN_LIMITATIONS.md).
 */
class DayMateContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: DayMateDatabase by lazy { DayMateDatabase.getInstance(appContext) }
    val userPreferences: UserPreferences by lazy { UserPreferences(appContext) }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(appContext) }
    val rescheduleManager: RescheduleManager by lazy { RescheduleManager(appContext) }
    val cloudRepository: DayMateCloudRepository by lazy { DayMateCloudRepository(appContext) }
    val backupManager: BackupManager by lazy { BackupManager(appContext, database) }
    val voiceManager: PersianVoiceManager by lazy { PersianVoiceManager(appContext) }

    val repository: DayMateRepository by lazy {
        DayMateRepository(
            context = appContext,
            db = database,
            prefs = userPreferences,
            scheduler = alarmScheduler,
            cloudRepo = cloudRepository
        )
    }
}
