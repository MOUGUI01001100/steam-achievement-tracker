# Sign-in helper (Cloudflare Worker)

Lets users sign in with only their Steam ID, custom URL or profile URL. The app sends Steam
requests to this Worker, and the Worker adds **your** Steam Web API key. The key lives only in
Cloudflare as a secret, never in the app or in this repository.

## One-time setup (about 5 minutes, free)

1. Sign in to https://dash.cloudflare.com (a free account is enough).
2. **Workers & Pages** → **Create** → **Create Worker** → name it `steam-tracker-proxy` → **Deploy**.
3. **Edit code**, replace everything with the contents of `proxy/worker.js`, then **Deploy**.
4. Worker → **Settings** → **Variables and Secrets** → **Add** → type **Secret**,
   name `STEAM_API_KEY`, value = your key from https://steamcommunity.com/dev/apikey → **Deploy**.
5. Copy the Worker's address, e.g. `https://steam-tracker-proxy.YOUR-NAME.workers.dev`.
6. GitHub repo → **Settings** → **Secrets and variables** → **Actions** → **Variables** tab →
   **New repository variable**: name `STEAM_PROXY_URL`, value = that address (no trailing `/`).

The next release build reads `STEAM_PROXY_URL`. Without it, the app still works, but asks every user
for their own API key, as in 1.0.0.

## Check it works

Open `https://YOUR-WORKER-ADDRESS/ISteamUser/ResolveVanityURL/v1/?vanityurl=gabelogannewell` in a
browser: it should show `"success":1` and a `steamid`.

## Limits

- All users share your key's Steam limit (about 100,000 calls a day). Schemas are cached for a day
  to save calls. Users who enter their own key in the app (Advanced) skip the Worker entirely.
- Only the six Steam methods the app uses are forwarded (GetRecentlyPlayedGames added in 1.13.0 for family-shared games).
