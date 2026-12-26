package com.daymate.app.scheduler

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.daymate.app.core.common.DayMateLogger
import com.daymate.app.core.notifications.NotificationChannels
import com.daymate.app.data.local.database.DayMateDatabase
import com.daymate.app.data.local.preferences.UserPreferences
import com.daymate.app.domain.model.HistoryAction
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Dedicated Foreground Service for persistent looping alarm playback until
 * the user explicitly stops/acknowledges or snoozes the alert.
 * Respects system volume, Do Not Disturb, and Android AudioFocus policies.
 */
class AlarmPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var tts: TextToSpeech? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activeReminderId: String = ""
    private var activeTitle: String = "یادآوری"
    private var activeDescription: String = ""
    private var activeSoundEnabled: Boolean = true
    private var activeVibrationEnabled: Boolean = true
    private var activeScheduledAt: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        audioManager = getSystemService(AudioManager::class.java)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_STOP_ALERT -> {
                val id = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID)
                    ?.takeIf { it.isNotBlank() } ?: activeReminderId
                recordAcknowledgeAndStop(id)
                return START_NOT_STICKY
            }
            ACTION_SNOOZE_ALERT -> {
                val mins = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
                val id = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID)
                    ?.takeIf { it.isNotBlank() } ?: activeReminderId
                val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: activeTitle
                val desc = intent.getStringExtra(AlarmScheduler.EXTRA_DESCRIPTION) ?: activeDescription
                val sound = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, activeSoundEnabled)
                val vib = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, activeVibrationEnabled)
                snoozeAndStop(id, title, desc, sound, vib, mins)
                return START_NOT_STICKY
            }
            else -> {
                activeReminderId = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID) ?: ""
                activeScheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                activeTitle = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "یادآوری"
                activeDescription = intent.getStringExtra(AlarmScheduler.EXTRA_DESCRIPTION) ?: ""
                activeSoundEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true)
                activeVibrationEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true)

                val notification = buildAlertNotification()
                val fgStarted = runCatching {
                    val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    } else {
                        0
                    }
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
                }.onFailure { e ->
                    DayMateLogger.error("Playback", "start_foreground_failed", e)
                }.isSuccess

                if (!fgStarted) {
                    AlarmReceiver.postFallbackNotification(
                        context = this,
                        reminderId = activeReminderId,
                        scheduledAt = activeScheduledAt,
                        title = activeTitle,
                        description = activeDescription,
                        soundEnabled = activeSoundEnabled,
                        vibrationEnabled = activeVibrationEnabled
                    )
                }

                acquireWakeLock()
                if (activeSoundEnabled) startLoopingAudio()
                if (activeVibrationEnabled) startVibration()
                maybeSpeakAnnouncement()
            }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DayMate:AlarmPlayback")?.apply {
                setReferenceCounted(false)
                // Safety timeout (10 min) so a forgotten alert never drains the battery indefinitely.
                acquire(10 * 60_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun buildAlertNotification(): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, activeReminderId)
            putExtra(AlarmScheduler.EXTRA_TITLE, activeTitle)
            putExtra(AlarmScheduler.EXTRA_DESCRIPTION, activeDescription)
            putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, activeScheduledAt)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            901,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AlarmPlaybackService::class.java).apply {
            action = ACTION_STOP_ALERT
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, activeReminderId)
        }
        val stopPi = PendingIntent.getService(
            this,
            902,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(this, AlarmPlaybackService::class.java).apply {
            action = ACTION_SNOOZE_ALERT
            putExtra(EXTRA_SNOOZE_MINUTES, 10)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, activeReminderId)
            putExtra(AlarmScheduler.EXTRA_TITLE, activeTitle)
            putExtra(AlarmScheduler.EXTRA_DESCRIPTION, activeDescription)
            putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, activeSoundEnabled)
            putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, activeVibrationEnabled)
        }
        val snoozePi = PendingIntent.getService(
            this,
            903,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_ALARMS)
            .setSmallIcon(R.drawable.ic_alarm_notification)
            .setContentTitle(activeTitle)
            .setContentText(activeDescription.ifBlank { "برای توقف یا تعویق لمس کنید" })
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, getString(R.string.action_stop), stopPi)
            .addAction(0, getString(R.string.action_snooze_10), snoozePi)
            .build()
    }

    private fun startLoopingAudio() {
        stopAudio()
        requestAudioFocus()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val startedRaw = runCatching {
            val afd = resources.openRawResourceFd(R.raw.daymate_alert)
            val player = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = true
                setOnErrorListener { _, what, extra ->
                    DayMateLogger.warn("Playback", "media_error", "what=$what extra=$extra")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
        }.onFailure { e ->
            DayMateLogger.error("Playback", "raw_media_start_failed_trying_default", e)
        }.isSuccess

        if (!startedRaw) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: return@runCatching
                val player = MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    setDataSource(this@AlarmPlaybackService, uri)
                    isLooping = true
                    prepare()
                    start()
                }
                mediaPlayer = player
            }.onFailure { e ->
                DayMateLogger.error("Playback", "default_ringtone_failed", e)
            }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        mediaPlayer?.setVolume(0.35f, 0.35f)
                    } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                        mediaPlayer?.setVolume(1.0f, 1.0f)
                    }
                }
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        }
    }

    private fun startVibration() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val pattern = longArrayOf(0, 650, 450, 650, 800)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        }
    }

    private fun maybeSpeakAnnouncement() {
        scope.launch {
            val prefs = UserPreferences(this@AlarmPlaybackService).current()
            if (!prefs.ttsEnabled) return@launch
            launch(Dispatchers.Main) {
                tts = TextToSpeech(this@AlarmPlaybackService) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val faLocale = Locale("fa", "IR")
                        val res = tts?.setLanguage(faLocale)
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.language = Locale.getDefault()
                        }
                        tts?.speak("یادآوری: $activeTitle", TextToSpeech.QUEUE_ADD, null, "dm_alarm_tts")
                    }
                }
            }
        }
    }

    private fun cancelNotification() {
        runCatching {
            getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }
    }

    private fun recordAcknowledgeAndStop(reminderId: String) {
        scope.launch {
            if (reminderId.isNotBlank() && !reminderId.startsWith("appt_") && !reminderId.startsWith("test_")) {
                runCatching {
                    val db = DayMateDatabase.getInstance(this@AlarmPlaybackService)
                    val now = System.currentTimeMillis()
                    db.reminderHistoryDao().updateLatestAction(
                        reminderId = reminderId,
                        ackAt = now,
                        actionType = HistoryAction.ACKNOWLEDGED.name,
                        snoozedUntil = null
                    )
                }
            }
            stopAlertResources()
            cancelNotification()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun snoozeAndStop(
        reminderId: String,
        title: String,
        description: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        minutes: Int
    ) {
        scope.launch {
            if (reminderId.isNotBlank() && !reminderId.startsWith("test_")) {
                val scheduler = AlarmScheduler(this@AlarmPlaybackService)
                val outcome = scheduler.scheduleSnooze(
                    reminderId = reminderId,
                    title = title,
                    description = description,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled,
                    snoozeMinutes = minutes
                )
                if (outcome != null && !reminderId.startsWith("appt_")) {
                    runCatching {
                        val db = DayMateDatabase.getInstance(this@AlarmPlaybackService)
                        db.reminderHistoryDao().updateLatestAction(
                            reminderId = reminderId,
                            ackAt = null,
                            actionType = HistoryAction.SNOOZED.name,
                            snoozedUntil = outcome.scheduledAtMs
                        )
                    }
                }
            }
            stopAlertResources()
            cancelNotification()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopAudio() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        }
        focusRequest = null
    }

    private fun stopAlertResources() {
        stopAudio()
        runCatching { vibrator?.cancel() }
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        releaseWakeLock()
    }

    override fun onDestroy() {
        stopAlertResources()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 42001
        const val ACTION_START_ALERT = "com.daymate.app.ACTION_START_ALERT"
        const val ACTION_STOP_ALERT = "com.daymate.app.ACTION_STOP_ALERT"
        const val ACTION_SNOOZE_ALERT = "com.daymate.app.ACTION_SNOOZE_ALERT"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
