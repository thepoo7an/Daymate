package com.daymate.app

import android.app.Application
import android.util.Log
import com.daymate.app.core.notifications.NotificationChannels
import com.daymate.app.di.DayMateContainer

class DayMateApplication : Application() {
    lateinit var container: DayMateContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DayMateContainer(this)
        // Channel setup must never abort app startup.
        runCatching { NotificationChannels.createAll(this) }
            .onFailure { e -> Log.e("DayMateApp", "Notification channel setup failed", e) }
    }
}
