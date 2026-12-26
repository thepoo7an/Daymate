package com.daymate.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.datetime.GregorianDate
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.preferences.UserPreferences
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.ThemeMode
import com.example.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class WidgetPalette(val bg: Color, val primary: Color, val text: Color, val muted: Color)

private suspend fun resolvePalette(context: Context): WidgetPalette {
    val prefs = UserPreferences(context).current()
    return if (prefs.themeMode == ThemeMode.LIGHT) {
        WidgetPalette(Color(0xEBF4FCFE), Color(0xFF0891B2), Color(0xFF062029), Color(0xFF3E6573))
    } else {
        WidgetPalette(Color(0xE6061318), Color(0xFF4CE8F8), Color(0xFFF3FCFE), Color(0xFFA7CFD9))
    }
}

class ClockDateWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val prefs = UserPreferences(context).current()
        val palette = resolvePalette(context)
        val timeText = DayMateTimeFormatter.formatTime(now, prefs.is24HourClock, usePersianDigits = false)
        val jalali = JalaliDate.fromEpochMillis(now)
        val dateText = if (prefs.calendarType == CalendarType.JALALI) {
            "${jalali.weekdayName()}، ${jalali.formatLong()}"
        } else {
            val g = GregorianDate.fromEpochMillis(now)
            "${g.weekdayNameFa()}، ${g.formatLong()}"
        }
        val intent = Intent(context, MainActivity::class.java).putExtra("target_tab", "home")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .cornerRadius(18.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity(intent)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = timeText,
                    style = TextStyle(color = ColorProvider(palette.primary), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = dateText,
                    style = TextStyle(color = ColorProvider(palette.text), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

class TodayAppointmentsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val palette = resolvePalette(context)
        val prefs = UserPreferences(context).current()
        val today = JalaliDate.fromEpochMillis(now)
        val start = JalaliCalendarEngine.startOfDayMillis(today)
        val end = JalaliCalendarEngine.endOfDayMillis(today)
        val appts = withContext(Dispatchers.IO) {
            DayMateDatabase.getInstance(context).appointmentDao().getActiveList()
                .filter { it.startAt in start..end && it.status == "SCHEDULED" }
        }
        val first = appts.firstOrNull()
        val subtitle = if (first != null) {
            "${first.title} • ${DayMateTimeFormatter.formatTime(first.startAt, prefs.is24HourClock)}"
        } else {
            "قراری برای امروز ثبت نشده است"
        }
        val intent = Intent(context, MainActivity::class.java).putExtra("target_tab", "calendar")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .cornerRadius(18.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity(intent)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "قرارهای امروز (${appts.size})",
                    style = TextStyle(color = ColorProvider(palette.primary), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(color = ColorProvider(palette.text), fontSize = 14.sp)
                )
            }
        }
    }
}

class NextReminderWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val palette = resolvePalette(context)
        val prefs = UserPreferences(context).current()
        val next = withContext(Dispatchers.IO) {
            DayMateDatabase.getInstance(context).reminderDao().getEnabledList()
                .filter { it.triggerAt >= now - 60_000L }
                .minByOrNull { it.triggerAt }
        }
        val intent = Intent(context, MainActivity::class.java).putExtra("target_tab", "reminders")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .cornerRadius(18.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity(intent)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "یادآوری بعدی",
                    style = TextStyle(color = ColorProvider(palette.primary), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = next?.title ?: "یادآوری فعالی ثبت نشده است",
                    style = TextStyle(color = ColorProvider(palette.text), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                )
                if (next != null) {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = DayMateTimeFormatter.formatDateTime(
                            next.triggerAt,
                            useJalali = prefs.calendarType == CalendarType.JALALI,
                            is24Hour = prefs.is24HourClock
                        ),
                        style = TextStyle(color = ColorProvider(palette.muted), fontSize = 12.sp)
                    )
                }
            }
        }
    }
}

class ClockDateWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockDateWidget()
}

class TodayAppointmentsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayAppointmentsWidget()
}

class NextReminderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextReminderWidget()
}

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching { ClockDateWidget().updateAll(context) }
        runCatching { TodayAppointmentsWidget().updateAll(context) }
        runCatching { NextReminderWidget().updateAll(context) }
    }
}
