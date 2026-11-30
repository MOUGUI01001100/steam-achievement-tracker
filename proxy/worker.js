// Steam Tracker sign-in helper (Cloudflare Worker).
//
// Lets people use the app with only their Steam ID / profile URL: the app calls this Worker,
// and the Worker calls the Steam Web API with YOUR key, which is stored as the Worker secret
// STEAM_API_KEY and never appears in the app or in this repository.
//
// Only the seven Steam methods the app needs are forwarded; everything else gets 404.
// Game schemas (achievement names/icons) are cached for a day to save your key's daily quota.

const STEAM = "https://api.steampowered.com";

/** path -> allowed query parameters (anything else is dropped) and cache time in seconds. */
const ROUTES = {
  "/ISteamUser/ResolveVanityURL/v1/": { params: ["vanityurl"], ttl: 3600 },
  "/ISteamUser/GetPlayerSummaries/v2/": { params: ["steamids"], ttl: 10 },
  "/IPlayerService/GetOwnedGames/v1/": {
    params: ["steamid", "include_appinfo", "include_played_free_games"],
    ttl: 10,
  },
  // Lists Steam Family (shared) games played in the last two weeks; GetOwnedGames doesn't.
  "/IPlayerService/GetRecentlyPlayedGames/v1/": { params: ["steamid", "count"], ttl: 10 },
  "/ISteamUserStats/GetSchemaForGame/v2/": { params: ["appid", "l"], ttl: 86400 },
  "/ISteamUserStats/GetPlayerAchievements/v1/": { params: ["steamid", "appid", "l"], ttl: 5 },
  // Friend comparison on the game page.
  "/ISteamUser/GetFriendList/v1/": { params: ["steamid", "relationship"], ttl: 600 },
};

export default {
  async fetch(request, env, ctx) {
    if (request.method !== "GET") return text("Method not allowed", 405);
    if (!env.STEAM_API_KEY) return text("STEAM_API_KEY secret is not set on this Worker", 500);

    const url = new URL(request.url);
    const route = ROUTES[url.pathname];
    if (!route) return text("Not found", 404);

    // Rebuild the query from allowed parameters only, then add the key.
    const query = new URLSearchParams();
    for (const name of route.params) {
      const value = url.searchParams.get(name);
      if (value !== null) {
        if (value.length > 200) return text("Bad request", 400);
        query.set(name, value);
      }
    }

    // Cache key without the Steam key, so the key never ends up in the cache.
    const cacheKey = new Request(`https://cache.steam-tracker${url.pathname}?${query}`);
    const cache = caches.default;
    const cached = await cache.match(cacheKey);
    if (cached) return cached;

    query.set("key", env.STEAM_API_KEY);
    let upstream;
    try {
      upstream = await fetch(`${STEAM}${url.pathname}?${query}`, {
        headers: { Accept: "application/json" },
      });
    } catch {
      return text("Couldn't reach Steam", 502);
    }

    const body = await upstream.text();
    const response = new Response(body, {
      status: upstream.status,
      headers: {
        "Content-Type": upstream.headers.get("Content-Type") || "application/json",
        "Cache-Control": `public, max-age=${route.ttl}`,
      },
    });
    if (upstream.ok) ctx.waitUntil(cache.put(cacheKey, response.clone()));
    return response;
  },
};

function text(message, status) {
  return new Response(message, { status, headers: { "Content-Type": "text/plain" } });
}
