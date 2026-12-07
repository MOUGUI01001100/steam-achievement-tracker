package com.steamtracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.widget.RemoteViews
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.steamtracker.MainActivity
import com.steamtracker.R
import com.steamtracker.SteamTrackerApp
import com.steamtracker.data.local.cardGame
import com.steamtracker.data.local.heroUrl
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home screen widget: the game you're playing (or last played) with its art and progress. */
class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.update(context)
}

/** Home screen widget: perfect games and total achievements. */
class StatsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.update(context)
}

object Widgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var pending: kotlinx.coroutines.Job? = null

    /**
     * Redraws every widget from the saved library (called after syncs and new unlocks). Calls that come
     * in quick succession (each game finishing during a sync) are folded into one redraw.
     */
    @Synchronized
    fun update(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            kotlinx.coroutines.delay(600)
            runCatching { draw(app) }
        }
    }

    private suspend fun draw(context: Context) {
        val container = (context as SteamTrackerApp).container
        val repo = container.repository
        val manager = AppWidgetManager.getInstance(context)
        // No widget on the home screen: nothing to read or draw.
        if (manager.getAppWidgetIds(ComponentName(context, NowPlayingWidget::class.java)).isEmpty() &&
            manager.getAppWidgetIds(ComponentName(context, StatsWidget::class.java)).isEmpty()
        ) return
        val games = repo.observeLibrary().first()
        val game = games.cardGame(repo.nowPlaying.value)
        val playing = game != null && game.appId == repo.nowPlaying.value
        val open = PendingIntent.getActivity(
            context, 41, Intent(context, MainActivity::class.java).apply { game?.let { putExtra("appId", it.appId) } },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val nowIds = manager.getAppWidgetIds(ComponentName(context, NowPlayingWidget::class.java))
        if (nowIds.isNotEmpty()) {
            val v = RemoteViews(context.packageName, R.layout.widget_now)
            v.setOnClickPendingIntent(R.id.root, open)
            if (game == null) {
                v.setTextViewText(R.id.name, "Steam Tracker")
                v.setTextViewText(R.id.count, "Open the app to sync")
            } else {
                v.setTextViewText(R.id.tag, if (playing) "● NOW PLAYING" else "LAST PLAYED")
                v.setTextViewText(R.id.name, game.name)
                v.setTextViewText(R.id.count, "${game.unlockedAchievements} of ${game.totalAchievements} · " + if (game.isPerfect) "Perfect" else "${game.totalAchievements - game.unlockedAchievements} left")
                v.setProgressBar(R.id.bar, 100, if (game.totalAchievements > 0) game.unlockedAchievements * 100 / game.totalAchievements else 0, false)
                val art = runCatching {
                    val r = context.imageLoader.execute(ImageRequest.Builder(context).data(game.headerUrl).size(600, 280).allowHardware(false).build())
                    ((r as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                }.getOrNull()
                if (art != null) v.setImageViewBitmap(R.id.art, art)
            }
            manager.updateAppWidget(nowIds, v)
        }

        val statIds = manager.getAppWidgetIds(ComponentName(context, StatsWidget::class.java))
        if (statIds.isNotEmpty()) {
            val totals = repo.observeTotals().first()
            val v = RemoteViews(context.packageName, R.layout.widget_stats)
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 42, Intent(context, MainActivity::class.java).putExtra("open", "stats"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            v.setTextViewText(R.id.perfect, "${totals?.perfectGames ?: 0}")
            v.setTextViewText(R.id.total, "%,d achievements".format(totals?.unlocked ?: 0))
            manager.updateAppWidget(statIds, v)
        }
    }
}
