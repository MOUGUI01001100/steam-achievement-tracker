package com.steamtracker.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Failures surfaced to the UI with a user-readable message. */
sealed class SteamException(message: String) : Exception(message) {
    class InvalidKey : SteamException("The Steam Web API key was rejected. Check it and try again.")
    class HelperUnavailable : SteamException(
        "Steam Tracker's sign-in service isn't working right now. Try again later, or add your own API key.",
    )
    class ProfileNotFound : SteamException("No Steam profile matches that ID or URL.")
    class PrivateProfile : SteamException("Your Steam profile's game details are private. Set them to Public in Steam privacy settings.")
    class Network(cause: Throwable) : SteamException("Couldn't reach Steam: ${cause.message ?: "network error"}")
    class Http(val code: Int) : SteamException("Steam returned an error (HTTP $code).")
    /** A captive portal, proxy error page or cut-off download instead of Steam's JSON. */
    class BadResponse : SteamException("Steam sent an answer the app couldn't read. Check your connection and try again.")
}

/** [inGameAppId] is set while the player is in a game (public profile), from Steam's "gameid". */
data class PlayerSummaryDto(val steamId: String, val personaName: String, val avatarUrl: String, val profileUrl: String, val inGameAppId: Int? = null, val inGameName: String = "")

data class OwnedGameDto(
    val appId: Int,
    val name: String,
    val playtimeMinutes: Int,
    val lastPlayed: Long,
    val iconHash: String,
    val hasStats: Boolean,
)

data class SchemaAchievementDto(
    val apiName: String,
    val displayName: String,
    val description: String,
    val hidden: Boolean,
    val iconUrl: String,
    val iconGrayUrl: String,
)

/** A Steam store search result. */
data class StoreHit(val appId: Int, val name: String, val imageUrl: String)

/** [description] comes with `l=english`; Steam includes it even for hidden achievements. */
data class PlayerAchievementDto(val apiName: String, val achieved: Boolean, val unlockTime: Long, val description: String = "")

/**
 * Minimal Steam Web API client (HttpURLConnection + org.json, no extra dependencies).
 * Docs: https://developer.valvesoftware.com/wiki/Steam_Web_API
 */
class SteamApi(private val baseUrl: String = "https://api.steampowered.com") {

    suspend fun resolveVanityUrl(key: String, vanity: String): String {
        val json = get("/ISteamUser/ResolveVanityURL/v1/", "key" to key, "vanityurl" to vanity)
        val response = json.getJSONObject("response")
        if (response.optInt("success") != 1) throw SteamException.ProfileNotFound()
        return response.getString("steamid")
    }

    suspend fun getPlayerSummary(key: String, steamId: String): PlayerSummaryDto {
        val json = get("/ISteamUser/GetPlayerSummaries/v2/", "key" to key, "steamids" to steamId)
        val players = json.getJSONObject("response").optJSONArray("players")
        val p = players?.optJSONObject(0) ?: throw SteamException.ProfileNotFound()
        return PlayerSummaryDto(
            steamId = p.getString("steamid"),
            personaName = p.optString("personaname"),
            avatarUrl = p.optString("avatarfull"),
            profileUrl = p.optString("profileurl"),
            inGameAppId = p.optString("gameid").toIntOrNull(),
            inGameName = p.optString("gameextrainfo"),
        )
    }

    suspend fun getOwnedGames(key: String, steamId: String): List<OwnedGameDto> {
        val json = get(
            "/IPlayerService/GetOwnedGames/v1/",
            "key" to key, "steamid" to steamId,
            "include_appinfo" to "1", "include_played_free_games" to "1",
        )
        val response = json.optJSONObject("response") ?: JSONObject()
        // A private "game details" setting returns an empty response object.
        val games = response.optJSONArray("games") ?: if (response.has("game_count")) JSONArray() else throw SteamException.PrivateProfile()
        return games.objects().map {
            OwnedGameDto(
                appId = it.getInt("appid"),
                name = it.optString("name", "App ${it.getInt("appid")}"),
                playtimeMinutes = it.optInt("playtime_forever"),
                lastPlayed = it.optLong("rtime_last_played"),
                iconHash = it.optString("img_icon_url"),
                hasStats = it.optBoolean("has_community_visible_stats", true),
            )
        }
    }

    /**
     * Games played in the last two weeks. Unlike [getOwnedGames] this also lists Steam Family
     * (shared) games. No last-played time: callers use playtime changes instead.
     */
    suspend fun getRecentlyPlayedGames(key: String, steamId: String): List<OwnedGameDto> {
        val json = get("/IPlayerService/GetRecentlyPlayedGames/v1/", "key" to key, "steamid" to steamId, "count" to "0")
        val games = json.optJSONObject("response")?.optJSONArray("games") ?: return emptyList()
        return games.objects().map {
            OwnedGameDto(
                appId = it.getInt("appid"),
                name = it.optString("name", "App ${it.getInt("appid")}"),
                playtimeMinutes = it.optInt("playtime_forever"),
                lastPlayed = 0,
                iconHash = it.optString("img_icon_url"),
                hasStats = true,
            )
        }
    }

    /** Steam store search (no key). Use with a client whose base URL is the store. */
    suspend fun searchStore(term: String): List<StoreHit> {
        val json = get("/api/storesearch/", "term" to term, "l" to "english", "cc" to "US")
        val items = json.optJSONArray("items") ?: return emptyList()
        return items.objects()
            .filter { it.optString("type", "app") == "app" }
            .map { StoreHit(it.getInt("id"), it.optString("name"), it.optString("tiny_image")) }
    }

    suspend fun getSchemaAchievements(key: String, appId: Int): List<SchemaAchievementDto> {
        val json = get("/ISteamUserStats/GetSchemaForGame/v2/", "key" to key, "appid" to appId.toString(), "l" to "english")
        val list = json.optJSONObject("game")?.optJSONObject("availableGameStats")?.optJSONArray("achievements") ?: return emptyList()
        return list.objects().map {
            SchemaAchievementDto(
                apiName = it.getString("name"),
                displayName = it.optString("displayName", it.getString("name")),
                description = it.optString("description"),
                hidden = it.optInt("hidden") == 1,
                iconUrl = it.optString("icon"),
                iconGrayUrl = it.optString("icongray"),
            )
        }
    }

    /**
     * The game's achievements as the Steam client lists them (no key). Includes the descriptions of
     * hidden achievements, which GetSchemaForGame leaves empty, and works for some games whose
     * GetSchemaForGame comes back empty.
     */
    suspend fun getClientAchievements(appId: Int): List<SchemaAchievementDto> {
        val json = get("/IPlayerService/GetGameAchievements/v1/", "appid" to appId.toString(), "language" to "english")
        val list = json.optJSONObject("response")?.optJSONArray("achievements") ?: return emptyList()
        val cdn = "https://cdn.akamai.steamstatic.com/steamcommunity/public/images/apps/$appId/"
        fun img(name: String) = if (name.isBlank()) "" else if (name.startsWith("http")) name else cdn + name
        return list.objects().filter { it.optString("internal_name").isNotBlank() }.map {
            SchemaAchievementDto(
                apiName = it.getString("internal_name"),
                displayName = it.optString("localized_name").ifBlank { it.getString("internal_name") },
                description = it.optString("localized_desc"),
                hidden = it.optBoolean("hidden"),
                iconUrl = img(it.optString("icon")),
                iconGrayUrl = img(it.optString("icon_gray")),
            )
        }
    }

    /** Steam IDs of the player's friends (needs a public friends list; Steam answers 401 otherwise). */
    suspend fun getFriendIds(key: String, steamId: String): List<String> {
        val json = get("/ISteamUser/GetFriendList/v1/", "key" to key, "steamid" to steamId, "relationship" to "friend")
        val list = json.optJSONObject("friendslist")?.optJSONArray("friends") ?: return emptyList()
        return list.objects().map { it.optString("steamid") }.filter { it.isNotBlank() }
    }

    /**
     * Friends' Steam IDs read from the public friends page on steamcommunity.com (no key needed).
     * Used when the sign-in service has no friends-list route. Empty if the list is private.
     */
    suspend fun getFriendIdsFromProfile(steamId: String): List<String> = withContext(Dispatchers.IO) {
        val conn = (URL("https://steamcommunity.com/profiles/$steamId/friends/").openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) SteamTracker")
            setRequestProperty("Accept-Language", "en")
        }
        try {
            val code = try { conn.responseCode } catch (e: IOException) { throw SteamException.Network(e) }
            if (code !in 200..299) throw SteamException.Http(code)
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            Regex("data-steamid=\"(7656\\d{13})\"").findAll(html).map { it.groupValues[1] }
                .filter { it != steamId }.distinct().toList()
        } finally {
            conn.disconnect()
        }
    }

    /** Names and avatars for up to ~10 Steam IDs at a time. */
    suspend fun getPlayerSummaries(key: String, steamIds: List<String>): List<PlayerSummaryDto> {
        val json = get("/ISteamUser/GetPlayerSummaries/v2/", "key" to key, "steamids" to steamIds.joinToString(","))
        val players = json.optJSONObject("response")?.optJSONArray("players") ?: return emptyList()
        return players.objects().map {
            PlayerSummaryDto(it.getString("steamid"), it.optString("personaname"), it.optString("avatarfull"), it.optString("profileurl"))
        }
    }

    /** Returns null when the game has no achievements for this player (Steam answers HTTP 400). */
    suspend fun getPlayerAchievements(key: String, steamId: String, appId: Int): List<PlayerAchievementDto>? {
        val json = try {
            get("/ISteamUserStats/GetPlayerAchievements/v1/", "key" to key, "steamid" to steamId, "appid" to appId.toString(), "l" to "english")
        } catch (e: SteamException.Http) {
            if (e.code == 400) return null else throw e
        }
        val stats = json.optJSONObject("playerstats") ?: return null
        if (!stats.optBoolean("success", true)) {
            if (stats.optString("error").contains("not public", ignoreCase = true)) throw SteamException.PrivateProfile()
            return null
        }
        return stats.optJSONArray("achievements")?.objects()?.map {
            PlayerAchievementDto(it.getString("apiname"), it.optInt("achieved") == 1, it.optLong("unlocktime"), it.optString("description"))
        }.orEmpty()
    }

    /** Global unlock percentages keyed by achievement API name. No API key required. */
    suspend fun getGlobalPercentages(appId: Int): Map<String, Double> {
        val json = get("/ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/", "gameid" to appId.toString())
        val list = json.optJSONObject("achievementpercentages")?.optJSONArray("achievements") ?: return emptyMap()
        // "percent" is a number in older responses and a string in newer ones; optDouble handles both.
        return list.objects().associate { it.getString("name") to it.optDouble("percent", -1.0) }
    }

    private suspend fun get(path: String, vararg params: Pair<String, String>): JSONObject = withContext(Dispatchers.IO) {
        // A blank key means "no key": the sign-in helper (proxy) adds its own.
        val query = params.filterNot { (k, v) -> k == "key" && v.isBlank() }
            .joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val conn = try {
            (URL("$baseUrl$path?$query").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
            }
        } catch (e: IOException) {
            throw SteamException.Network(e)
        }
        try {
            val code = try { conn.responseCode } catch (e: IOException) { throw SteamException.Network(e) }
            when {
                code == 401 || code == 403 -> {
                    val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (body.contains("not public", ignoreCase = true)) throw SteamException.PrivateProfile()
                    throw SteamException.InvalidKey()
                }
                code == 400 -> {
                    val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (body.contains("not public", ignoreCase = true)) throw SteamException.PrivateProfile()
                    throw SteamException.Http(code)
                }
                code !in 200..299 -> throw SteamException.Http(code)
            }
            val body = try { conn.inputStream.bufferedReader().use { it.readText() } } catch (e: IOException) { throw SteamException.Network(e) }
            try { JSONObject(body.ifBlank { "{}" }) } catch (e: org.json.JSONException) { throw SteamException.BadResponse() }
        } finally {
            conn.disconnect()
        }
    }
}

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

/** Accepts a SteamID64, a profile URL (/profiles/ or /id/), or a bare custom URL name. */
sealed interface ProfileInput {
    data class Id64(val id: String) : ProfileInput
    data class Vanity(val name: String) : ProfileInput

    companion object {
        fun parse(raw: String): ProfileInput? {
            val s = raw.trim().trimEnd('/')
            if (s.isEmpty()) return null
            Regex("""/profiles/(\d{17})""").find(s)?.let { return Id64(it.groupValues[1]) }
            Regex("""/id/([^/?#]+)""").find(s)?.let { return Vanity(it.groupValues[1]) }
            if (s.matches(Regex("""\d{17}"""))) return Id64(s)
            if (s.matches(Regex("""[A-Za-z0-9_-]{2,32}"""))) return Vanity(s)
            return null
        }
    }
}
