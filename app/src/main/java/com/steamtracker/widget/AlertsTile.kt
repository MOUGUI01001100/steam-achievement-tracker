package com.steamtracker.widget

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.steamtracker.SteamTrackerApp
import com.steamtracker.notify.AchievementWatchService
import com.steamtracker.notify.Notifications

/** Quick Settings tile: turn achievement alerts on or off from the notification shade. */
class AlertsTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val notify = (application as SteamTrackerApp).container.notify
        val on = !notify.enabled.value
        if (on && !Notifications.allowed(this)) {
            // Needs the notification permission: open the app to ask.
            unlockAndRun { startActivityAndCollapseCompat() }
            return
        }
        notify.setEnabled(on)
        if (on) AchievementWatchService.startIfEnabled(this) else AchievementWatchService.stop(this)
        refresh()
    }

    private fun startActivityAndCollapseCompat() {
        val intent = android.content.Intent(this, com.steamtracker.MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 43, intent, android.app.PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = (application as SteamTrackerApp).container.notify.enabled.value
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (android.os.Build.VERSION.SDK_INT >= 29) tile.subtitle = if (on) "On" else "Off"
        tile.updateTile()
    }
}
