package com.daymate.app.presentation.voice

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.common.UuidGen
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.permissions.PermissionHelper
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.usecase.VoiceCommandParser
import com.daymate.app.domain.usecase.VoiceIntentResult
import com.daymate.app.voice.PersianVoiceManager
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantSheet(
    reminders: List<Reminder>,
    appointments: List<Appointment>,
    ttsEnabled: Boolean,
    voiceManager: PersianVoiceManager,
    onCreateReminder: (Reminder) -> Unit,
    onCreateAppointment: (Appointment) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("مثال: «یادآوری مصرف دارو ساعت ۱۸» یا «یادآوری‌های امروز»") }
    var pendingDelete by remember { mutableStateOf<Reminder?>(null) }

    fun executeCommand(raw: String) {
        when (val result = VoiceCommandParser.parse(raw)) {
            is VoiceIntentResult.CreateReminder -> {
                val now = System.currentTimeMillis()
                val rem = Reminder(
                    id = UuidGen.newId(),
                    title = result.title,
                    scheduleType = result.scheduleType,
                    triggerAt = result.triggerAtMs,
                    intervalValue = result.intervalValue,
                    createdAt = now,
                    updatedAt = now
                )
                onCreateReminder(rem)
                val msg = "یادآوری «${rem.title}» برای ساعت ${DayMateTimeFormatter.formatTime(rem.triggerAt, true)} ثبت شد."
                statusMessage = msg
                if (ttsEnabled) voiceManager.speak(msg)
            }
            is VoiceIntentResult.CreateAppointment -> {
                val now = System.currentTimeMillis()
                val appt = Appointment(
                    id = UuidGen.newId(),
                    title = result.title,
                    startAt = result.startAtMs,
                    timezoneId = TimeZone.getDefault().id,
                    createdAt = now,
                    updatedAt = now
                )
                onCreateAppointment(appt)
                val msg = "قرار «${appt.title}» ثبت شد."
                statusMessage = msg
                if (ttsEnabled) voiceManager.speak(msg)
            }
            is VoiceIntentResult.ListTodayReminders -> {
                val today = reminders.filter {
                    it.enabled && DayMateTimeFormatter.isSameLocalDay(it.triggerAt, System.currentTimeMillis())
                }
                val msg = if (today.isEmpty()) {
                    "برای امروز یادآوری فعالی ثبت نشده است."
                } else {
                    "یادآوری‌های امروز: " + today.joinToString("، ") { it.title }
                }
                statusMessage = msg
                if (ttsEnabled) voiceManager.speak(msg)
            }
            is VoiceIntentResult.FindUpcomingAppointment -> {
                val now = System.currentTimeMillis()
                val next = appointments.filter { it.startAt >= now }.minByOrNull { it.startAt }
                val msg = if (next == null) {
                    "قرار ملاقات آینده‌ای یافت نشد."
                } else {
                    "قرار بعدی: «${next.title}» در ${DayMateTimeFormatter.formatDateTime(next.startAt, true, true)}"
                }
                statusMessage = msg
                if (ttsEnabled) voiceManager.speak(msg)
            }
            is VoiceIntentResult.RequestDeleteReminder -> {
                val target = reminders.firstOrNull {
                    it.title.contains(result.queryTitle, ignoreCase = true)
                }
                if (target != null) {
                    pendingDelete = target
                    statusMessage = "لطفاً حذف یادآوری «${target.title}» را تأیید کنید."
                } else {
                    statusMessage = "یادآوری با عنوان «${result.queryTitle}» پیدا نشد."
                }
            }
            is VoiceIntentResult.Ambiguous -> {
                statusMessage = result.hintFa
            }
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening(
                onPartial = { commandText = it },
                onResult = {
                    commandText = it
                    executeCommand(it)
                },
                onError = { statusMessage = it },
                onListeningChanged = { isListening = it }
            )
        } else {
            statusMessage = "مجوز میکروفون رد شد. می‌توانید فرمان فارسی را در کادر زیر تایپ کنید."
        }
    }

    DisposableEffect(Unit) {
        onDispose { voiceManager.stopListening() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "دستیار صوتی فارسی",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                label = { Text("متن فرمان فارسی") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_command_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isListening) {
                            voiceManager.stopListening()
                            isListening = false
                        } else if (PermissionHelper.hasAudioPermission(context)) {
                            voiceManager.startListening(
                                onPartial = { commandText = it },
                                onResult = {
                                    commandText = it
                                    executeCommand(it)
                                },
                                onError = { statusMessage = it },
                                onListeningChanged = { isListening = it }
                            )
                        } else {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("voice_mic_button")
                ) {
                    Icon(
                        if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isListening) "توقف شنیدن" else "شروع گفتار")
                }

                OutlinedButton(
                    onClick = { executeCommand(commandText) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("voice_run_button")
                ) {
                    Text("اجرای فرمان")
                }
            }

            OutlinedButton(
                onClick = { voiceManager.speak(statusMessage) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("پخش صوتی پاسخ")
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("تأیید حذف یادآوری") },
            text = { Text("آیا مطمئن هستید که می‌خواهید یادآوری «${target.title}» حذف شود؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReminder(target.id)
                        statusMessage = "یادآوری «${target.title}» حذف شد."
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("بله، حذف شود")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}
