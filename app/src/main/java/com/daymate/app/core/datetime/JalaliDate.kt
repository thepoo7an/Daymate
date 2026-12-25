package com.daymate.app.core.datetime

import com.daymate.app.core.common.PersianDigits
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Accurate Jalali (Solar Hijri) calendar date using Kazimierz M. Borkowski's
 * astronomical algorithm (matches standard jalaali-js / Iranian Calendar tables).
 * Fully compatible with Android API 24+.
 */
data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {

    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun monthName(): String = MONTH_NAMES.getOrElse(month - 1) { "" }

    fun toGregorian(): GregorianDate = JalaliCalendarEngine.jalaliToGregorian(year, month, day)

    fun dayOfWeekIndex(): Int {
        // Returns 0 = Saturday .. 6 = Friday (Persian week convention)
        val g = toGregorian()
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(g.year, g.month - 1, g.day, 12, 0, 0)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun weekdayName(): String = WEEKDAY_NAMES[dayOfWeekIndex()]

    fun formatLong(usePersianDigits: Boolean = true): String {
        val d = if (usePersianDigits) PersianDigits.toPersian(day) else day.toString()
        val y = if (usePersianDigits) PersianDigits.toPersian(year) else year.toString()
        return "$d ${monthName()} $y"
    }

    fun formatShort(usePersianDigits: Boolean = true): String {
        val raw = "%04d/%02d/%02d".format(year, month, day)
        return if (usePersianDigits) PersianDigits.toPersian(raw) else raw
    }

    fun plusDays(days: Int): JalaliDate {
        val g = toGregorian()
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(g.year, g.month - 1, g.day, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return JalaliCalendarEngine.gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun plusMonths(delta: Int): JalaliDate {
        var total = (year * 12) + (month - 1) + delta
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        val maxDay = JalaliCalendarEngine.jalaliMonthLength(newYear, newMonth)
        return JalaliDate(newYear, newMonth, day.coerceAtMost(maxDay))
    }

    companion object {
        val MONTH_NAMES = listOf(
            "فروردین", "اردیبهشت", "خرداد",
            "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر",
            "دی", "بهمن", "اسفند"
        )

        val WEEKDAY_NAMES = listOf(
            "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
        )

        val WEEKDAY_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

        fun fromEpochMillis(epochMs: Long, timezoneId: String = TimeZone.getDefault().id): JalaliDate {
            val tz = TimeZone.getTimeZone(timezoneId)
            val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
            return JalaliCalendarEngine.gregorianToJalali(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun today(timezoneId: String = TimeZone.getDefault().id): JalaliDate =
            fromEpochMillis(System.currentTimeMillis(), timezoneId)
    }
}

data class GregorianDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<GregorianDate> {

    override fun compareTo(other: GregorianDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun monthName(): String = MONTH_NAMES_EN.getOrElse(month - 1) { "" }

    fun toJalali(): JalaliDate = JalaliCalendarEngine.gregorianToJalali(year, month, day)

    fun dayOfWeekIndex(): Int = toJalali().dayOfWeekIndex()

    fun weekdayNameFa(): String = JalaliDate.WEEKDAY_NAMES[dayOfWeekIndex()]

    fun formatLong(): String = "$day ${monthName()} $year"

    fun formatShort(): String = "%04d/%02d/%02d".format(year, month, day)

    fun plusDays(days: Int): GregorianDate {
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return GregorianDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    companion object {
        val MONTH_NAMES_EN = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        fun fromEpochMillis(epochMs: Long, timezoneId: String = TimeZone.getDefault().id): GregorianDate {
            val tz = TimeZone.getTimeZone(timezoneId)
            val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
            return GregorianDate(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}

/**
 * Exact Kazimierz M. Borkowski Jalali ↔ Gregorian conversion algorithm.
 * Breaks table matches the Iranian Solar Hijri calendar from 622 CE to 3177 CE.
 */
object JalaliCalendarEngine {

    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
        1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private data class JalCalResult(val leap: Int, val gy: Int, val march: Int)

    private fun jalCal(jy: Int): JalCalResult {
        val bl = BREAKS.size
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        for (i in 1 until bl) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ = leapJ + (jump / 33) * 8 + ((jump % 33) / 4)
            jp = jm
        }
        var n = jy - jp
        leapJ = leapJ + (n / 33) * 8 + ((n % 33 + 3) / 4)
        if ((jump % 33) == 4 && (jump - n) == 4) {
            leapJ += 1
        }
        val leapG = (gy / 4) - (((gy / 100) + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return JalCalResult(leap = leap, gy = gy, march = march)
    }

    fun isJalaliLeapYear(jy: Int): Boolean {
        val r = jalCal(jy)
        return r.leap == 0
    }

    fun jalaliMonthLength(jy: Int, jm: Int): Int {
        return when {
            jm in 1..6 -> 31
            jm in 7..11 -> 30
            jm == 12 -> if (isJalaliLeapYear(jy)) 30 else 29
            else -> throw IllegalArgumentException("Invalid Jalali month: $jm")
        }
    }

    fun isGregorianLeapYear(gy: Int): Boolean =
        (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)

    fun gregorianMonthLength(gy: Int, gm: Int): Int = when (gm) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isGregorianLeapYear(gy)) 29 else 28
        else -> throw IllegalArgumentException("Invalid Gregorian month: $gm")
    }

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = ((gy + (gm - 8) / 6 + 100100) * 1461) / 4 +
            (153 * ((gm + 9) % 12) + 2) / 5 + gd - 34840408
        d = d - (((gy + 100100 + (gm - 8) / 6) / 100) * 3) / 4 + 752
        return d
    }

    private fun d2g(jdn: Int): GregorianDate {
        var j = 4 * jdn + 139361631
        j += (((4 * jdn + 183187720) / 146097) * 3) / 4 * 4 - 3908
        val i = ((j % 1461) / 4) * 5 + 308
        val gd = ((i % 153) / 5) + 1
        val gm = ((i / 153) % 12) + 1
        val gy = (j / 1461) - 100100 + (8 - gm) / 6
        return GregorianDate(gy, gm, gd)
    }

    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - (jm / 7) * (jm - 7) + jd - 1
    }

    private fun d2j(jdn: Int): JalaliDate {
        val gy = d2g(jdn).year
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        val jm: Int
        val jd: Int
        if (k >= 0) {
            if (k <= 185) {
                jm = 1 + k / 31
                jd = (k % 31) + 1
                return JalaliDate(jy, jm, jd)
            } else {
                k -= 186
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        jm = 7 + k / 30
        jd = (k % 30) + 1
        return JalaliDate(jy, jm, jd)
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate = d2j(g2d(gy, gm, gd))

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): GregorianDate = d2g(j2d(jy, jm, jd))

    /**
     * Converts a Jalali wall-clock date+time in the given IANA timezone to UTC epoch ms.
     */
    fun toEpochMillis(
        jalali: JalaliDate,
        hour: Int,
        minute: Int,
        second: Int = 0,
        timezoneId: String = TimeZone.getDefault().id
    ): Long {
        val g = jalali.toGregorian()
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timezoneId)).apply {
            clear()
            set(g.year, g.month - 1, g.day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDayMillis(jalali: JalaliDate, timezoneId: String = TimeZone.getDefault().id): Long =
        toEpochMillis(jalali, 0, 0, 0, timezoneId)

    fun endOfDayMillis(jalali: JalaliDate, timezoneId: String = TimeZone.getDefault().id): Long =
        toEpochMillis(jalali.plusDays(1), 0, 0, 0, timezoneId) - 1L
}

object DayMateTimeFormatter {
    fun formatClockWithSeconds(epochMs: Long, is24Hour: Boolean, timezoneId: String = TimeZone.getDefault().id): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timezoneId)).apply { timeInMillis = epochMs }
        val h = if (is24Hour) {
            cal.get(Calendar.HOUR_OF_DAY)
        } else {
            val raw = cal.get(Calendar.HOUR)
            if (raw == 0) 12 else raw
        }
        val m = cal.get(Calendar.MINUTE)
        val s = cal.get(Calendar.SECOND)
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun formatAmPmFa(epochMs: Long, timezoneId: String = TimeZone.getDefault().id): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timezoneId)).apply { timeInMillis = epochMs }
        return if (cal.get(Calendar.AM_PM) == Calendar.AM) "ق.ظ" else "ب.ظ"
    }

    fun formatTime(
        epochMs: Long,
        is24Hour: Boolean,
        usePersianDigits: Boolean = true,
        timezoneId: String = TimeZone.getDefault().id
    ): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timezoneId)).apply { timeInMillis = epochMs }
        val m = cal.get(Calendar.MINUTE)
        val raw = if (is24Hour) {
            "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), m)
        } else {
            val h = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
            val amPm = if (cal.get(Calendar.AM_PM) == Calendar.AM) "ق.ظ" else "ب.ظ"
            "%02d:%02d %s".format(h, m, amPm)
        }
        return if (usePersianDigits) PersianDigits.toPersian(raw) else raw
    }

    fun formatDateTime(
        epochMs: Long,
        useJalali: Boolean,
        is24Hour: Boolean,
        timezoneId: String = TimeZone.getDefault().id
    ): String {
        val time = formatTime(epochMs, is24Hour, usePersianDigits = useJalali, timezoneId = timezoneId)
        val date = if (useJalali) {
            JalaliDate.fromEpochMillis(epochMs, timezoneId).formatLong(usePersianDigits = true)
        } else {
            GregorianDate.fromEpochMillis(epochMs, timezoneId).formatLong()
        }
        return "$date • $time"
    }

    fun isSameLocalDay(aMs: Long, bMs: Long, timezoneId: String = TimeZone.getDefault().id): Boolean {
        val tz = TimeZone.getTimeZone(timezoneId)
        val ca = Calendar.getInstance(tz).apply { timeInMillis = aMs }
        val cb = Calendar.getInstance(tz).apply { timeInMillis = bMs }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }
}
