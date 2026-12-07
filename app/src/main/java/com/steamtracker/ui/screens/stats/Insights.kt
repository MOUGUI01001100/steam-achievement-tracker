package com.steamtracker.ui.screens.stats

import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.data.local.Game
import java.util.Calendar

/** Activity rings: today's unlocks, this week's unlocks, and rare ones this month, against goals. */
data class Rings(val today: Int, val todayGoal: Int, val week: Int, val weekGoal: Int, val rare: Int, val rareGoal: Int)

/** One month of the year view. */
data class MonthBar(val label: String, val unlocks: Int)

/** A milestone reached on a date (or not yet: date 0). */
data class Milestone(val title: String, val detail: String, val time: Long, val kind: Kind) {
    enum class Kind { Count, Perfect, Rare, First }
}

/** "Your year": the slides of the year in review. */
data class YearReview(
    val year: Int,
    val unlocks: Int,
    val rare: Int,
    val perfectGames: List<Game>,
    val topGame: Pair<String, Int>?,
    val rarest: AchievementWithGame?,
    val bestMonth: MonthBar?,
    val firstUnlock: AchievementWithGame?,
    /** Games with the most unlocks this year (appId to unlocks), most first. */
    val topGames: List<Pair<Int, Int>> = emptyList(),
    /** Unlocks per month this year, January first, with full month names. */
    val months: List<MonthBar> = emptyList(),
    val gamesPlayed: Int = 0,
    /** Unlocks per month last year (January first), for the "vs last year" line. */
    val lastYearMonths: List<Int> = emptyList(),
)

data class Insights(val rings: Rings, val months: List<MonthBar>, val milestones: List<Milestone>, val review: YearReview)

private val MonthNames = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val MonthFull = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

fun buildInsights(unlocks: List<AchievementWithGame>, games: List<Game>, now: Long = System.currentTimeMillis()): Insights {
    val cal = Calendar.getInstance()
    cal.timeInMillis = now
    val year = cal.get(Calendar.YEAR)
    fun startOf(field: Int): Long = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        when (field) {
            Calendar.WEEK_OF_YEAR -> set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            Calendar.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
            Calendar.YEAR -> set(Calendar.DAY_OF_YEAR, 1)
        }
    }.timeInMillis / 1000
    val today = startOf(Calendar.DAY_OF_MONTH)
    val week = startOf(Calendar.WEEK_OF_YEAR)
    val month = startOf(Calendar.MONTH)
    val yearStart = startOf(Calendar.YEAR)
    val isRare = { a: AchievementWithGame -> a.globalPercent >= 0 && a.globalPercent < 10 }

    val rings = Rings(
        today = unlocks.count { it.unlockTime >= today }, todayGoal = 3,
        week = unlocks.count { it.unlockTime >= week }, weekGoal = 15,
        rare = unlocks.count { it.unlockTime >= month && isRare(it) }, rareGoal = 3,
    )

    val thisYear = unlocks.filter { it.unlockTime >= yearStart }
    val months = (0..11).map { m ->
        MonthBar(MonthNames[m], thisYear.count { Calendar.getInstance().apply { timeInMillis = it.unlockTime * 1000 }.get(Calendar.MONTH) == m })
    }

    // Milestones
    val ms = mutableListOf<Milestone>()
    unlocks.firstOrNull()?.let { ms += Milestone("First achievement", "${it.displayName} · ${it.gameName}", it.unlockTime, Milestone.Kind.First) }
    for (n in listOf(100, 250, 500, 1000, 2000, 5000)) {
        val t = unlocks.getOrNull(n - 1)?.unlockTime ?: 0L
        ms += Milestone("%,d achievements".format(n), if (t > 0) "Reached" else "${unlocks.size} of %,d".format(n), t, Milestone.Kind.Count)
        if (t == 0L) break
    }
    val perfected = games.filter { it.totalAchievements > 0 && it.unlockedAchievements >= it.totalAchievements && it.lastUnlockTime > 0 }.sortedBy { it.lastUnlockTime }
    for (n in listOf(1, 5, 10, 25, 50)) {
        val g = perfected.getOrNull(n - 1)
        ms += Milestone(if (n == 1) "First perfect game" else "$n perfect games", g?.name ?: "${perfected.size} of $n", g?.lastUnlockTime ?: 0L, Milestone.Kind.Perfect)
        if (g == null) break
    }
    unlocks.firstOrNull { it.globalPercent >= 0 && it.globalPercent < 5.0 }?.let { ms += Milestone("First under-5% unlock", "${it.displayName} · ${it.gameName}", it.unlockTime, Milestone.Kind.Rare) }
    val ultra = unlocks.firstOrNull { it.globalPercent >= 0 && it.globalPercent < 1.0 }
    ms += Milestone("First under-1% unlock", ultra?.let { "${it.displayName} · ${it.gameName}" } ?: "Not yet", ultra?.unlockTime ?: 0L, Milestone.Kind.Rare)

    val best = months.withIndex().maxByOrNull { it.value.unlocks }?.takeIf { it.value.unlocks > 0 }?.let { MonthBar(MonthFull[it.index], it.value.unlocks) }
    val review = YearReview(
        year = year,
        unlocks = thisYear.size,
        rare = thisYear.count(isRare),
        perfectGames = perfected.filter { it.lastUnlockTime >= yearStart },
        topGame = thisYear.groupingBy { it.gameName }.eachCount().maxByOrNull { it.value }?.toPair(),
        rarest = thisYear.filter { it.globalPercent >= 0 }.minByOrNull { it.globalPercent },
        bestMonth = best,
        firstUnlock = thisYear.firstOrNull(),
        topGames = thisYear.groupingBy { it.appId }.eachCount().entries.sortedByDescending { it.value }.take(9).map { it.key to it.value },
        months = months.mapIndexed { i, m -> MonthBar(MonthFull[i], m.unlocks) },
        gamesPlayed = thisYear.map { it.appId }.distinct().size,
        lastYearMonths = run {
            val lastStart = (cal.clone() as Calendar).apply {
                set(Calendar.YEAR, year - 1); set(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis / 1000
            val last = unlocks.filter { it.unlockTime in lastStart until yearStart }
            (0..11).map { m -> last.count { Calendar.getInstance().apply { timeInMillis = it.unlockTime * 1000 }.get(Calendar.MONTH) == m } }
        },
    )
    return Insights(rings, months, ms.sortedWith(compareBy<Milestone> { it.time == 0L }.thenByDescending { it.time }), review)
}
