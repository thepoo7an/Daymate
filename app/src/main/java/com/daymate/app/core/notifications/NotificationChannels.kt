package com.daymate.app.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import com.example.R

object NotificationChannels {
    const val CHANNEL_ALARMS = "daymate_alarm_channel_v1"
    const val CHANNEL_REMINDERS = "daymate_reminders_channel_v1"
    const val CHANNEL_SYNC = "daymate_sync_channel_v1"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        // Looping sound is handled by AlarmPlaybackService so the channel itself stays silent
        // to avoid overlapping audio streams when both notification and MediaPlayer fire.
        val alarmChannel = NotificationChannel(
            CHANNEL_ALARMS,
            context.getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.alarm_channel_desc)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setBypassDnd(false)
            setSound(
                null,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val syncChannel = NotificationChannel(
            CHANNEL_SYNC,
            context.getString(R.string.sync_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.sync_channel_desc)
            setShowBadge(false)
        }

        nm.createNotificationChannel(alarmChannel)
        nm.createNotificationChannel(reminderChannel)
        nm.createNotificationChannel(syncChannel)
    }
}
