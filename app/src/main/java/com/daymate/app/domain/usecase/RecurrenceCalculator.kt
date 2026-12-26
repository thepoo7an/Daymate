package com.daymate.app.domain.usecase

import com.daymate.app.domain.model.IntervalUnit
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ScheduleType
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure, DST-aware and timezone-aware occurrence calculator.
 * Preserves local wall-clock time for DAILY/WEEKLY/MONTHLY/CUSTOM_WEEKDAYS reminders
 * across DST transitions and timezone changes.
 */
object RecurrenceCalculator {

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L

    /**
     * Converts Java Calendar.DAY_OF_WEEK to Persian week index: 0=Saturday .. 6=Friday.
     */
    fun toPersianWeekday(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.SATURDAY -> 0
        Calendar.SUNDAY -> 1
        Calendar.MONDAY -> 2
        Calendar.TUESDAY -> 3
        Calendar.WEDNESDAY -> 4
        Calendar.THURSDAY -> 5
        Calendar.FRIDAY -> 6
        else -> 0
    }

    /**
     * Calculates the next valid UTC epoch trigger time strictly after [afterEpochMs]
     * (or equal to triggerAt if ONE_TIME and in the future). Returns null if no future
     * occurrence exists (e.g., disabled, past one-time, or past end boundary).
     */
    fun calculateNextOccurrence(
        reminder: Reminder,
        afterEpochMs: Long,
        timezoneId: String = TimeZone.getDefault().id
    ): Long? {
        if (!reminder.enabled || reminder.deletedAt != null) return null
        val endBoundary = reminder.endAt
        if (endBoundary != null && afterEpochMs >= endBoundary) return null

        val tz = TimeZone.getTimeZone(timezoneId)
        val candidate: Long? = when (reminder.scheduleType) {
            ScheduleType.ONE_TIME -> {
                if (reminder.triggerAt > afterEpochMs) reminder.triggerAt else null
            }

            ScheduleType.DAILY -> {
                nextWallClockDaily(reminder.triggerAt, afterEpochMs, reminder.startAt, tz)
            }

            ScheduleType.WEEKLY -> {
                val anchorCal = Calendar.getInstance(tz).apply { timeInMillis = reminder.triggerAt }
                val day = toPersianWeekday(anchorCal.get(Calendar.DAY_OF_WEEK))
                nextCustomWeekdays(reminder.triggerAt, listOf(day), afterEpochMs, reminder.startAt, tz)
            }

            ScheduleType.CUSTOM_WEEKDAYS -> {
                val days = reminder.activeDays.ifEmpty {
                    val anchorCal = Calendar.getInstance(tz).apply { timeInMillis = reminder.triggerAt }
                    listOf(toPersianWeekday(anchorCal.get(Calendar.DAY_OF_WEEK)))
                }
                nextCustomWeekdays(reminder.triggerAt, days, afterEpochMs, reminder.startAt, tz)
            }

            ScheduleType.MONTHLY -> {
                nextWallClockMonthly(reminder.triggerAt, afterEpochMs, reminder.startAt, tz)
            }

            ScheduleType.INTERVAL_MINUTES -> {
                val step = (reminder.intervalValue ?: 15).coerceAtLeast(1) * MINUTE_MS
                nextInterval(reminder.startAt ?: reminder.triggerAt, step, afterEpochMs)
            }

            ScheduleType.INTERVAL_HOURS -> {
                val step = (reminder.intervalValue ?: 1).coerceAtLeast(1) * HOUR_MS
                nextInterval(reminder.startAt ?: reminder.triggerAt, step, afterEpochMs)
            }

            ScheduleType.TIME_WINDOW -> {
                val stepMs = when (reminder.intervalUnit ?: IntervalUnit.MINUTES) {
                    IntervalUnit.MINUTES -> (reminder.intervalValue ?: 30).coerceAtLeast(1) * MINUTE_MS
                    IntervalUnit.HOURS -> (reminder.intervalValue ?: 1).coerceAtLeast(1) * HOUR_MS
                }
                nextInTimeWindow(reminder, stepMs, afterEpochMs, tz)
            }
        }

        if (candidate == null) return null
        if (endBoundary != null && candidate > endBoundary) return null
        return candidate
    }

    fun calculateSnoozeTime(nowEpochMs: Long, snoozeMinutes: Int): Long =
        nowEpochMs + snoozeMinutes.coerceIn(1, 240) * MINUTE_MS

    private fun nextWallClockDaily(
        anchorMs: Long,
        afterEpochMs: Long,
        startAt: Long?,
        tz: TimeZone
    ): Long {
        val effectiveStart = if (startAt == null) afterEpochMs else maxOf(afterEpochMs, startAt - 1L)
        val anchor = Calendar.getInstance(tz).apply { timeInMillis = anchorMs }
        val hour = anchor.get(Calendar.HOUR_OF_DAY)
        val minute = anchor.get(Calendar.MINUTE)
        val second = anchor.get(Calendar.SECOND)

        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = maxOf(effectiveStart, anchorMs - 1L)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }
        while (cal.timeInMillis <= effectiveStart) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            // Re-assert wall clock to remain exact across DST transitions
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, second)
        }
        return cal.timeInMillis
    }

    private fun nextCustomWeekdays(
        anchorMs: Long,
        activeDays: List<Int>,
        afterEpochMs: Long,
        startAt: Long?,
        tz: TimeZone
    ): Long? {
        val validSet = activeDays.filter { it in 0..6 }.toSet()
        if (validSet.isEmpty()) return null
        val effectiveStart = if (startAt == null) afterEpochMs else maxOf(afterEpochMs, startAt - 1L)
        val anchor = Calendar.getInstance(tz).apply { timeInMillis = anchorMs }
        val hour = anchor.get(Calendar.HOUR_OF_DAY)
        val minute = anchor.get(Calendar.MINUTE)
        val second = anchor.get(Calendar.SECOND)

        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = effectiveStart
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }

        for (offset in 0..14) {
            val candidateDay = toPersianWeekday(cal.get(Calendar.DAY_OF_WEEK))
            if (candidateDay in validSet && cal.timeInMillis > effectiveStart) {
                return cal.timeInMillis
            }
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, second)
        }
        return null
    }

    private fun nextWallClockMonthly(
        anchorMs: Long,
        afterEpochMs: Long,
        startAt: Long?,
        tz: TimeZone
    ): Long {
        val effectiveStart = if (startAt == null) afterEpochMs else maxOf(afterEpochMs, startAt - 1L)
        val anchor = Calendar.getInstance(tz).apply { timeInMillis = anchorMs }
        val dayOfMonth = anchor.get(Calendar.DAY_OF_MONTH)
        val hour = anchor.get(Calendar.HOUR_OF_DAY)
        val minute = anchor.get(Calendar.MINUTE)
        val second = anchor.get(Calendar.SECOND)

        val cal = Calendar.getInstance(tz).apply { timeInMillis = effectiveStart }
        var year = cal.get(Calendar.YEAR)
        var month = cal.get(Calendar.MONTH)

        repeat(24) {
            val probe = Calendar.getInstance(tz).apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceAtMost(maxDay))
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, second)
                set(Calendar.MILLISECOND, 0)
            }
            if (probe.timeInMillis > effectiveStart) {
                return probe.timeInMillis
            }
            month += 1
            if (month > 11) {
                month = 0
                year += 1
            }
        }
        return effectiveStart + 30L * 24L * HOUR_MS
    }

    private fun nextInterval(anchorMs: Long, stepMs: Long, afterEpochMs: Long): Long {
        if (anchorMs > afterEpochMs) return anchorMs
        val elapsed = afterEpochMs - anchorMs
        val steps = (elapsed / stepMs) + 1L
        return anchorMs + (steps * stepMs)
    }

    private fun nextInTimeWindow(
        reminder: Reminder,
        stepMs: Long,
        afterEpochMs: Long,
        tz: TimeZone
    ): Long? {
        val start = reminder.startAt ?: reminder.triggerAt
        val end = reminder.endAt ?: return nextInterval(start, stepMs, afterEpochMs)
        if (afterEpochMs >= end) return null

        val candidate = nextInterval(start, stepMs, afterEpochMs)
        if (candidate > end) return null

        val activeSet = reminder.activeDays.filter { it in 0..6 }.toSet()
        if (activeSet.isEmpty()) return candidate

        var current = candidate
        var safetyIterations = 0
        while (current <= end && safetyIterations < 10_000) {
            val cal = Calendar.getInstance(tz).apply { timeInMillis = current }
            val weekday = toPersianWeekday(cal.get(Calendar.DAY_OF_WEEK))
            if (weekday in activeSet) {
                return current
            }
            // Jump to the start of the next local day, then snap forward to the next valid step grid.
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val nextDayStart = cal.timeInMillis
            current = if (nextDayStart > current) {
                nextInterval(start, stepMs, nextDayStart - 1L)
            } else {
                current + stepMs
            }
            safetyIterations++
        }
        return null
    }
}
