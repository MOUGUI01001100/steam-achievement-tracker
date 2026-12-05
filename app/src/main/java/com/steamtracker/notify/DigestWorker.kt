package com.steamtracker.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.steamtracker.SteamTrackerApp
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Runs once a day (evening): on Sundays the weekly summary, and on any day one "almost there"
 * reminder for a game you played lately that's 1–2 achievements from 100% (each game only once).
 */
class DigestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as SteamTrackerApp).container
        val repo = container.repository
        if (repo.account.value == null) return Result.success()
        val settings = container.notify
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        if (settings.weekly.value && cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && now - settings.lastWeekly > 5L * 24 * 3600 * 1000) {
            val since = now / 1000 - 7L * 24 * 3600
            val unlocks = repo.unlocksSince(since)
            val rare = repo.rareUnlocksSince(since)
            val perfect = repo.allStoredGames().count { it.totalAchievements > 0 && it.unlockedAchievements >= it.totalAchievements && it.lastUnlockTime >= since }
            if (unlocks > 0) {
                val parts = listOfNotNull(
                    "$unlocks unlock" + if (unlocks == 1) "" else "s",
                    if (rare > 0) "$rare rare" else null,
                    if (perfect > 0) "$perfect perfect" else null,
                )
                Notifications.simple(applicationContext, 9001, "Your week on Steam", "This week: " + parts.joinToString(", ") + ".")
            }
            settings.lastWeekly = now
        }

        if (settings.nudge.value) {
            val recent = now / 1000 - 30L * 24 * 3600
            val pick = repo.allStoredGames()
                .filter { it.totalAchievements > 0 && it.totalAchievements - it.unlockedAchievements in 1..2 }
                .filter { maxOf(it.lastPlayed, it.lastUnlockTime) >= recent && !settings.nudged(it.appId) }
                .maxByOrNull { maxOf(it.lastPlayed, it.lastUnlockTime) }
            if (pick != null) {
                val left = pick.totalAchievements - pick.unlockedAchievements
                Notifications.simple(
                    applicationContext, 9100 + (pick.appId % 800),
                    "Almost there",
                    "You're $left achievement${if (left == 1) "" else "s"} from 100% in ${pick.name}.",
                    appId = pick.appId,
                )
                settings.markNudged(pick.appId)
            }
        }
        return Result.success()
    }

    companion object {
        /** Schedules the daily run at about 19:00 (kept if already scheduled). */
        fun schedule(context: Context) {
            val now = Calendar.getInstance()
            val next = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 19); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val request = PeriodicWorkRequestBuilder<DigestWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("digest", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
