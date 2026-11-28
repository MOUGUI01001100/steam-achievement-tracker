package com.steamtracker.data

import com.steamtracker.data.account.Account
import com.steamtracker.data.account.AccountStore
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.SteamDao
import com.steamtracker.data.remote.OwnedGameDto
import com.steamtracker.data.remote.ProfileInput
import com.steamtracker.data.remote.SteamApi
import com.steamtracker.data.remote.SteamException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
) {
    val account: StateFlow<Account?> = accounts.account

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()
    private val syncMutex = Mutex()
    private var syncJob: Job? = null

    /** Starts a background sync unless one is already running. */
    fun startSync(full: Boolean = false) {
        if (syncJob?.isActive == true) return
        syncJob = scope.launch { syncLibrary(full) }
    }

    fun observeLibrary() = dao.observeGamesWithAchievements()
    fun observeGame(appId: Int) = dao.observeGame(appId)
    fun observeAchievements(appId: Int) = dao.observeAchievements(appId)
    fun observeTotals() = dao.observeTotals()
    fun observeRarest(limit: Int = 25) = dao.observeRarestUnlocked(limit)
    fun observeRecent(limit: Int = 25) = dao.observeRecentUnlocks(limit)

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

    suspend fun signOut() {
        syncJob?.cancel()
        syncJob?.join()
        accounts.clear()
        dao.clearAchievements()
        dao.clearGames()
        _syncState.value = SyncState.Idle
    }

    /**
     * Incremental library sync: refreshes the game list, then fetches achievements only for
     * games that are new or were played since their last fetch (or all when [full] is true).
     */
    suspend fun syncLibrary(full: Boolean = false) {
        val account = accounts.account.value ?: return
        if (!syncMutex.tryLock()) return
        try {
            _syncState.value = SyncState.Running(0, 0)
            val owned = withApi(account.apiKey) { it.getOwnedGames(account.apiKey, account.steamId) }
            val existing = dao.getAllGames().associateBy { it.appId }

            dao.upsertGames(owned.map { dto -> mergeGame(dto, existing[dto.appId]) })
            dao.deleteGamesNotIn(owned.map { it.appId })
            dao.deleteOrphanAchievements()

            val toFetch = owned.filter { dto ->
                val old = existing[dto.appId]
                dto.hasStats && (full || old == null || old.totalAchievements < 0 || old.syncedLastPlayed != dto.lastPlayed)
            }
            var done = 0
            val progressLock = Mutex()
            _syncState.value = SyncState.Running(0, toFetch.size)
            val permits = Semaphore(PARALLEL_REQUESTS)
            coroutineScope {
                toFetch.map { dto ->
                    async {
                        permits.withPermit { fetchGameAchievements(account, dto) }
                        progressLock.withLock {
                            done++
                            _syncState.value = SyncState.Running(done, toFetch.size)
                        }
                    }
                }.awaitAll()
            }
            accounts.save(account.copy(lastSync = System.currentTimeMillis()))
            _syncState.value = SyncState.Idle
        } catch (e: kotlinx.coroutines.CancellationException) {
            _syncState.value = SyncState.Idle
            throw e
        } catch (e: Exception) {
            _syncState.value = SyncState.Failed(e.userMessage())
        } finally {
            syncMutex.unlock()
        }
    }

    /** Re-fetches one game's achievements (pull-to-refresh on the game screen). */
    suspend fun refreshGame(appId: Int): Result<Unit> = runCatching {
        val account = accounts.account.value ?: return@runCatching
        val game = dao.getAllGames().firstOrNull { it.appId == appId } ?: return@runCatching
        fetchGameAchievements(
            account,
            OwnedGameDto(game.appId, game.name, game.playtimeMinutes, game.lastPlayed, game.iconHash, true),
        )
    }

    private fun mergeGame(dto: OwnedGameDto, old: Game?) = Game(
        appId = dto.appId,
        name = dto.name,
        playtimeMinutes = dto.playtimeMinutes,
        lastPlayed = dto.lastPlayed,
        iconHash = dto.iconHash,
        totalAchievements = old?.totalAchievements ?: -1,
        unlockedAchievements = old?.unlockedAchievements ?: 0,
        syncedLastPlayed = old?.syncedLastPlayed ?: -1,
        lastUnlockTime = old?.lastUnlockTime ?: 0,
    )

    private suspend fun fetchGameAchievements(account: Account, dto: OwnedGameDto) {
        val key = account.apiKey
        val schema = withApi(key) { it.getSchemaAchievements(key, dto.appId) }
        val player = if (schema.isEmpty()) emptyList()
        else withApi(key) { it.getPlayerAchievements(key, account.steamId, dto.appId) }.orEmpty()
        // Global percentages need no key, so they always go straight to Steam.
        val global = if (schema.isEmpty()) emptyMap()
        else runCatching { api.getGlobalPercentages(dto.appId) }.getOrDefault(emptyMap())

        val playerByName = player.associateBy { it.apiName }
        val achievements = schema.map { s ->
            val p = playerByName[s.apiName]
            Achievement(
                appId = dto.appId,
                apiName = s.apiName,
                displayName = s.displayName,
                description = s.description,
                hidden = s.hidden,
                iconUrl = s.iconUrl,
                iconGrayUrl = s.iconGrayUrl,
                achieved = p?.achieved == true,
                unlockTime = p?.unlockTime ?: 0,
                globalPercent = global[s.apiName] ?: -1.0,
            )
        }
        dao.replaceAchievements(dto.appId, achievements)
        val current = dao.getAllGames().firstOrNull { it.appId == dto.appId } ?: mergeGame(dto, null)
        dao.upsertGames(
            listOf(
                current.copy(
                    totalAchievements = achievements.size,
                    unlockedAchievements = achievements.count { it.achieved },
                    syncedLastPlayed = dto.lastPlayed,
                    lastUnlockTime = achievements.maxOfOrNull { it.unlockTime } ?: 0,
                )
            )
        )
    }

    private companion object {
        const val PARALLEL_REQUESTS = 6
    }
}

fun Throwable.userMessage(): String = when (this) {
    is SteamException, is IllegalArgumentException -> message ?: "Something went wrong."
    else -> "Something went wrong: ${message ?: javaClass.simpleName}"
}
