package com.steamtracker.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.steamtracker.MainActivity
import com.steamtracker.R
import com.steamtracker.SteamTrackerApp
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.headerUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Watches for new achievements while notifications are on. Steam can't push, so this asks:
 * every minute "which game is the player in?", and while in a game, every 10 s "anything new?".
 * Runs as a foreground service (Android shows a small ongoing notice) and restarts after reboot.
 */
class AchievementWatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notifications.ensureChannels(this)
        ServiceCompat.startForeground(
            this, ONGOING_ID, ongoing(null),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (loop?.isActive != true) loop = scope.launch { watch() }
        return START_STICKY
    }

    private suspend fun watch() {
        val container = (application as SteamTrackerApp).container
        val repo = container.repository
        var shown: Int? = -1
        var sessionStart = 0L
        var sessionUnlocks = 0
        var art: android.graphics.Bitmap? = null
        while (scope.isActive) {
            if (!container.notify.enabled.value || repo.account.value == null) {
                stopSelf()
                return
            }
            val playing = runCatching { repo.fetchNowPlaying() }.getOrNull()
            if (playing != shown) {
                // A new session: restart the timer and the count, and load the game's art for the notice.
                shown = playing
                sessionStart = System.currentTimeMillis()
                sessionUnlocks = 0
                art = playing?.let { id -> repo.observeGame(id).firstOrNullSafe()?.let { Notifications.loadArt(this, it.headerUrl) } }
            }
            if (playing != null) {
                val fresh = runCatching { repo.checkNewUnlocks(playing) }.getOrDefault(emptyList())
                val game = repo.observeGame(playing).firstOrNullSafe()
                sessionUnlocks += fresh.size
                fresh.forEach { Notifications.unlocked(this, it, game?.name.orEmpty()) }
                NotificationManagerCompat.from(this).notifyIfAllowed(this, ONGOING_ID, live(game, sessionStart, sessionUnlocks, art))
                delay(IN_GAME_MS)
            } else {
                NotificationManagerCompat.from(this).notifyIfAllowed(this, ONGOING_ID, ongoing(null))
                delay(IDLE_MS)
            }
        }
    }

    /** While you play: the game, a progress bar, the session timer and how many you unlocked this session. */
    private fun live(game: com.steamtracker.data.local.Game?, since: Long, unlocks: Int, art: android.graphics.Bitmap?): Notification {
        if (game == null || game.totalAchievements <= 0) return ongoing(game?.name)
        val left = game.totalAchievements - game.unlockedAchievements
        val pct = game.unlockedAchievements * 100 / game.totalAchievements
        return NotificationCompat.Builder(this, Notifications.CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(game.name)
            .setContentText(
                "${game.unlockedAchievements} of ${game.totalAchievements} · $pct%" +
                    (if (left > 0) " · $left left" else " · Perfect") +
                    if (unlocks > 0) " · +$unlocks this session" else "",
            )
            .setSubText("Playing")
            .setProgress(game.totalAchievements, game.unlockedAchievements, false)
            .setLargeIcon(art)
            .setWhen(since)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(Notifications.openApp(this))
            .build()
    }

    private fun ongoing(gameName: String?): Notification =
        NotificationCompat.Builder(this, Notifications.CHANNEL_WATCH)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(if (gameName != null) "Watching $gameName" else "Watching for achievements")
            .setContentText(if (gameName != null) "You'll be told the moment you unlock one." else "Waiting for you to start a game on Steam.")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(Notifications.openApp(this))
            .build()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ONGOING_ID = 1
        private const val IN_GAME_MS = 10_000L
        private const val IDLE_MS = 60_000L

        /** Starts watching if notifications are on, the user is signed in and may receive notifications. */
        fun startIfEnabled(context: Context) {
            val container = (context.applicationContext as SteamTrackerApp).container
            if (!container.notify.enabled.value || container.repository.account.value == null) return
            if (!Notifications.allowed(context)) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, AchievementWatchService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AchievementWatchService::class.java))
        }
    }
}

private suspend fun <T> Flow<T?>.firstOrNullSafe(): T? = runCatching { first() }.getOrNull()

@SuppressLint("MissingPermission") // checked by Notifications.allowed
private fun NotificationManagerCompat.notifyIfAllowed(context: Context, id: Int, n: Notification) {
    if (Notifications.allowed(context)) runCatching { notify(id, n) }
}

/** Restarts the watcher after the phone restarts or the app is updated. */
class WatchRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AchievementWatchService.startIfEnabled(context)
    }
}

object Notifications {
    const val CHANNEL_WATCH = "watch"
    const val CHANNEL_UNLOCKS = "unlocks"
    const val CHANNEL_LIVE = "live"

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_UNLOCKS, "Achievement unlocked", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A notification each time you unlock an achievement."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LIVE, "Now playing", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progress and session time for the game you're playing."
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WATCH, "Watching for achievements", NotificationManager.IMPORTANCE_MIN).apply {
                description = "The small ongoing notice Android needs while the app checks Steam."
                setShowBadge(false)
            },
        )
    }

    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** "Achievement unlocked · Game" with the achievement's icon, name, description and rarity. */
    @SuppressLint("MissingPermission") // checked by allowed()
    suspend fun unlocked(context: Context, a: Achievement, gameName: String) {
        if (!allowed(context)) return
        val icon = loadBitmap(context, a.iconUrl)
        val rarity = if (a.globalPercent >= 0) String.format(Locale.US, "%.1f%% of players", a.globalPercent) else null
        val rare = a.globalPercent >= 0 && a.globalPercent < 10.0
        val text = listOfNotNull(a.description.takeIf { it.isNotBlank() }, rarity?.let { if (rare) "Rare · $it" else it }).joinToString("\n")
        val n = NotificationCompat.Builder(context, CHANNEL_UNLOCKS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(a.displayName)
            .setContentText(text.ifBlank { "Achievement unlocked" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.ifBlank { "Achievement unlocked" }))
            .setSubText(if (rare) "Rare achievement · $gameName" else "Achievement unlocked · $gameName")
            .setLargeIcon(icon)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((a.appId.toString() + a.apiName).hashCode(), n) }
    }

    suspend fun loadArt(context: Context, url: String): Bitmap? = loadBitmap(context, url)

    private suspend fun loadBitmap(context: Context, url: String): Bitmap? = runCatching {
        val result = ImageLoader(context).execute(ImageRequest.Builder(context).data(url).allowHardware(false).build())
        ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }.getOrNull()
}
