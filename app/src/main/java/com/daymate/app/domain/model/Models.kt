package com.daymate.app.domain.model

enum class CalendarType(val labelFa: String) {
    JALALI("شمسی (پیش‌فرض)"),
    GREGORIAN("میلادی")
}

enum class ThemeMode(val labelFa: String) {
    DARK("تیره (پیش‌فرض)"),
    LIGHT("روشن"),
    SYSTEM("مطابق سیستم")
}

enum class FontScalePreset(val labelFa: String, val multiplier: Float) {
    NORMAL("عادی", 1.0f),
    LARGE("بزرگ", 1.12f),
    EXTRA_LARGE("خیلی بزرگ", 1.24f)
}

enum class ScheduleType(val labelFa: String) {
    ONE_TIME("یک‌بار"),
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه"),
    CUSTOM_WEEKDAYS("روزهای انتخابی هفته"),
    INTERVAL_MINUTES("بازه‌ای (دقیقه‌ای)"),
    INTERVAL_HOURS("بازه‌ای (ساعتی)"),
    TIME_WINDOW("در بازه زمانی مشخص")
}

enum class IntervalUnit(val labelFa: String) {
    MINUTES("دقیقه"),
    HOURS("ساعت")
}

enum class RepeatFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM_WEEKDAYS,
    INTERVAL
}

enum class AppointmentStatus(val labelFa: String) {
    SCHEDULED("زمان‌بندی‌شده"),
    COMPLETED("انجام‌شده"),
    CANCELLED("لغو‌شده")
}

enum class AlarmStatus {
    SCHEDULED,
    TRIGGERED,
    ACKNOWLEDGED,
    SNOOZED,
    SKIPPED,
    CANCELLED
}

enum class HistoryAction(val labelFa: String) {
    TRIGGERED("پخش هشدار"),
    ACKNOWLEDGED("تأیید شد"),
    SNOOZED("به تعویق افتاد"),
    MISSED("از دست رفته")
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED,
    CONFLICT
}

data class RepeatRule(
    val id: String,
    val frequency: RepeatFrequency,
    val interval: Int = 1,
    val weekDays: List<Int> = emptyList(), // 0=Sat .. 6=Fri (Persian week convention)
    val monthDay: Int? = null,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val timezoneId: String
)

data class Appointment(
    val id: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startAt: Long,
    val endAt: Long? = null,
    val timezoneId: String,
    val repeatRuleId: String? = null,
    val preAlertMinutes: List<Int> = listOf(15),
    val status: AppointmentStatus = AppointmentStatus.SCHEDULED,
    val revision: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

data class Reminder(
    val id: String,
    val title: String,
    val description: String = "",
    val scheduleType: ScheduleType = ScheduleType.ONE_TIME,
    val triggerAt: Long,
    val intervalValue: Int? = null,
    val intervalUnit: IntervalUnit? = null,
    val repeatRuleId: String? = null,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val activeDays: List<Int> = emptyList(), // 0=Sat .. 6=Fri
    val soundId: String = "default_chime",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val enabled: Boolean = true,
    val revision: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

data class ReminderHistoryItem(
    val id: String,
    val reminderId: String,
    val reminderTitle: String,
    val scheduledAt: Long,
    val actualTriggeredAt: Long,
    val acknowledgedAt: Long? = null,
    val actionType: HistoryAction,
    val snoozedUntil: Long? = null
)

data class UserPrefs(
    val calendarType: CalendarType = CalendarType.JALALI,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val is24HourClock: Boolean = true,
    val fontScalePreset: FontScalePreset = FontScalePreset.LARGE,
    val defaultSoundId: String = "default_chime",
    val vibrationEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val ttsEnabled: Boolean = false,
    val cloudSyncEnabled: Boolean = false,
    val accountConnected: Boolean = false,
    val accountEmail: String = "",
    val consentAccepted: Boolean = false,
    val lastSyncAt: Long = 0L
)

data class SystemHealthStatus(
    val notificationsGranted: Boolean,
    val exactAlarmsGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val fullScreenIntentAllowed: Boolean,
    val recordAudioGranted: Boolean,
    val isSamsungDevice: Boolean
) {
    val allCriticalReady: Boolean
        get() = notificationsGranted && exactAlarmsGranted && batteryUnrestricted
}
