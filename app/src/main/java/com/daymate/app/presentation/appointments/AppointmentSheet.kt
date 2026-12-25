package com.daymate.app.presentation.appointments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.common.PersianDigits
import com.daymate.app.core.common.UuidGen
import com.daymate.app.core.datetime.JalaliCalendarEngine
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.AppointmentStatus
import com.daymate.app.presentation.components.NumberStepperField
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppointmentEditorSheet(
    existing: Appointment?,
    initialDate: JalaliDate = JalaliDate.today(),
    onDismiss: () -> Unit,
    onSave: (Appointment) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialCal = remember(existing) {
        Calendar.getInstance().apply {
            timeInMillis = existing?.startAt ?: (System.currentTimeMillis() + 3_600_000L)
        }
    }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "") }
    var date by remember(existing, initialDate) {
        mutableStateOf(
            if (existing != null) JalaliDate.fromEpochMillis(existing.startAt, existing.timezoneId)
            else initialDate
        )
    }
    var startHour by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var startMinute by remember(existing) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }
    var hasEndTime by remember(existing) { mutableStateOf(existing?.endAt != null) }
    var durationMinutes by remember(existing) {
        mutableIntStateOf(
            if (existing?.endAt != null) {
                ((existing.endAt - existing.startAt) / 60_000L).toInt().coerceIn(15, 480)
            } else 60
        )
    }
    var preAlerts by remember(existing) {
        mutableStateOf(existing?.preAlertMinutes?.toSet() ?: setOf(15))
    }
    var status by remember(existing) { mutableStateOf(existing?.status ?: AppointmentStatus.SCHEDULED) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "افزودن قرار ملاقات" else "ویرایش قرار ملاقات",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (existing != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(existing.id); onDismiss() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف قرار", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حذف")
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("عنوان قرار") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appointment_title_input")
            )

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("محل قرار (اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("توضیحات (اختیاری)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            // Date switcher
            Text("تاریخ قرار (شمسی)", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { date = date.plusDays(-1) }) { Text("روز قبل") }
                Text(
                    text = "${date.weekdayName()}، ${date.formatLong()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { date = date.plusDays(1) }) { Text("روز بعد") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NumberStepperField("ساعت", startHour, 0, 23, { startHour = it })
                NumberStepperField("دقیقه", startMinute, 0, 59, { startMinute = it }, step = 5)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !hasEndTime,
                    onClick = { hasEndTime = false },
                    label = { Text("بدون زمان پایان") }
                )
                FilterChip(
                    selected = hasEndTime,
                    onClick = { hasEndTime = true },
                    label = { Text("مدت: ${PersianDigits.toPersian(durationMinutes)} دقیقه") }
                )
            }
            if (hasEndTime) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90, 120).forEach { dur ->
                        FilterChip(
                            selected = durationMinutes == dur,
                            onClick = { durationMinutes = dur },
                            label = { Text("${PersianDigits.toPersian(dur)} دقیقه") }
                        )
                    }
                }
            }

            Text("هشدارهای پیش از قرار", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 15, 30, 60, 1440).forEach { offset ->
                    val label = if (offset == 1440) "۱ روز قبل" else "${PersianDigits.toPersian(offset)} دقیقه قبل"
                    FilterChip(
                        selected = offset in preAlerts,
                        onClick = {
                            preAlerts = if (offset in preAlerts) preAlerts - offset else preAlerts + offset
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (existing != null) {
                Text("وضعیت", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppointmentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelFa) }
                        )
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMsg = "لطفاً عنوان قرار ملاقات را وارد کنید."
                        return@Button
                    }
                    val tzId = TimeZone.getDefault().id
                    val startMs = JalaliCalendarEngine.toEpochMillis(date, startHour, startMinute, 0, tzId)
                    val endMs = if (hasEndTime) startMs + durationMinutes * 60_000L else null
                    val now = System.currentTimeMillis()
                    onSave(
                        Appointment(
                            id = existing?.id ?: UuidGen.newId(),
                            title = title.trim(),
                            description = description.trim(),
                            location = location.trim(),
                            startAt = startMs,
                            endAt = endMs,
                            timezoneId = tzId,
                            preAlertMinutes = preAlerts.sorted(),
                            status = status,
                            revision = existing?.revision ?: 1,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("appointment_save_button")
            ) {
                Text("ذخیره قرار ملاقات", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
