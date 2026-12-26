package com.daymate.app

import com.daymate.app.core.datetime.GregorianDate
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ScheduleType
import com.daymate.app.domain.usecase.ConflictResolver
import com.daymate.app.domain.usecase.ConflictWinner
import com.daymate.app.domain.usecase.RecurrenceCalculator
import com.daymate.app.domain.usecase.ReminderValidator
import com.daymate.app.domain.usecase.ValidationResult
import com.daymate.app.domain.usecase.VoiceCommandParser
import com.daymate.app.domain.usecase.VoiceIntentResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayMateUnitTest {

    @Test
    fun jalali_knownDates_andLeapYears() {
        // 1403 is a leap year (Esfand has 30 days)
        assertTrue(JalaliCalendarEngine.isJalaliLeapYear(1403))
        assertEquals(30, JalaliCalendarEngine.jalaliMonthLength(1403, 12))
        // 1404 is not a leap year
        assertFalse(JalaliCalendarEngine.isJalaliLeapYear(1404))
        assertEquals(29, JalaliCalendarEngine.jalaliMonthLength(1404, 12))
        // Nowruz 1404 = 2025-03-21
        assertEquals(GregorianDate(2025, 3, 21), JalaliDate(1404, 1, 1).toGregorian())
        assertEquals(JalaliDate(1404, 1, 1), GregorianDate(2025, 3, 21).toJalali())
        // Round-trip across leap boundary
        val esfand30 = JalaliDate(1403, 12, 30)
        assertEquals(esfand30, esfand30.toGregorian().toJalali())
        assertEquals(JalaliDate(1404, 1, 1), esfand30.plusDays(1))
    }

    @Test
    fun jalali_monthLengths_andWeekdays() {
        for (m in 1..6) assertEquals(31, JalaliCalendarEngine.jalaliMonthLength(1405, m))
        for (m in 7..11) assertEquals(30, JalaliCalendarEngine.jalaliMonthLength(1405, m))
        // 2025-03-21 is Friday -> Persian index 6
        assertEquals(6, JalaliDate(1404, 1, 1).dayOfWeekIndex())
        assertEquals("جمعه", JalaliDate(1404, 1, 1).weekdayName())
    }

    @Test
    fun recurrence_dailyPreservesWallClock_andOneTimeExpires() {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val anchor = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 1, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val daily = Reminder(
            id = "r1",
            title = "دارو",
            scheduleType = ScheduleType.DAILY,
            triggerAt = anchor,
            createdAt = anchor,
            updatedAt = anchor
        )
        val after = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 5, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val next = RecurrenceCalculator.calculateNextOccurrence(daily, after, "Asia/Tehran")
        assertNotNull(next)
        val nextCal = Calendar.getInstance(tz).apply { timeInMillis = next!! }
        assertEquals(6, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCal.get(Calendar.MINUTE))

        val oneTime = daily.copy(scheduleType = ScheduleType.ONE_TIME)
        assertNull(RecurrenceCalculator.calculateNextOccurrence(oneTime, after, "Asia/Tehran"))
    }

    @Test
    fun recurrence_intervalMinutes_andSnooze() {
        val start = 1_700_000_000_000L
        val r = Reminder(
            id = "r2",
            title = "آب",
            scheduleType = ScheduleType.INTERVAL_MINUTES,
            triggerAt = start,
            intervalValue = 15,
            createdAt = start,
            updatedAt = start
        )
        val next = RecurrenceCalculator.calculateNextOccurrence(r, start + 16 * 60_000L)
        assertEquals(start + 30 * 60_000L, next)
        assertEquals(start + 10 * 60_000L, RecurrenceCalculator.calculateSnoozeTime(start, 10))
    }

    @Test
    fun validator_rejectsInvalidInputs() {
        val now = 1_700_000_000_000L
        val badReminder = Reminder(id = "x", title = "   ", triggerAt = now, createdAt = now, updatedAt = now)
        assertTrue(ReminderValidator.validateReminder(badReminder) is ValidationResult.Invalid)

        val badAppt = Appointment(
            id = "a", title = "جلسه", startAt = now, endAt = now - 1000L,
            timezoneId = "Asia/Tehran", createdAt = now, updatedAt = now
        )
        assertTrue(ReminderValidator.validateAppointment(badAppt) is ValidationResult.Invalid)
    }

    @Test
    fun conflictResolver_prefersHigherRevisionThenNewerTimestamp() {
        assertEquals(
            ConflictWinner.REMOTE,
            ConflictResolver.resolve(1, 100L, null, 2, 50L, null)
        )
        assertEquals(
            ConflictWinner.LOCAL,
            ConflictResolver.resolve(2, 100L, null, 1, 999L, null)
        )
        assertEquals(
            ConflictWinner.REMOTE,
            ConflictResolver.resolve(2, 100L, null, 2, 200L, null)
        )
        assertEquals(
            ConflictWinner.LOCAL,
            ConflictResolver.resolve(2, 200L, null, 2, 200L, null)
        )
    }

    @Test
    fun voiceParser_requiresConfirmationForDelete_andParsesCommands() {
        val del = VoiceCommandParser.parse("حذف یادآوری دارو")
        assertTrue(del is VoiceIntentResult.RequestDeleteReminder)
        assertEquals("دارو", (del as VoiceIntentResult.RequestDeleteReminder).queryTitle)

        val list = VoiceCommandParser.parse("یادآوری‌های امروز")
        assertTrue(list is VoiceIntentResult.ListTodayReminders)

        val upcoming = VoiceCommandParser.parse("قرار بعدی")
        assertTrue(upcoming is VoiceIntentResult.FindUpcomingAppointment)

        val interval = VoiceCommandParser.parse("یادآوری آب خوردن هر ۲ ساعت")
        assertTrue(interval is VoiceIntentResult.CreateReminder)
        assertEquals(ScheduleType.INTERVAL_HOURS, (interval as VoiceIntentResult.CreateReminder).scheduleType)
        assertEquals(2, interval.intervalValue)
    }

    @Test
    fun recurrence_timeWindow_includesThursdayFridayAndSkipsExcludedDays() {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        // 2026-06-04 is Thursday (Persian index 5)
        val thursdayStart = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 4, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val saturdayEnd = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 6, 17, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // All 7 days active -> fires right at start on Thursday
        val allDaysWindow = Reminder(
            id = "tw1",
            title = "آب",
            scheduleType = ScheduleType.TIME_WINDOW,
            triggerAt = thursdayStart,
            startAt = thursdayStart,
            endAt = saturdayEnd,
            intervalValue = 1,
            intervalUnit = com.daymate.app.domain.model.IntervalUnit.MINUTES,
            activeDays = listOf(0, 1, 2, 3, 4, 5, 6),
            createdAt = thursdayStart,
            updatedAt = thursdayStart
        )
        assertEquals(
            thursdayStart,
            RecurrenceCalculator.calculateNextOccurrence(allDaysWindow, thursdayStart - 60_000L, "Asia/Tehran")
        )

        // Sat-Wed only with 1-minute interval -> MUST jump cleanly over Thu & Fri (>1000 min) to Saturday 00:00
        val satWedOnly = allDaysWindow.copy(activeDays = listOf(0, 1, 2, 3, 4))
        val jumped = RecurrenceCalculator.calculateNextOccurrence(satWedOnly, thursdayStart - 60_000L, "Asia/Tehran")
        assertNotNull(jumped)
        val jumpedCal = Calendar.getInstance(tz).apply { timeInMillis = jumped!! }
        assertEquals(6, jumpedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, jumpedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, jumpedCal.get(Calendar.MINUTE))

        // Past end boundary returns null
        assertNull(RecurrenceCalculator.calculateNextOccurrence(allDaysWindow, saturdayEnd + 1_000L, "Asia/Tehran"))
    }
}
