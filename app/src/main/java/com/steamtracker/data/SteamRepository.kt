package com.steamtracker.data

import com.steamtracker.data.account.Account
import com.steamtracker.data.account.AccountStore
import com.steamtracker.data.health.GameProblem
import com.steamtracker.data.health.SyncHealthStore
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.SteamDao
import com.steamtracker.data.remote.OwnedGameDto
import com.steamtracker.data.remote.PlayerSummaryDto
import com.steamtracker.data.remote.ProfileInput
import com.steamtracker.data.remote.SchemaAchievementDto
import com.steamtracker.data.remote.SteamApi
import com.steamtracker.data.remote.SteamException
import com.steamtracker.data.remote.StoreHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

sealed interface SyncState {
    data object Idle : SyncState
    data class Running(val done: Int, val total: Int) : SyncState
    data class Failed(val message: String) : SyncState
}

class SteamRepository(
    /** Talks to api.steampowered.com with the user's own key. */
    private val api: SteamApi,
    /** Talks to the sign-in helper, which adds the app owner's key; null when no helper is configured. */
    private val helperApi: SteamApi?,
    private val dao: SteamDao,
    private val accounts: AccountStore,
    /** App-lifetime scope so a sync survives screen changes. */
    private val scope: CoroutineScope,
    /** Settings › Sync health. */
    private val health: SyncHealthStore? = null,
    /** Called when a game reaches 100% (not on its first read), for the celebration. */
    private val onPerfected: ((Int) -> Unit)? = null,
    /** Keeps the live session's start across app restarts (game, start, last seen). */
    private val session: android.content.SharedPreferences? = null,
) {
    val account: StateFlow<Account?> = accounts.account

    /** Steam store (search only; no key). */
    private val store = SteamApi("https://store.steampowered.com")

    /** App id of the game the player is in right now (from the Steam profile), or null. */
    private val _nowPlaying = MutableStateFlow<Int?>(null)
    val nowPlaying: StateFlow<Int?> = _nowPlaying.asStateFlow()
    /** A session saved earlier (the app was closed while the game kept running) is picked up again. */
    private val _playingSince = MutableStateFlow(0L)
    /** When the current game session was first seen (0 when not playing), for the live timer. */
    val playingSince: StateFlow<Long> = _playingSince.asStateFlow()
    private fun setPlaying(id: Int?) {
        val now = System.currentTimeMillis()
        if (id != _nowPlaying.value) {
            // Same game as the saved session, seen running within the last few hours: the session
            // went on while the app was closed, so the timer keeps its start instead of going to 0.
            val savedId = session?.getInt("appId", -1) ?: -1
            val savedStart = session?.getLong("start", 0L) ?: 0L
            val savedSeen = session?.getLong("seen", 0L) ?: 0L
            _playingSince.value = when {
                id == null -> 0L
                id == savedId && savedStart > 0 && now - savedSeen < 3 * 3600_000L -> savedStart
                else -> now
            }
        }
        _nowPlaying.value = id
        session?.edit()?.apply {
            if (id == null) clear() else putInt("appId", id).putLong("start", _playingSince.value).putLong("seen", now)
        }?.apply()
        // Steam gives no last-played time for Steam Family games: stamp it while we see it running.
        if (id != null) scope.launch {
            dao.getGame(id)?.takeIf { it.shared }?.let { g ->
                dao.upsertGames(listOf(g.copy(lastPlayed = System.currentTimeMillis() / 1000)))
            }
        }
    }

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()
    private val syncMutex = Mutex()
    /** Games Steam only partly answered for during the current sync (for Sync health). */
    private val syncNotes = java.util.Collections.synchronizedList(mutableListOf<GameProblem>())
    private var syncJob: Job? = null

    /** Starts a background sync unless one is already running. */
    /** [quiet] syncs (the 30 s live refresh) don't show progress or errors. */
    fun startSync(full: Boolean = false, quiet: Boolean = false) {
        if (syncJob?.isActive == true) return
        syncJob = scope.launch { syncLibrary(full, quiet) }
    }

    /**
     * Quick sync while the app is on screen (every 30 s) and when it comes back, so "now playing",
     * new unlocks and "Recently played" stay live. Only changed and recent games are re-read.
     */
    fun syncIfStale(minAgeMs: Long = 30 * 1000L) {
        val account = accounts.account.value ?: return
        if (System.currentTimeMillis() - account.lastSync >= minAgeMs) startSync(quiet = true) else refreshNowPlaying()
    }

    /** Which game the player is in right now (null if none or unknown); also updates [nowPlaying]. */
    suspend fun fetchNowPlaying(): Int? {
        val account = accounts.account.value ?: return null
        val id = withApi(account.apiKey) { it.getPlayerSummary(account.apiKey, account.steamId) }.inGameAppId
        setPlaying(id)
        return id
    }

    /**
     * Re-reads one game's achievements and returns the ones unlocked since the last read. Returns
     * nothing the first time a game is read (so a fresh game doesn't announce old unlocks).
     */
    suspend fun checkNewUnlocks(appId: Int): List<Achievement> {
        val game = dao.getGame(appId)
        if (game == null) {
            syncLibrary(quiet = true) // a game not in the list yet (e.g. Steam Family): add it, announce from next time
            return emptyList()
        }
        if (game.totalAchievements < 0) {
            refreshGame(appId)
            return emptyList()
        }
        // Family games have no last-played time from Steam: remember that it's being played now.
        if (game.shared) dao.upsertGames(listOf(game.copy(lastPlayed = System.currentTimeMillis() / 1000)))
        val stored = dao.observeAchievements(appId).first()
        val before = stored.filter { it.achieved }.map { it.apiName }.toSet()
        // Cheap check first (one call): only the player's list. The full refresh (schema, worldwide %,
        // descriptions: 3-4 calls) runs only when something changed, instead of every 10 seconds.
        val account = accounts.account.value ?: return emptyList()
        val key = account.apiKey
        val player = withApi(key) { it.getPlayerAchievements(key, account.steamId, appId) }.orEmpty()
        val nowUnlocked = player.filter { it.achieved }.map { it.apiName }.toSet()
        if (nowUnlocked == before && player.size <= stored.size) return emptyList()
        refreshGame(appId).getOrThrow()
        return dao.observeAchievements(appId).first().filter { it.achieved && it.apiName !in before }
    }

    /** Asks Steam which game the player is in right now (one small call). Failures are ignored. */
    fun refreshNowPlaying() {
        val account = accounts.account.value ?: return
        scope.launch {
            runCatching { withApi(account.apiKey) { it.getPlayerSummary(account.apiKey, account.steamId) } }
                .onSuccess { setPlaying(it.inGameAppId) }
        }
    }

    fun observeLibrary() = dao.observeGamesWithAchievements()

    /** Every stored game, including ones not read yet and ones without achievements (Sync health). */
    suspend fun allStoredGames() = dao.getAllGames()

    /** Re-reads everything (Sync health › Refresh everything). */
    fun fullRefresh() = startSync(full = true)
    fun observeGame(appId: Int) = dao.observeGame(appId)
    fun observeAchievements(appId: Int) = dao.observeAchievements(appId)
    fun observeTotals() = dao.observeTotals()
    fun observeAllGameIds() = dao.observeGameIds().map { it.toSet() }
    fun observeRareCounts() = dao.observeRareCounts().map { list -> list.associate { it.appId to it.rare } }
    fun observeRarest(limit: Int = 25) = dao.observeRarestUnlocked(limit)
    fun observeRecent(limit: Int = 25) = dao.observeRecentUnlocks(limit)
    fun observeNextBest(limit: Int = 10) = dao.observeNextBest(limit)
    suspend fun searchAchievements(q: String) = dao.searchAchievements(q)
    fun observeAllUnlocks() = dao.observeAllUnlocks()
    suspend fun unlocksSince(since: Long) = dao.unlocksSince(since)
    suspend fun rareUnlocksSince(since: Long) = dao.rareUnlocksSince(since)
    /** Friends' names and pictures (cached 15 min), for search. Empty when they can't be read. */
    suspend fun friendList(): List<com.steamtracker.data.remote.PlayerSummaryDto> =
        runCatching { friends(accounts.account.value ?: return emptyList()) }.getOrDefault(emptyList())
    fun observeRarityPoints() = dao.observeRarityPoints()

    /** True when users can sign in with only their profile (no API key of their own). */
    val canSignInWithoutKey: Boolean get() = helperApi != null

    /**
     * Validates the profile (and the key, if one is given) against Steam and stores the account.
     * A blank [apiKey] signs in through the sign-in helper.
     */
    suspend fun signIn(profile: String, apiKey: String): Result<Account> = runCatching {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            require(helperApi != null) { "Enter your Steam Web API key." }
        } else {
            require(key.matches(Regex("[A-Fa-f0-9]{32}"))) { "An API key is 32 letters and digits (0-9, A-F)." }
        }
        val input = ProfileInput.parse(profile)
            ?: throw IllegalArgumentException("Enter a SteamID64, profile URL or custom URL name.")
        withApi(key) { steam ->
            val steamId = when (input) {
                is ProfileInput.Id64 -> input.id
                is ProfileInput.Vanity -> steam.resolveVanityUrl(key, input.name)
            }
            val summary = steam.getPlayerSummary(key, steamId)
            Account(summary.steamId, key, summary.personaName, summary.avatarUrl, summary.profileUrl)
        }.also(accounts::save)
    }

    /**
     * Runs [block] with the right client for [key]: the user's own key goes straight to Steam,
     * a blank key goes through the helper. Helper failures that would read as "your key is wrong"
     * are reported as the helper being unavailable instead.
     */
    private suspend fun <T> withApi(key: String, block: suspend (SteamApi) -> T): T {
        if (key.isNotEmpty()) return block(api)
        val helper = helperApi ?: throw SteamException.HelperUnavailable()
        return try {
            block(helper)
        } catch (e: SteamException.InvalidKey) {
            throw SteamException.HelperUnavailable()
        } catch (e: SteamException.Http) {
            if (e.code == 404 || e.code == 429 || e.code >= 500) throw SteamException.HelperUnavailable() else throw e
        }
    }

    private var friendCache: Pair<Long, List<PlayerSummaryDto>>? = null
    private val friendMutex = Mutex()

    private var activityCache: Pair<Long, List<FriendUnlock>>? = null

    /**
     * What friends unlocked lately: their recently played games (up to 2 each) and the achievements
     * they unlocked in the last 14 days, newest first. Kept for 10 minutes.
     */
    suspend fun friendActivity(force: Boolean = false): Result<List<FriendUnlock>> = runCatching {
        activityCache?.takeIf { !force && System.currentTimeMillis() - it.first < 10 * 60_000 }?.let { return@runCatching it.second }
        val account = accounts.account.value ?: error("Not signed in.")
        val key = account.apiKey
        val since = System.currentTimeMillis() / 1000 - 14 * 24 * 3600
        val permits = Semaphore(PARALLEL_REQUESTS)
        val schemas = HashMap<Int, Map<String, SchemaAchievementDto>>()
        val globals = HashMap<Int, Map<String, Double>>()
        val lock = Mutex()
        suspend fun schemaOf(appId: Int): Map<String, SchemaAchievementDto> {
            lock.withLock { schemas[appId] }?.let { return it }
            val m = runCatching { withApi(key) { it.getSchemaAchievements(key, appId) } }.getOrDefault(emptyList()).associateBy { it.apiName }
            val g = runCatching { api.getGlobalPercentages(appId) }.getOrDefault(emptyMap())
            lock.withLock { schemas[appId] = m; globals[appId] = g }
            return m
        }
        val list = coroutineScope {
            friends(account).take(30).map { f ->
                async {
                    permits.withPermit {
                        val recent = runCatching { withApi(key) { it.getRecentlyPlayedGames(key, f.steamId) } }.getOrDefault(emptyList()).take(2)
                        recent.flatMap { g ->
                            val unlocked = runCatching { withApi(key) { it.getPlayerAchievements(key, f.steamId, g.appId) } }.getOrNull().orEmpty()
                                .filter { it.achieved && it.unlockTime >= since }
                            if (unlocked.isEmpty()) return@flatMap emptyList()
                            val schema = schemaOf(g.appId)
                            unlocked.map { a ->
                                val s = schema[a.apiName]
                                FriendUnlock(
                                    friend = f.personaName, avatarUrl = f.avatarUrl, appId = g.appId, gameName = g.name,
                                    achievement = s?.displayName ?: a.apiName, iconUrl = s?.iconUrl.orEmpty(),
                                    percent = lock.withLock { globals[g.appId]?.get(a.apiName) } ?: -1.0, time = a.unlockTime,
                                )
                            }
                        }
                    }
                }
            }.awaitAll().flatten().sortedByDescending { it.time }.take(60)
        }
        activityCache = System.currentTimeMillis() to list
        list
    }

    /** The player's friends (names, avatars), kept for 15 minutes. */
    private suspend fun friends(account: Account): List<PlayerSummaryDto> = friendMutex.withLock {
        friendCache?.takeIf { System.currentTimeMillis() - it.first < 15 * 60_000 }?.let { return it.second }
        val key = account.apiKey
        val ids = try {
            withApi(key) { it.getFriendIds(key, account.steamId) }
        } catch (e: SteamException.HelperUnavailable) {
            // The sign-in service has no friends-list route: read the public friends page instead.
            runCatching { api.getFriendIdsFromProfile(account.steamId) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: throw FriendsException("Couldn't read your Steam friends. Check that your friends list is Public on Steam.")
        } catch (e: SteamException.Http) {
            if (e.code == 401 || e.code == 403) throw FriendsException("Your friends list is private on Steam. Set it to Public to compare.") else throw e
        }
        val list = ids.chunked(10).flatMap { chunk -> withApi(key) { it.getPlayerSummaries(key, chunk) } }
            .sortedBy { it.personaName.lowercase() }
        friendCache = System.currentTimeMillis() to list
        list
    }

    /**
     * Friends who own [appId] with their unlocks (api name to unlock time). Friends whose game
     * details are private, or who don't own it, are left out.
     */
    suspend fun friendsForGame(appId: Int): Result<List<FriendProgress>> = runCatching {
        val account = accounts.account.value ?: error("Not signed in.")
        val key = account.apiKey
        val permits = Semaphore(PARALLEL_REQUESTS)
        coroutineScope {
            friends(account).take(MAX_FRIENDS).map { f ->
                async {
                    permits.withPermit {
                        runCatching { withApi(key) { it.getPlayerAchievements(key, f.steamId, appId) } }.getOrNull()
                    }?.let { list ->
                        FriendProgress(f.steamId, f.personaName, f.avatarUrl, list.filter { it.achieved }.associate { it.apiName to it.unlockTime })
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    /** Switch to another saved Steam profile: its library is read from scratch. */
    suspend fun switchProfile(profile: Account) {
        syncJob?.cancel()
        syncJob?.join()
        // A sync started elsewhere (the watcher service) must finish before the library is wiped,
        // or it would write the old profile's games back.
        syncMutex.withLock {
            dao.clearAchievements()
            dao.clearGames()
            setPlaying(null)
            accounts.save(profile.copy(lastSync = 0))
        }
        startSync(full = true)
    }

    suspend fun signOut() {
        syncJob?.cancel()
        syncJob?.join()
        syncMutex.withLock {
            accounts.clear()
            dao.clearAchievements()
            dao.clearGames()
            setPlaying(null)
        }
        _syncState.value = SyncState.Idle
    }

    /**
     * Incremental library sync: refreshes the game list, then fetches achievements only for
     * games that are new or were played since their last fetch (or all when [full] is true).
     */
    suspend fun syncLibrary(full: Boolean = false, quiet: Boolean = false) {
        val account = accounts.account.value ?: return
        if (!syncMutex.tryLock()) return
        // Quiet syncs leave the visible state alone (no spinner, no progress card, no error banner).
        fun show(state: SyncState) { if (!quiet) _syncState.value = state }
        try {
            show(SyncState.Running(0, 0))
            val key = account.apiKey
            val summary = runCatching { withApi(key) { it.getPlayerSummary(key, account.steamId) } }.getOrNull()
            summary?.let { setPlaying(it.inGameAppId) }
            val owned = withApi(key) { it.getOwnedGames(key, account.steamId) }
            val ownedIds = owned.map { it.appId }.toSet()
            val existing = dao.getAllGames().associateBy { it.appId }

            // Steam Family games aren't "owned": pick up the ones played in the last two weeks.
            // Optional: an older sign-in helper doesn't forward this call, so failures are ignored.
            val recentShared = runCatching { withApi(key) { it.getRecentlyPlayedGames(key, account.steamId) } }
                .getOrDefault(emptyList())
                .filter { it.appId !in ownedIds }
                // Steam gives no last-played time for shared games: keep the time the app saw it being played
                // (set below while it runs), or else its newest unlock.
                .map { dto ->
                    val old = existing[dto.appId]
                    // Its playtime went up since the last sync: it was played since then, so it counts as
                    // played now (otherwise the home card stays on an older game).
                    val playedSince = old != null && old.playtimeMinutes in 0 until dto.playtimeMinutes
                    dto.copy(lastPlayed = if (playedSince) System.currentTimeMillis() / 1000 else old?.let { maxOf(it.lastPlayed, it.lastUnlockTime) } ?: 0)
                }
                .let { list ->
                    // The game being played right now, from Steam Family: Steam only lists it under
                    // "recently played" after a while, so add it straight away from the profile.
                    val id = summary?.inGameAppId
                    if (id == null || id in ownedIds) return@let list
                    val now = System.currentTimeMillis() / 1000
                    val playing = list.firstOrNull { it.appId == id }
                        ?: OwnedGameDto(id, summary?.inGameName.orEmpty().ifBlank { existing[id]?.name ?: "Game $id" }, existing[id]?.playtimeMinutes ?: 0, 0, existing[id]?.iconHash ?: "", true)
                    list.filter { it.appId != id } + playing.copy(lastPlayed = now)
                }
            val recentIds = recentShared.map { it.appId }.toSet()
            val keptShared = existing.values.filter { it.shared && it.appId !in ownedIds }.map { it.appId }

            dao.upsertGames(
                owned.map { dto -> mergeGame(dto, existing[dto.appId]) } +
                    recentShared.map { dto -> mergeGame(dto, existing[dto.appId], shared = true) },
            )
            dao.deleteGamesNotIn((ownedIds + recentShared.map { it.appId } + keptShared).toList())
            dao.deleteOrphanAchievements()

            val stale = { dto: OwnedGameDto ->
                val old = existing[dto.appId]
                full || old == null || old.totalAchievements < 0 || old.syncedLastPlayed != dto.lastPlayed
            }
            // Shared games: re-read when new, or when Steam's playtime for them went up.
            val sharedStale = { dto: OwnedGameDto ->
                val old = existing[dto.appId]
                full || old == null || old.totalAchievements < 0 || old.syncedLastPlayed < 0 || old.playtimeMinutes != dto.playtimeMinutes
            }
            // Always re-read the game being played and the two most recent ones: Steam only updates
            // "last played" when a session ends, so new unlocks would otherwise wait until you quit.
            val live = buildSet {
                _nowPlaying.value?.let(::add)
                (owned + recentShared).sortedByDescending { maxOf(it.lastPlayed, existing[it.appId]?.lastUnlockTime ?: 0) }
                    .take(2).forEach { add(it.appId) }
            }
            val toFetch = owned.filter { it.hasStats && (stale(it) || it.appId in live) } +
                recentShared.filter { sharedStale(it) || it.appId in live } +
                // A full refresh also re-reads shared games added by hand.
                (if (full) keptShared.filter { it !in recentIds }.mapNotNull { existing[it]?.toDto() } else emptyList())
            var done = 0
            syncNotes.clear()
            val problems = java.util.Collections.synchronizedList(mutableListOf<GameProblem>())
            val progressLock = Mutex()
            show(SyncState.Running(0, toFetch.size))
            val permits = Semaphore(PARALLEL_REQUESTS)
            // One game failing no longer stops the others (it is read again on the next sync).
            var firstError: Exception? = null
            var failed = 0
            coroutineScope {
                toFetch.map { dto ->
                    async {
                        try {
                            permits.withPermit { fetchGameAchievements(account, dto) }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            progressLock.withLock { failed++; if (firstError == null) firstError = e }
                            problems += GameProblem(dto.appId, dto.name, e.userMessage())
                        }
                        progressLock.withLock {
                            done++
                            show(SyncState.Running(done, toFetch.size))
                        }
                    }
                }.awaitAll()
            }
            // Only a sync where every game failed counts as failed (e.g. no connection).
            firstError?.let { if (failed == toFetch.size) throw it }
            // Save against the account as it is now: if the user signed out or switched profile while
            // this sync ran (e.g. one started by the watcher service), don't bring the old one back.
            accounts.account.value?.takeIf { it.steamId == account.steamId }?.let { accounts.save(it.copy(lastSync = System.currentTimeMillis())) }
            if (toFetch.isEmpty()) health?.setOffline(false)
            else health?.save(
                com.steamtracker.data.health.SyncReport(
                    at = System.currentTimeMillis(), checked = toFetch.size, read = toFetch.size - failed,
                    problems = problems.toList() + syncNotes.toList(), offline = false, error = null,
                ),
            )
            show(SyncState.Idle)
        } catch (e: kotlinx.coroutines.CancellationException) {
            show(SyncState.Idle)
            throw e
        } catch (e: Exception) {
            // Can't reach Steam: the saved library stays on screen, marked offline.
            health?.setOffline(e is SteamException.Network || e.cause is java.io.IOException, e.userMessage())
            show(SyncState.Failed(e.userMessage()))
        } finally {
            syncMutex.unlock()
        }
    }

    /** Re-fetches one game's achievements (pull-to-refresh on the game screen). */
    suspend fun refreshGame(appId: Int): Result<Unit> = runCatching {
        val account = accounts.account.value ?: return@runCatching
        val game = dao.getGame(appId) ?: return@runCatching
        fetchGameAchievements(
            account,
            OwnedGameDto(game.appId, game.name, game.playtimeMinutes, game.lastPlayed, game.iconHash, true),
        )
    }

    /**
     * Adds a Steam Family game the user has played (Steam's API lists only owned games).
     * Fails with a readable message when the game has no achievements or no data on this profile.
     */
    suspend fun addSharedGame(hit: StoreHit): Result<Unit> = runCatching {
        val account = accounts.account.value ?: error("Not signed in.")
        val key = account.apiKey
        if ((dao.getGame(hit.appId)?.totalAchievements ?: 0) > 0) return@runCatching
        val schema = withApi(key) { it.getSchemaAchievements(key, hit.appId) }
            .ifEmpty { runCatching { api.getClientAchievements(hit.appId) }.getOrDefault(emptyList()) }
        require(schema.isNotEmpty()) { "${hit.name} has no Steam achievements." }
        // A family game with nothing unlocked yet may have no player list on Steam: add it at 0.
        val player = runCatching { withApi(key) { it.getPlayerAchievements(key, account.steamId, hit.appId) } }.getOrNull().orEmpty()
        val lastUnlock = player.filter { it.achieved }.maxOfOrNull { it.unlockTime } ?: 0
        val dto = OwnedGameDto(hit.appId, hit.name, 0, maxOf(lastUnlock, System.currentTimeMillis() / 1000), "", true)
        dao.upsertGames(listOf(mergeGame(dto, null, shared = true)))
        fetchGameAchievements(account, dto)
    }

    /** Removes a shared game that was added to the list. Owned games come back on the next sync. */
    suspend fun removeGame(appId: Int) {
        dao.deleteGame(appId)
        dao.deleteOrphanAchievements()
    }

    suspend fun searchStore(term: String): Result<List<StoreHit>> = runCatching { store.searchStore(term) }

    private fun Game.toDto() = OwnedGameDto(appId, name, playtimeMinutes, lastPlayed, iconHash, true)

    private fun mergeGame(dto: OwnedGameDto, old: Game?, shared: Boolean = false) = Game(
        appId = dto.appId,
        name = dto.name,
        playtimeMinutes = dto.playtimeMinutes,
        lastPlayed = dto.lastPlayed,
        iconHash = dto.iconHash,
        totalAchievements = old?.totalAchievements ?: -1,
        unlockedAchievements = old?.unlockedAchievements ?: 0,
        syncedLastPlayed = old?.syncedLastPlayed ?: -1,
        lastUnlockTime = old?.lastUnlockTime ?: 0,
        shared = shared,
    )

    private suspend fun fetchGameAchievements(account: Account, dto: OwnedGameDto) {
        val key = account.apiKey
        // Some games come back empty from GetSchemaForGame; the Steam client's own list has them.
        var client: List<SchemaAchievementDto>? = null
        val schema = withApi(key) { it.getSchemaAchievements(key, dto.appId) }.ifEmpty {
            runCatching { api.getClientAchievements(dto.appId) }.getOrDefault(emptyList()).also { client = it }
        }
        val before = dao.getGame(dto.appId)
        // Steam sometimes refuses one game's player list (e.g. some Steam Family games). A game that
        // was never read still shows (0 unlocked) and is read again next time; a known game keeps its data.
        var playerFailed = false
        val player = if (schema.isEmpty()) emptyList()
        else try {
            withApi(key) { it.getPlayerAchievements(key, account.steamId, dto.appId) }.orEmpty()
        } catch (e: SteamException) {
            if (before != null && before.totalAchievements > 0) throw e
            playerFailed = true
            syncNotes += GameProblem(dto.appId, dto.name, "Steam refused your achievement list for this game (${e.userMessage()}). Shown as 0 unlocked; tried again next sync.")
            emptyList()
        }
        // Global percentages need no key, so they always go straight to Steam.
        val global = if (schema.isEmpty()) emptyMap()
        else runCatching { api.getGlobalPercentages(dto.appId) }.getOrDefault(emptyMap())

        val playerByName = player.associateBy { it.apiName }
        // Hidden achievements: the schema has no description and the player list often doesn't
        // either; the Steam client's own list does. Only asked when something is still missing.
        val missing = schema.any { it.description.isBlank() && playerByName[it.apiName]?.description.isNullOrBlank() }
        val clientText = if (!missing) emptyMap()
        else (client ?: runCatching { api.getClientAchievements(dto.appId) }.getOrDefault(emptyList()))
            .filter { it.description.isNotBlank() }.associate { it.apiName to it.description }
        val achievements = schema.map { s ->
            val p = playerByName[s.apiName]
            Achievement(
                appId = dto.appId,
                apiName = s.apiName,
                displayName = s.displayName,
                // Hidden achievements have no description in the schema; the player list has it.
                description = s.description.ifBlank { p?.description.orEmpty() }.ifBlank { clientText[s.apiName].orEmpty() },
                hidden = s.hidden,
                iconUrl = s.iconUrl,
                iconGrayUrl = s.iconGrayUrl,
                achieved = p?.achieved == true,
                unlockTime = p?.unlockTime ?: 0,
                globalPercent = global[s.apiName] ?: -1.0,
            )
        }
        dao.replaceAchievements(dto.appId, achievements)
        val current = dao.getGame(dto.appId) ?: mergeGame(dto, null)
        val newest = achievements.maxOfOrNull { it.unlockTime } ?: 0
        // Just finished: celebrate (only when the game was already known and not yet perfect).
        val wasPerfect = current.totalAchievements > 0 && current.unlockedAchievements >= current.totalAchievements
        if (!playerFailed && current.totalAchievements > 0 && !wasPerfect && achievements.isNotEmpty() && achievements.all { it.achieved }) {
            onPerfected?.invoke(dto.appId)
        }
        dao.upsertGames(
            listOf(
                current.copy(
                    totalAchievements = achievements.size,
                    unlockedAchievements = achievements.count { it.achieved },
                    syncedLastPlayed = if (playerFailed) -1 else dto.lastPlayed,
                    lastUnlockTime = newest,
                    // Steam has no last-played time for shared games; their newest unlock stands in for it.
                    lastPlayed = if (current.shared) maxOf(current.lastPlayed, newest) else current.lastPlayed,
                )
            )
        )
    }

    private companion object {
        const val PARALLEL_REQUESTS = 6
        /** Friends checked per game (each is one Steam call). */
        const val MAX_FRIENDS = 60
    }
}

fun Throwable.userMessage(): String = when (this) {
    is SteamException, is IllegalArgumentException, is FriendsException -> message ?: "Something went wrong."
    else -> "Something went wrong: ${message ?: javaClass.simpleName}"
}

/** A friend's unlocks in one game. */
data class FriendProgress(val steamId: String, val name: String, val avatarUrl: String, val unlocked: Map<String, Long>)

class FriendsException(message: String) : Exception(message)

/** One achievement a friend unlocked recently. */
data class FriendUnlock(
    val friend: String,
    val avatarUrl: String,
    val appId: Int,
    val gameName: String,
    val achievement: String,
    val iconUrl: String,
    val percent: Double,
    val time: Long,
)
