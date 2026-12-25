package com.daymate.app.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daymate.app.core.common.PersianDigits
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.datetime.GregorianDate
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.SystemHealthStatus
import com.daymate.app.domain.model.UserPrefs
import com.daymate.app.presentation.components.EmptyStateCard
import com.daymate.app.presentation.components.SectionHeader
import com.daymate.app.presentation.components.StatusPill
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    appointments: List<Appointment>,
    reminders: List<Reminder>,
    prefs: UserPrefs,
    healthStatus: SystemHealthStatus?,
    onAddAppointment: () -> Unit,
    onAddReminder: () -> Unit,
    onOpenVoice: () -> Unit,
    onAppointmentClick: (Appointment) -> Unit,
    onReminderClick: (Reminder) -> Unit,
    onOpenSettingsHealth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { JalaliDate.today() }
    val todayGregorian = remember { GregorianDate.fromEpochMillis(System.currentTimeMillis()) }

    val todayAppointments = remember(appointments, today) {
        appointments.filter {
            DayMateTimeFormatter.isSameLocalDay(it.startAt, System.currentTimeMillis(), it.timezoneId)
        }.sortedBy { it.startAt }
    }

    val upcomingReminders = remember(reminders) {
        reminders.filter { it.enabled }
            .sortedBy { it.triggerAt }
            .take(5)
    }

    val nextSpotlightReminder = remember(upcomingReminders) {
        val now = System.currentTimeMillis()
        upcomingReminders.firstOrNull { it.triggerAt >= now - 60_000L }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1-4. True AMOLED Watch Dial Hero — isolated 1s ticks, zero DB queries
            item(key = "clock_hero") {
                AmoledWatchDialHero(
                    is24Hour = prefs.is24HourClock,
                    calendarType = prefs.calendarType,
                    todayJalali = today,
                    todayGregorian = todayGregorian
                )
            }

            // Smart "Next Up" countdown spotlight card for instant calm clarity
            if (nextSpotlightReminder != null) {
                item(key = "next_spotlight") {
                    NextUpSpotlightCard(
                        reminder = nextSpotlightReminder,
                        prefs = prefs,
                        onClick = { onReminderClick(nextSpotlightReminder) }
                    )
                }
            }

            // Contextual system-health notice only when critical permission is missing
            if (healthStatus != null && !healthStatus.allCriticalReady) {
                item(key = "health_warning") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSettingsHealth)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تنظیم زنگ دقیق و باتری",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "برای اطمینان از به صدا درآمدن هشدارها، مجوزها را بررسی کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                )
                            }
                            TextButton(onClick = onOpenSettingsHealth) {
                                Text("بررسی", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 5. Large comfortable 58dp action buttons (45+ friendly)
            item(key = "primary_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onAddAppointment,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .testTag("home_add_appointment_button"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("قرار جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = onAddReminder,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .testTag("home_add_reminder_button"),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("یادآوری جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        onClick = onOpenVoice,
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("home_voice_command_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "ثبت سریع با صدای فارسی",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 6. Today's appointments
            item(key = "today_appts_header") {
                SectionHeader(
                    title = "قرارهای امروز",
                    icon = Icons.Filled.EventAvailable
                )
            }

            if (todayAppointments.isEmpty()) {
                item(key = "today_appts_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.Event,
                        title = "امروز قرار ملاقاتی ندارید",
                        subtitle = "روز آرامی پیش روست. هر زمان خواستید روی «قرار جدید» بزنید."
                    )
                }
            } else {
                items(todayAppointments, key = { "appt_${it.id}" }) { appt ->
                    HomeAppointmentRow(
                        appointment = appt,
                        is24Hour = prefs.is24HourClock,
                        onClick = { onAppointmentClick(appt) }
                    )
                }
            }

            // 7. Upcoming reminders
            item(key = "upcoming_reminders_header") {
                SectionHeader(
                    title = "یادآوری‌های پیش رو",
                    icon = Icons.Filled.NotificationsActive
                )
            }

            if (upcomingReminders.isEmpty()) {
                item(key = "upcoming_reminders_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = "یادآوری فعالی ثبت نشده است",
                        subtitle = "برای دارو، کارهای روزانه یا قبض‌ها یک یادآوری مطمئن بسازید."
                    )
                }
            } else {
                items(upcomingReminders, key = { "rem_${it.id}" }) { reminder ->
                    HomeReminderRow(
                        reminder = reminder,
                        prefs = prefs,
                        onClick = { onReminderClick(reminder) }
                    )
                }
            }

            // 8. Cloud sync status chip (subtle, clear, trustworthy)
            item(key = "sync_status_footer") {
                val isConnected = prefs.accountConnected && prefs.cloudSyncEnabled
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    StatusPill(
                        label = if (isConnected) {
                            "همگام‌سازی ابری فعال • ${prefs.accountEmail.ifBlank { "متصل" }}"
                        } else {
                            "ذخیره امن محلی و آفلاین"
                        },
                        icon = if (isConnected) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                        tint = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (isConnected) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AmoledWatchDialHero(
    is24Hour: Boolean,
    calendarType: CalendarType,
    todayJalali: JalaliDate,
    todayGregorian: GregorianDate
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            delay(1000L - (current % 1000L))
        }
    }

    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val second = cal.get(Calendar.SECOND)
    val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when (hourOfDay) {
        in 5..11 -> "صبح بخیر"
        in 12..16 -> "روز بخیر"
        in 17..20 -> "عصر بخیر"
        else -> "شب بخیر"
    }

    val clockText = DayMateTimeFormatter.formatClockWithSeconds(nowMs, is24Hour)
    val amPm = if (!is24Hour) DayMateTimeFormatter.formatAmPmFa(nowMs) else null
    val primaryDate = if (calendarType == CalendarType.JALALI) todayJalali.formatLong() else todayGregorian.formatLong()
    val altDate = if (calendarType == CalendarType.JALALI) todayGregorian.formatLong() else todayJalali.formatLong()

    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Subtle warm greeting pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "$greeting • ${todayJalali.weekdayName()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Luxury Swiss Watch Bezel + Sweeping Seconds Arc on pure #000000 AMOLED
            Box(
                modifier = Modifier.size(252.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 8.dp.toPx()

                    // Soft warm radial aura behind dial while keeping outer frame true AMOLED black
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.14f),
                                primaryColor.copy(alpha = 0.03f),
                                bgColor
                            ),
                            center = center,
                            radius = outerRadius
                        ),
                        radius = outerRadius,
                        center = center
                    )

                    // Base ring
                    drawCircle(
                        color = borderColor.copy(alpha = 0.55f),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // 60 watchmaker tick marks (bold every 5s / hour index)
                    for (i in 0 until 60) {
                        val angleRad = ((i * 6.0) - 90.0) * PI / 180.0
                        val isMajor = i % 5 == 0
                        val tickStartR = outerRadius - (if (isMajor) 14.dp.toPx() else 8.dp.toPx())
                        val tickEndR = outerRadius - 3.dp.toPx()
                        val sx = center.x + cos(angleRad).toFloat() * tickStartR
                        val sy = center.y + sin(angleRad).toFloat() * tickStartR
                        val ex = center.x + cos(angleRad).toFloat() * tickEndR
                        val ey = center.y + sin(angleRad).toFloat() * tickEndR
                        drawLine(
                            color = when {
                                i <= second -> primaryColor.copy(alpha = if (isMajor) 0.95f else 0.55f)
                                isMajor -> mutedColor.copy(alpha = 0.45f)
                                else -> borderColor.copy(alpha = 0.45f)
                            },
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = if (isMajor) 2.6.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Glowing sweeping champagne-gold seconds arc
                    val sweepAngle = (second / 60f) * 360f
                    val arcRadius = outerRadius - 1.dp.toPx()
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("live_clock_text")
                        )
                    }
                    if (amPm != null) {
                        Text(
                            text = amPm,
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryColor
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = primaryDate,
                        style = MaterialTheme.typography.titleLarge,
                        color = primaryColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = altDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor
                    )
                }
            }
        }
    }
}

@Composable
private fun NextUpSpotlightCard(
    reminder: Reminder,
    prefs: UserPrefs,
    onClick: () -> Unit
) {
    val diffMinutes = remember(reminder.triggerAt) {
        ((reminder.triggerAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
    }
    val countdownLabel = when {
        diffMinutes == 0L -> "هم‌اکنون"
        diffMinutes < 60L -> "${PersianDigits.toPersian(diffMinutes.toInt())} دقیقه دیگر"
        diffMinutes < 1440L -> "${PersianDigits.toPersian((diffMinutes / 60L).toInt())} ساعت دیگر"
        else -> "${PersianDigits.toPersian((diffMinutes / 1440L).toInt())} روز دیگر"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "یادآوری بعدی • $countdownLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = DayMateTimeFormatter.formatTime(
                    reminder.triggerAt,
                    prefs.is24HourClock,
                    usePersianDigits = prefs.calendarType == CalendarType.JALALI
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun HomeAppointmentRow(
    appointment: Appointment,
    is24Hour: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appointment.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                if (appointment.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = appointment.location,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = DayMateTimeFormatter.formatTime(appointment.startAt, is24Hour),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun HomeReminderRow(
    reminder: Reminder,
    prefs: UserPrefs,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = reminder.scheduleType.labelFa,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = DayMateTimeFormatter.formatTime(
                    reminder.triggerAt,
                    prefs.is24HourClock,
                    usePersianDigits = prefs.calendarType == CalendarType.JALALI
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
