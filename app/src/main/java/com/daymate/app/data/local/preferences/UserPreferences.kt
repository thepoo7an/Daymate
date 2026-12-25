package com.daymate.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.ThemeMode
import com.daymate.app.domain.model.UserPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dayMateDataStore: DataStore<Preferences> by preferencesDataStore(name = "daymate_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val CALENDAR_TYPE = stringPreferencesKey("calendar_type")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_24_HOUR = booleanPreferencesKey("is_24_hour_clock")
        val FONT_SCALE = stringPreferencesKey("font_scale_preset")
        val DEFAULT_SOUND_ID = stringPreferencesKey("default_sound_id")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val ACCOUNT_CONNECTED = booleanPreferencesKey("account_connected")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val CONSENT_ACCEPTED = booleanPreferencesKey("consent_accepted")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    }

    val prefsFlow: Flow<UserPrefs> = context.dayMateDataStore.data.map { p ->
        UserPrefs(
            calendarType = enumValues<CalendarType>().firstOrNull { it.name == p[Keys.CALENDAR_TYPE] }
                ?: CalendarType.JALALI,
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == p[Keys.THEME_MODE] }
                ?: ThemeMode.DARK,
            is24HourClock = p[Keys.IS_24_HOUR] ?: true,
            fontScalePreset = enumValues<FontScalePreset>().firstOrNull { it.name == p[Keys.FONT_SCALE] }
                ?: FontScalePreset.LARGE,
            defaultSoundId = p[Keys.DEFAULT_SOUND_ID] ?: "default_chime",
            vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true,
            defaultSnoozeMinutes = p[Keys.SNOOZE_MINUTES] ?: 10,
            ttsEnabled = p[Keys.TTS_ENABLED] ?: false,
            cloudSyncEnabled = p[Keys.CLOUD_SYNC_ENABLED] ?: false,
            accountConnected = p[Keys.ACCOUNT_CONNECTED] ?: false,
            accountEmail = p[Keys.ACCOUNT_EMAIL] ?: "",
            consentAccepted = p[Keys.CONSENT_ACCEPTED] ?: false,
            lastSyncAt = p[Keys.LAST_SYNC_AT] ?: 0L
        )
    }

    suspend fun current(): UserPrefs = prefsFlow.first()

    suspend fun setCalendarType(type: CalendarType) {
        context.dayMateDataStore.edit { it[Keys.CALENDAR_TYPE] = type.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dayMateDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun set24HourClock(enabled: Boolean) {
        context.dayMateDataStore.edit { it[Keys.IS_24_HOUR] = enabled }
    }

    suspend fun setFontScalePreset(preset: FontScalePreset) {
        context.dayMateDataStore.edit { it[Keys.FONT_SCALE] = preset.name }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dayMateDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.dayMateDataStore.edit { it[Keys.SNOOZE_MINUTES] = minutes.coerceIn(1, 60) }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dayMateDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setDefaultSoundId(soundId: String) {
        context.dayMateDataStore.edit { it[Keys.DEFAULT_SOUND_ID] = soundId }
    }

    suspend fun setCloudAccountState(
        connected: Boolean,
        email: String,
        syncEnabled: Boolean,
        consentAccepted: Boolean
    ) {
        context.dayMateDataStore.edit {
            it[Keys.ACCOUNT_CONNECTED] = connected
            it[Keys.ACCOUNT_EMAIL] = email
            it[Keys.CLOUD_SYNC_ENABLED] = syncEnabled
            it[Keys.CONSENT_ACCEPTED] = consentAccepted
        }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.dayMateDataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setLastSyncAt(epochMs: Long) {
        context.dayMateDataStore.edit { it[Keys.LAST_SYNC_AT] = epochMs }
    }

    suspend fun disconnectAccount() {
        context.dayMateDataStore.edit {
            it[Keys.ACCOUNT_CONNECTED] = false
            it[Keys.ACCOUNT_EMAIL] = ""
            it[Keys.CLOUD_SYNC_ENABLED] = false
            it[Keys.CONSENT_ACCEPTED] = false
        }
    }
}
