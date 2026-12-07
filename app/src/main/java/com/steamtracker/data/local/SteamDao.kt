package com.steamtracker.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SteamDao {
    @Query("SELECT * FROM games WHERE totalAchievements > 0")
    fun observeGamesWithAchievements(): Flow<List<Game>>

    @Query("SELECT appId FROM games")
    fun observeGameIds(): Flow<List<Int>>

    @Query("SELECT * FROM games WHERE appId = :appId")
    fun observeGame(appId: Int): Flow<Game?>

    @Query("SELECT * FROM games")
    suspend fun getAllGames(): List<Game>

    /** One game by id (single-row lookup; avoids loading the whole table during a sync). */
    @Query("SELECT * FROM games WHERE appId = :appId LIMIT 1")
    suspend fun getGame(appId: Int): Game?

    @Upsert
    suspend fun upsertGames(games: List<Game>)

    @Query("DELETE FROM games WHERE appId = :appId")
    suspend fun deleteGame(appId: Int)

    @Query("DELETE FROM games WHERE appId NOT IN (:keep)")
    suspend fun deleteGamesNotIn(keep: List<Int>)

    @Query("DELETE FROM achievements WHERE appId NOT IN (SELECT appId FROM games)")
    suspend fun deleteOrphanAchievements()

    @Query("SELECT * FROM achievements WHERE appId = :appId")
    fun observeAchievements(appId: Int): Flow<List<Achievement>>

    @Query("DELETE FROM achievements WHERE appId = :appId")
    suspend fun deleteAchievements(appId: Int)

    @Upsert
    suspend fun upsertAchievements(list: List<Achievement>)

    @Transaction
    suspend fun replaceAchievements(appId: Int, list: List<Achievement>) {
        deleteAchievements(appId)
        upsertAchievements(list)
    }

    @Query(
        """SELECT a.appId, a.apiName, a.displayName, a.description, a.iconUrl, a.unlockTime, a.globalPercent, g.name AS gameName
           FROM achievements a JOIN games g ON g.appId = a.appId
           WHERE a.achieved = 1 AND a.globalPercent >= 0
           ORDER BY a.globalPercent ASC LIMIT :limit"""
    )
    fun observeRarestUnlocked(limit: Int): Flow<List<AchievementWithGame>>

    @Query(
        """SELECT a.appId, a.apiName, a.displayName, a.description, a.iconUrl, a.unlockTime, a.globalPercent, g.name AS gameName
           FROM achievements a JOIN games g ON g.appId = a.appId
           WHERE a.achieved = 1 AND a.unlockTime > 0
           ORDER BY a.unlockTime DESC LIMIT :limit"""
    )
    fun observeRecentUnlocks(limit: Int): Flow<List<AchievementWithGame>>

    /** Search every achievement by name or description. */
    @Query(
        """SELECT a.appId, a.apiName, a.displayName, a.description, CASE WHEN a.achieved = 1 THEN a.iconUrl ELSE a.iconGrayUrl END AS iconUrl, a.unlockTime, a.globalPercent, g.name AS gameName
           FROM achievements a JOIN games g ON g.appId = a.appId
           WHERE (a.hidden = 0 OR a.achieved = 1) AND (a.displayName LIKE '%' || :q || '%' OR a.description LIKE '%' || :q || '%')
           ORDER BY a.achieved ASC, a.globalPercent DESC LIMIT 40"""
    )
    suspend fun searchAchievements(q: String): List<AchievementWithGame>

    /** Every unlock with its time, oldest first (rings, year view, milestones, year in review). */
    @Query(
        """SELECT a.appId, a.apiName, a.displayName, a.description, a.iconUrl, a.unlockTime, a.globalPercent, g.name AS gameName
           FROM achievements a JOIN games g ON g.appId = a.appId
           WHERE a.achieved = 1 AND a.unlockTime > 0 ORDER BY a.unlockTime ASC"""
    )
    fun observeAllUnlocks(): Flow<List<AchievementWithGame>>

    @Query("SELECT COUNT(*) FROM achievements WHERE achieved = 1 AND unlockTime >= :since")
    suspend fun unlocksSince(since: Long): Int

    @Query("SELECT COUNT(*) FROM achievements WHERE achieved = 1 AND unlockTime >= :since AND globalPercent >= 0 AND globalPercent < 10")
    suspend fun rareUnlocksSince(since: Long): Int

    /** "Next best": locked achievements most players have, so the easiest to get next (hidden ones left out). */
    @Query(
        """SELECT a.appId, a.apiName, a.displayName, a.description, a.iconGrayUrl AS iconUrl, a.unlockTime, a.globalPercent, g.name AS gameName
           FROM achievements a JOIN games g ON g.appId = a.appId
           WHERE a.achieved = 0 AND a.hidden = 0 AND a.globalPercent >= 0
           ORDER BY a.globalPercent DESC LIMIT :limit"""
    )
    fun observeNextBest(limit: Int): Flow<List<AchievementWithGame>>

    /** Every achievement's rarity and whether it's unlocked (for the rarity chart). */
    @Query("SELECT globalPercent AS percent, achieved FROM achievements WHERE globalPercent >= 0")
    fun observeRarityPoints(): Flow<List<RarityPoint>>

    @Query(
        """SELECT COUNT(*) AS games,
                  COALESCE(SUM(CASE WHEN unlockedAchievements > 0 THEN 1 ELSE 0 END), 0) AS startedGames,
                  COALESCE(SUM(CASE WHEN unlockedAchievements = totalAchievements THEN 1 ELSE 0 END), 0) AS perfectGames,
                  COALESCE(SUM(unlockedAchievements), 0) AS unlocked,
                  COALESCE(SUM(totalAchievements), 0) AS total,
                  (SELECT COALESCE(SUM(playtimeMinutes), 0) FROM games) AS playtimeMinutes,
                  AVG(CASE WHEN unlockedAchievements > 0 THEN unlockedAchievements * 100.0 / totalAchievements END) AS averageCompletion
           FROM games WHERE totalAchievements > 0"""
    )
    fun observeTotals(): Flow<LibraryTotals>

    /** Unlocked achievements under 10% of players, per game (Steam's "rare"). */
    @Query(
        """SELECT appId, COUNT(*) AS rare FROM achievements
           WHERE achieved = 1 AND globalPercent >= 0 AND globalPercent < 10
           GROUP BY appId"""
    )
    fun observeRareCounts(): Flow<List<RareCount>>

    @Query("DELETE FROM games")
    suspend fun clearGames()

    @Query("DELETE FROM achievements")
    suspend fun clearAchievements()
}

data class RareCount(val appId: Int, val rare: Int)
