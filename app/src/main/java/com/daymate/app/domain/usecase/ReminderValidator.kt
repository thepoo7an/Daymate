package com.daymate.app.domain.usecase

import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ScheduleType

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val messageFa: String) : ValidationResult
}

object ReminderValidator {

    fun validateReminder(reminder: Reminder): ValidationResult {
        val title = reminder.title.trim()
        if (title.isEmpty()) return ValidationResult.Invalid("عنوان یادآوری نمی‌تواند خالی باشد.")
        if (title.length > 160) return ValidationResult.Invalid("عنوان یادآوری حداکثر باید ۱۶۰ کاراکتر باشد.")
        if (reminder.description.length > 1000) return ValidationResult.Invalid("توضیحات حداکثر باید ۱۰۰۰ کاراکتر باشد.")

        if (reminder.startAt != null && reminder.endAt != null && reminder.endAt <= reminder.startAt) {
            return ValidationResult.Invalid("زمان پایان باید بعد از زمان شروع باشد.")
        }

        when (reminder.scheduleType) {
            ScheduleType.CUSTOM_WEEKDAYS -> {
                if (reminder.activeDays.none { it in 0..6 }) {
                    return ValidationResult.Invalid("لطفاً حداقل یک روز از هفته را انتخاب کنید.")
                }
            }
            ScheduleType.INTERVAL_MINUTES -> {
                val value = reminder.intervalValue ?: 0
                if (value < 1 || value > 1440) {
                    return ValidationResult.Invalid("بازه دقیقه‌ای باید بین ۱ تا ۱۴۴۰ دقیقه باشد.")
                }
            }
            ScheduleType.INTERVAL_HOURS -> {
                val value = reminder.intervalValue ?: 0
                if (value < 1 || value > 720) {
                    return ValidationResult.Invalid("بازه ساعتی باید بین ۱ تا ۷۲۰ ساعت باشد.")
                }
            }
            ScheduleType.TIME_WINDOW -> {
                if (reminder.startAt == null || reminder.endAt == null) {
                    return ValidationResult.Invalid("برای بازه زمانی، زمان شروع و پایان الزامی است.")
                }
                if ((reminder.intervalValue ?: 0) < 1) {
                    return ValidationResult.Invalid("فاصله تکرار در بازه زمانی نامعتبر است.")
                }
            }
            else -> Unit
        }
        return ValidationResult.Valid
    }

    fun validateAppointment(appointment: Appointment): ValidationResult {
        val title = appointment.title.trim()
        if (title.isEmpty()) return ValidationResult.Invalid("عنوان قرار ملاقات نمی‌تواند خالی باشد.")
        if (title.length > 160) return ValidationResult.Invalid("عنوان قرار ملاقات حداکثر باید ۱۶۰ کاراکتر باشد.")
        if (appointment.endAt != null && appointment.endAt <= appointment.startAt) {
            return ValidationResult.Invalid("زمان پایان قرار باید بعد از زمان شروع باشد.")
        }
        if (appointment.location.length > 240) {
            return ValidationResult.Invalid("محل قرار حداکثر باید ۲۴۰ کاراکتر باشد.")
        }
        return ValidationResult.Valid
    }
}
