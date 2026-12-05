package com.steamtracker

import android.app.Application
import com.steamtracker.data.health.CrashLog

class SteamTrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Crashes are saved on the phone (Settings › Crash reports) so they can be shared and fixed.
        CrashLog.install(this)
        container = AppContainer(this)
        // Daily: weekly summary on Sundays, "almost there" reminders.
        runCatching { com.steamtracker.notify.DigestWorker.schedule(this) }
    }
}
