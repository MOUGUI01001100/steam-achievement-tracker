package com.steamtracker.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "games", primaryKeys = ["appId"])
data class Game(
    val appId: Int,
    val name: String,
    val playtimeMinutes: Int,
    val lastPlayed: Long,
    val iconHash: String,
    /** -1 until achievements were fetched at least once. */
    val totalAchievements: Int = -1,
    val unlockedAchievements: Int = 0,
    /** Value of [lastPlayed] when achievements were last fetched; used for incremental sync. */
    val syncedLastPlayed: Long = -1,
    val lastUnlockTime: Long = 0,
    /** Not in the user's own library: a Steam Family game (played recently, or added by hand). */
    val shared: Boolean = false,
)

val Game.progress: Float get() = if (totalAchievements > 0) unlockedAchievements.toFloat() / totalAchievements else 0f
val Game.isPerfect: Boolean get() = totalAchievements > 0 && unlockedAchievements == totalAchievements
val Game.iconUrl: String get() = if (iconHash.isBlank()) headerUrl else
    "https://media.steampowered.com/steamcommunity/public/images/apps/$appId/$iconHash.jpg"
val Game.headerUrl: String get() = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg"
/** Wide key art (Steam library hero). Not every game has one: callers draw [headerUrl] underneath. */
val Game.heroUrl: String get() = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/library_hero.jpg"
val Game.capsuleUrl: String get() = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900.jpg"

@Entity(
    tableName = "achievements",
    primaryKeys = ["appId", "apiName"],
    indices = [Index("achieved"), Index("unlockTime")],
)
data class Achievement(
    val appId: Int,
    val apiName: String,
    val displayName: String,
    val description: String,
    val hidden: Boolean,
    val iconUrl: String,
    val iconGrayUrl: String,
    val achieved: Boolean,
    val unlockTime: Long,
    /** Global unlock percentage, or -1 if unknown. */
    val globalPercent: Double,
)

/** Achievement joined with its game's name, for cross-game lists (rarest, recent). */
data class AchievementWithGame(
    val appId: Int,
    val apiName: String,
    val displayName: String,
    val description: String,
    val iconUrl: String,
    val unlockTime: Long,
    val globalPercent: Double,
    val gameName: String,
)

data class LibraryTotals(
    val games: Int,
    val startedGames: Int,
    val perfectGames: Int,
    val unlocked: Int,
    val total: Int,
    val playtimeMinutes: Long,
    val averageCompletion: Double?,
)

/** The game where the most recent achievement was unlocked (the home card); null before any unlock. */
fun List<Game>.latestUnlockGame(): Game? =
    filter { it.totalAchievements > 0 && it.unlockedAchievements > 0 }.maxByOrNull { it.lastUnlockTime }

/**
 * The home card's game: the one being played right now ([nowPlaying], if it has achievements),
 * otherwise the most recently played (Steam's last-played, or the newest unlock if later).
 */
fun List<Game>.cardGame(nowPlaying: Int?): Game? {
    val withAchievements = filter { it.totalAchievements > 0 }
    return withAchievements.firstOrNull { it.appId == nowPlaying }
        ?: withAchievements.maxByOrNull { maxOf(it.lastPlayed, it.lastUnlockTime) }
}

/** One achievement's rarity (percent of players) and whether the player has it. */
data class RarityPoint(val percent: Double, val achieved: Boolean)
