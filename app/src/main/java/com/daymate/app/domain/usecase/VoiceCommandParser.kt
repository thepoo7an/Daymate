package com.daymate.app.domain.usecase

import com.daymate.app.core.common.PersianDigits
import com.daymate.app.domain.model.ScheduleType
import java.util.Calendar
import java.util.TimeZone

sealed interface VoiceIntentResult {
    data class CreateReminder(
        val title: String,
        val triggerAtMs: Long,
        val scheduleType: ScheduleType = ScheduleType.ONE_TIME,
        val intervalValue: Int? = null
    ) : VoiceIntentResult

    data class CreateAppointment(
        val title: String,
        val startAtMs: Long
    ) : VoiceIntentResult

    data object ListTodayReminders : VoiceIntentResult

    data object FindUpcomingAppointment : VoiceIntentResult

    data class RequestDeleteReminder(val queryTitle: String) : VoiceIntentResult

    data class Ambiguous(val rawText: String, val hintFa: String) : VoiceIntentResult
}

/**
 * Deterministic Persian voice command parser.
 * Never triggers destructive actions automatically: delete commands always return
 * [VoiceIntentResult.RequestDeleteReminder] requiring explicit user confirmation.
 */
object VoiceCommandParser {

    fun parse(
        rawInput: String,
        nowMs: Long = System.currentTimeMillis(),
        timezoneId: String = TimeZone.getDefault().id
    ): VoiceIntentResult {
        val text = PersianDigits.toLatin(rawInput.trim())
            .replace("ي", "ی")
            .replace("ك", "ک")
        if (text.isBlank()) {
            return VoiceIntentResult.Ambiguous(rawInput, "فرمانی دریافت نشد. دوباره تلاش کنید.")
        }

        // 1. Delete command — ALWAYS require confirmation
        if (text.startsWith("حذف") || text.contains("پاک کن") || text.contains("حذف کن")) {
            val cleaned = text
                .replace("یادآوری", "")
                .replace("حذف کن", "")
                .replace("پاک کن", "")
                .replace("حذف", "")
                .trim()
            return if (cleaned.isNotEmpty()) {
                VoiceIntentResult.RequestDeleteReminder(cleaned)
            } else {
                VoiceIntentResult.Ambiguous(rawInput, "نام یادآوری مورد نظر برای حذف مشخص نیست.")
            }
        }

        // 2. List today's reminders
        if ((text.contains("یادآوری") && text.contains("امروز")) ||
            text.contains("لیست یادآوری") ||
            text.contains("برنامه امروز")
        ) {
            return VoiceIntentResult.ListTodayReminders
        }

        // 3. Find upcoming appointment
        if (text.contains("قرار بعدی") ||
            text.contains("قرارهای پیش رو") ||
            text.contains("قرار آینده") ||
            text.contains("جلسه بعدی")
        ) {
            return VoiceIntentResult.FindUpcomingAppointment
        }

        // 4. Create appointment
        if (text.startsWith("قرار") || text.startsWith("جلسه") || text.contains("قرار ملاقات")) {
            val startAt = extractTimeMillis(text, nowMs, timezoneId)
            val title = stripTimePhrases(
                text.replace("قرار ملاقات", "")
                    .replace("ایجاد قرار", "")
                    .replace("ثبت قرار", "")
                    .replace("قرار", "")
            ).ifBlank { "قرار ملاقات جدید" }
            return VoiceIntentResult.CreateAppointment(title = title, startAtMs = startAt)
        }

        // 5. Create reminder (with interval or clock time)
        if (text.startsWith("یادآوری") || text.contains("یادم بنداز") || text.contains("یادآور")) {
            val intervalRegex = Regex("هر\\s+(\\d+)\\s*(دقیقه|ساعت)")
            val intervalMatch = intervalRegex.find(text)
            if (intervalMatch != null) {
                val value = intervalMatch.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val unit = intervalMatch.groupValues[2]
                val isHours = unit.contains("ساعت")
                val scheduleType = if (isHours) ScheduleType.INTERVAL_HOURS else ScheduleType.INTERVAL_MINUTES
                val title = stripTimePhrases(
                    text.replace(intervalMatch.value, "")
                        .replace("یادآوری", "")
                        .replace("یادم بنداز", "")
                        .replace("یادآور", "")
                ).ifBlank { "یادآوری دوره‌ای" }
                val triggerAt = nowMs + value * (if (isHours) 3_600_000L else 60_000L)
                return VoiceIntentResult.CreateReminder(
                    title = title,
                    triggerAtMs = triggerAt,
                    scheduleType = scheduleType,
                    intervalValue = value
                )
            }

            val triggerAt = extractTimeMillis(text, nowMs, timezoneId)
            val title = stripTimePhrases(
                text.replace("یادآوری", "")
                    .replace("یادم بنداز", "")
                    .replace("یادآور", "")
            ).ifBlank { "یادآوری جدید" }
            return VoiceIntentResult.CreateReminder(title = title, triggerAtMs = triggerAt)
        }

        return VoiceIntentResult.Ambiguous(
            rawInput,
            "مثال: «یادآوری مصرف دارو ساعت ۱۸» یا «قرار ملاقات جلسه فردا ساعت ۱۰» یا «یادآوری‌های امروز»."
        )
    }

    private fun extractTimeMillis(text: String, nowMs: Long, timezoneId: String): Long {
        val tz = TimeZone.getTimeZone(timezoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val isTomorrow = text.contains("فردا")
        if (isTomorrow) cal.add(Calendar.DAY_OF_YEAR, 1)

        val timeRegex = Regex("ساعت\\s*(\\d{1,2})(?::(\\d{2}))?")
        val match = timeRegex.find(text)
        if (match != null) {
            val hour = (match.groupValues[1].toIntOrNull() ?: 9).coerceIn(0, 23)
            val minute = (match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0).coerceIn(0, 59)
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (!isTomorrow && cal.timeInMillis <= nowMs) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        val inMinutes = Regex("(\\d+)\\s*دقیقه\\s*دیگر").find(text)
        if (inMinutes != null) {
            val mins = (inMinutes.groupValues[1].toIntOrNull() ?: 15).coerceAtLeast(1)
            return nowMs + mins * 60_000L
        }

        val inHours = Regex("(\\d+)\\s*ساعت\\s*دیگر").find(text)
        if (inHours != null) {
            val hrs = (inHours.groupValues[1].toIntOrNull() ?: 1).coerceAtLeast(1)
            return nowMs + hrs * 3_600_000L
        }

        // Default: next hour
        return nowMs + 3_600_000L
    }

    private fun stripTimePhrases(text: String): String {
        return text
            .replace(Regex("ساعت\\s*\\d{1,2}(?::\\d{2})?"), "")
            .replace(Regex("\\d+\\s*دقیقه\\s*دیگر"), "")
            .replace(Regex("\\d+\\s*ساعت\\s*دیگر"), "")
            .replace("فردا", "")
            .replace("امروز", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
