package com.daymate.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.daymate.app.backup.BackupManager
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.entity.AlarmInstanceEntity
import com.daymate.app.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DayMateDatabaseRobolectricTest {

    private lateinit var db: DayMateDatabase
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, DayMateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupManager(ctx, db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun reminderCrud_softDelete_andAlarmIdempotency() = runTest {
        val now = 1_700_000_000_000L
        db.reminderDao().upsert(
            ReminderEntity(
                id = "rem-1",
                title = "دارو",
                description = "",
                scheduleType = "DAILY",
                triggerAt = now + 3_600_000L,
                intervalValue = null,
                intervalUnit = null,
                repeatRuleId = null,
                startAt = null,
                endAt = null,
                activeDays = null,
                soundId = "default_chime",
                soundEnabled = true,
                vibrationEnabled = true,
                isEnabled = true,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )
        )

        val active = db.reminderDao().observeActive().first()
        assertEquals(1, active.size)

        // Unique index prevents duplicate alarm instances for same reminder + scheduledAt
        val firstInsert = db.alarmInstanceDao().insertIgnore(
            AlarmInstanceEntity("ai-1", "rem-1", now + 3_600_000L, null, "SCHEDULED", 101, now)
        )
        val duplicateInsert = db.alarmInstanceDao().insertIgnore(
            AlarmInstanceEntity("ai-2", "rem-1", now + 3_600_000L, null, "SCHEDULED", 101, now)
        )
        assertTrue(firstInsert != -1L)
        assertEquals(-1L, duplicateInsert)

        // Soft delete hides from active query while keeping tombstone row
        db.reminderDao().softDelete("rem-1", now + 1000L)
        assertEquals(0, db.reminderDao().observeActive().first().size)
        assertEquals(1, db.reminderDao().getAllIncludingDeleted().size)
    }

    @Test
    fun backupExport_excludesAlarmInstances_andRejectsUnsupportedVersion() = runTest {
        val now = 1_700_000_000_000L
        db.reminderDao().upsert(
            ReminderEntity(
                id = "rem-b1",
                title = "جلسه روزانه",
                description = "صبح",
                scheduleType = "ONE_TIME",
                triggerAt = now + 60_000L,
                intervalValue = null,
                intervalUnit = null,
                repeatRuleId = null,
                startAt = null,
                endAt = null,
                activeDays = null,
                soundId = "default_chime",
                soundEnabled = true,
                vibrationEnabled = true,
                isEnabled = true,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )
        )
        val json = backupManager.exportToJson()
        assertTrue(json.contains("جلسه روزانه"))
        assertTrue(!json.contains("alarmInstances"))
        assertTrue(backupManager.parseAndValidate(json).isSuccess)
        assertTrue(backupManager.parseAndValidate("""{"schemaVersion": 99, "exportedAt": 0}""").isFailure)
    }
}
