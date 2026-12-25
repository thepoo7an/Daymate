package com.daymate.app

import android.app.Application
import com.daymate.app.core.notifications.NotificationChannels
import com.daymate.app.di.DayMateContainer

class DayMateApplication : Application() {
    lateinit var container: DayMateContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DayMateContainer(this)
        NotificationChannels.createAll(this)
    }
}
