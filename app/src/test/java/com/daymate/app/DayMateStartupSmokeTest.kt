package com.daymate.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daymate.app.data.local.entity.ReminderEntity
import com.daymate.app.data.remote.firebase.DayMateCloudRepository
import com.daymate.app.di.DayMateContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Regression test for the launch crash on a fresh install (v1.0.0):
 * MainViewModel accesses container.repository during construction, which used to
 * eagerly build DayMateCloudRepository and call FirebaseFirestore.getInstance().
 * Without google-services.json there is no default FirebaseApp, so that threw
 * IllegalStateException("Default FirebaseApp is not initialized") and the app
 * crashed before showing any UI. Container/repository construction must be safe
 * in the offline (no Firebase) configuration.
 */
@RunWith(RobolectricTestRunner::class)
class DayMateStartupSmokeTest {

    @Test
    fun containerAndRepository_constructAndEmitWithoutFirebaseConfig() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val container = DayMateContainer(ctx)

        // Previously crashed here with IllegalStateException from FirebaseFirestore.getInstance().
        val repository = container.repository
        assertNotNull(repository)

        // Room database must open and emit the initial (empty) state.
        val appointments = repository.appointments.first()
        assertTrue(appointments.isEmpty())
        val reminders = repository.reminders.first()
        assertTrue(reminders.isEmpty())
    }

    @Test
    fun cloudRepository_isConstructible_andUploadFailsGracefullyWithoutFirebase() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val now = 1_700_000_000_000L

        // Construction itself must not touch Firebase.
        val cloud = DayMateCloudRepository(ctx)

        val result = cloud.uploadReminder(
            ReminderEntity(
                id = "smoke-rem-1",
                title = "آزمایش",
                description = "",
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
        assertTrue(result.isFailure)
    }
}
