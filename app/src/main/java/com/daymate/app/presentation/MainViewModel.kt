package com.daymate.app.presentation

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daymate.app.backup.RestoreSummary
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.permissions.PermissionHelper
import com.daymate.app.data.remote.firebase.GoogleAuthHelper
import com.daymate.app.di.DayMateContainer
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ReminderHistoryItem
import com.daymate.app.domain.model.SystemHealthStatus
import com.daymate.app.domain.model.ThemeMode
import com.daymate.app.domain.model.UserPrefs
import com.daymate.app.scheduler.AlarmPlaybackService
import com.daymate.app.scheduler.AlarmScheduler
import com.daymate.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val appointments: List<Appointment> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val history: List<ReminderHistoryItem> = emptyList(),
    val prefs: UserPrefs = UserPrefs(),
    val pendingSyncCount: Int = 0,
    val isSyncing: Boolean = false
)

class MainViewModel(
    private val container: DayMateContainer
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        container.repository.appointments,
        container.repository.reminders,
        container.repository.history,
        container.userPreferences.prefsFlow,
        container.repository.pendingSyncCount,
        _isSyncing
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MainUiState(
            appointments = values[0] as List<Appointment>,
            reminders = values[1] as List<Reminder>,
            history = values[2] as List<ReminderHistoryItem>,
            prefs = values[3] as UserPrefs,
            pendingSyncCount = values[4] as Int,
            isSyncing = values[5] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState()
    )

    private val _healthStatus = MutableStateFlow<SystemHealthStatus?>(null)
    val healthStatus: StateFlow<SystemHealthStatus?> = _healthStatus.asStateFlow()

    fun refreshHealth(context: Context) {
        _healthStatus.value = PermissionHelper.getSystemHealth(context)
    }

    fun saveReminder(reminder: Reminder) {
        viewModelScope.launch {
            val result = container.repository.saveReminder(reminder)
            result.onSuccess { saved ->
                val msg = if (saved.enabled) {
                    val t = DayMateTimeFormatter.formatTime(saved.triggerAt, uiState.value.prefs.is24HourClock)
                    "یادآوری ذخیره و برای ساعت $t زمان‌بندی شد."
                } else {
                    "یادآوری ذخیره شد (غیرفعال)."
                }
                _events.tryEmit(msg)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "خطا در ذخیره یادآوری.")
            }
        }
    }

    fun toggleReminder(id: String, enabled: Boolean) {
        viewModelScope.launch {
            container.repository.toggleReminder(id, enabled)
            _events.tryEmit(if (enabled) "یادآوری فعال شد." else "یادآوری غیرفعال شد.")
        }
    }

    fun snoozeReminder(id: String, minutes: Int) {
        viewModelScope.launch {
            container.repository.snoozeReminder(id, minutes)
            _events.tryEmit("یادآوری به مدت $minutes دقیقه به تعویق افتاد.")
        }
    }

    fun acknowledgeReminder(id: String) {
        viewModelScope.launch {
            container.repository.acknowledgeReminder(id)
            _events.tryEmit("یادآوری تأیید شد.")
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            container.repository.deleteReminder(id)
            _events.tryEmit("یادآوری حذف شد.")
        }
    }

    fun saveAppointment(appointment: Appointment) {
        viewModelScope.launch {
            val result = container.repository.saveAppointment(appointment)
            result.onSuccess {
                _events.tryEmit("قرار ملاقات ذخیره شد.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "خطا در ذخیره قرار ملاقات.")
            }
        }
    }

    fun deleteAppointment(id: String) {
        viewModelScope.launch {
            container.repository.deleteAppointment(id)
            _events.tryEmit("قرار ملاقات حذف شد.")
        }
    }

    fun setCalendarType(type: CalendarType, context: Context) {
        viewModelScope.launch {
            container.userPreferences.setCalendarType(type)
            WidgetUpdater.refreshAll(context)
        }
    }

    fun setThemeMode(mode: ThemeMode, context: Context) {
        viewModelScope.launch {
            container.userPreferences.setThemeMode(mode)
            WidgetUpdater.refreshAll(context)
        }
    }

    fun set24HourClock(enabled: Boolean, context: Context) {
        viewModelScope.launch {
            container.userPreferences.set24HourClock(enabled)
            WidgetUpdater.refreshAll(context)
        }
    }

    fun setFontScalePreset(preset: FontScalePreset) {
        viewModelScope.launch {
            container.userPreferences.setFontScalePreset(preset)
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.userPreferences.setVibrationEnabled(enabled)
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.userPreferences.setTtsEnabled(enabled)
        }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            container.userPreferences.setDefaultSnoozeMinutes(minutes)
        }
    }

    fun triggerTestRing(context: Context) {
        val prefs = uiState.value.prefs
        val intent = Intent(context, AlarmPlaybackService::class.java).apply {
            action = AlarmPlaybackService.ACTION_START_ALERT
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, "test_${System.currentTimeMillis()}")
            putExtra(AlarmScheduler.EXTRA_TITLE, "آزمایش زنگ دِی‌میت")
            putExtra(AlarmScheduler.EXTRA_DESCRIPTION, "این هشدار تا زمان زدن دکمه توقف ادامه خواهد داشت.")
            putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true)
            putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, prefs.vibrationEnabled)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopActiveRing(context: Context) {
        val intent = Intent(context, AlarmPlaybackService::class.java).apply {
            action = AlarmPlaybackService.ACTION_STOP_ALERT
        }
        context.startService(intent)
    }

    suspend fun exportBackupJson(): String = container.backupManager.exportToJson()

    fun importBackupJson(json: String, onDone: (Result<RestoreSummary>) -> Unit) {
        viewModelScope.launch {
            val res = container.backupManager.importFromJson(json)
            res.onSuccess { summary ->
                _events.tryEmit("بازیابی انجام شد: ${summary.remindersRestored} یادآوری و ${summary.appointmentsRestored} قرار ملاقات.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "بازیابی ناموفق بود.")
            }
            onDone(res)
        }
    }

    fun connectGoogleAccount(context: Context) {
        viewModelScope.launch {
            _isSyncing.value = true
            val authRes = GoogleAuthHelper.signInWithGoogle(context)
            authRes.onSuccess { user ->
                container.userPreferences.setCloudAccountState(
                    connected = true,
                    email = user.email.orEmpty(),
                    syncEnabled = true,
                    consentAccepted = true
                )
                _events.tryEmit("حساب کاربری متصل شد. در حال همگام‌سازی اولیه...")
                val syncRes = container.repository.syncNowWithCloud()
                syncRes.onSuccess { summary ->
                    _events.tryEmit("همگام‌سازی کامل شد: ${summary.uploadedCount} ارسال، ${summary.downloadedCount} دریافت.")
                }.onFailure { err ->
                    _events.tryEmit("اتصال برقرار شد، اما همگام‌سازی ناموفق بود: ${err.localizedMessage ?: "خطای شبکه"}")
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "ورود با گوگل انجام نشد.")
            }
            _isSyncing.value = false
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.userPreferences.setCloudSyncEnabled(enabled)
            _events.tryEmit(if (enabled) "همگام‌سازی ابری فعال شد." else "همگام‌سازی ابری غیرفعال شد.")
        }
    }

    fun runManualSync() {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = container.repository.syncNowWithCloud()
            res.onSuccess { summary ->
                _events.tryEmit("همگام‌سازی انجام شد: ${summary.uploadedCount} ارسال، ${summary.downloadedCount} دریافت.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "همگام‌سازی انجام نشد.")
            }
            _isSyncing.value = false
        }
    }

    fun disconnectAccount(context: Context) {
        viewModelScope.launch {
            _isSyncing.value = true
            GoogleAuthHelper.signOut(context)
            container.userPreferences.disconnectAccount()
            _events.tryEmit("حساب کاربری قطع شد. داده‌های محلی شما محفوظ ماندند.")
            _isSyncing.value = false
        }
    }

    fun speakAnnouncement(text: String) {
        container.voiceManager.speak(text)
    }

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    class Factory(private val container: DayMateContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
