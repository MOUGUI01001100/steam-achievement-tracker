# Project State

Steam Achievement Tracker: native Android app, built entirely via GitHub Actions (no local Android Studio).

## Stack
| Item | Value |
|---|---|
| Package / applicationId | `com.steamtracker` |
| minSdk / target / compile | 31 / 35 / 35 |
| Version | `appVersion` in `app/build.gradle.kts` (versionCode derived: 1.2.3 → 10203) |
| Language / UI | Kotlin 2.1.20, Jetpack Compose (BOM 2025.05.00), Material 3 |
| Build | Gradle 8.14.3 wrapper, AGP 8.9.1, Kotlin DSL, version catalog (`gradle/libs.versions.toml`) |
| Architecture | MVVM (lifecycle-viewmodel-compose 2.8.7), manual DI (`AppContainer`) |
| Libraries | Room 2.7.1 (KSP 2.1.20-2.0.1), Navigation Compose 2.8.9, material-icons-core, Coil 2.7.0, Haze 1.6.10 (tab bar blur) |
| Networking | `HttpURLConnection` + `org.json` (no extra deps) |
| JDK (CI) | Temurin 17 |

## Product decisions (owner-approved)
- Achievement tracker for Steam (feature set similar to Tenacity; own name/design).
- Sign-in: Steam profile (SteamID64 / profile URL / custom URL) only; own Steam Web API key optional ("Use my own API key").
  Without a key, requests go through the owner's sign-in helper (Cloudflare Worker in `proxy/`, owner's key as Worker secret).
  If `STEAM_PROXY_URL` is not set at build time, the key is required as in 1.0.0.
- MVP: game library + progress, per-game achievement list, rarity + stats, offline cache.
- Design: same iOS 26 look as the owner's Agricompte app (grouped lists, icon tiles, deep-blue hero card,
  floating glass capsule tab bar, iOS 26 alerts). Follows system light/dark.
- Updates: native in-app updater from GitHub Releases (Agricompte's EAS Update only works for Expo apps).

## CI / releases
- `.github/workflows/check.yml`: compiles (`compileReleaseKotlin`) on every push/PR. No APK.
- `.github/workflows/release.yml`: runs when `app/build.gradle.kts` changes on `main`, or manually.
  If `v<appVersion>` has no release yet: builds the signed release APK and publishes GitHub Release `v<appVersion>`
  with `steam-tracker-<version>.apk`. Otherwise does nothing.
- Signing: secrets `SIGNING_KEYSTORE_BASE64` + `SIGNING_PASSWORD`; the keystore is restored inside the job only,
  never committed (`signing/` is git-ignored). Key created once with the manual `create-signing-key.yml` workflow (artifact → secret).
- **To ship an update: bump `appVersion`.** The installed app finds it on next launch/resume.

## Architecture
- `data/remote/SteamApi.kt`: ResolveVanityURL, GetPlayerSummaries, GetOwnedGames, GetSchemaForGame, GetPlayerAchievements, GetGlobalAchievementPercentagesForApp.
- `data/local/`: Room DB (`games`, `achievements`), DAO with stats queries (totals, rarest, recent).
- `data/account/AccountStore.kt`: account + optional API key in private SharedPreferences (`allowBackup=false`); blank key = helper.
- `proxy/worker.js`: sign-in helper; forwards only the 5 keyed Steam methods, caches schemas 1 day. Setup: `proxy/README.md`.
  Address reaches the app via repo variable `STEAM_PROXY_URL` → release.yml env → `BuildConfig.STEAM_PROXY_URL`.
- `data/SteamRepository.kt`: sign-in validation, incremental sync (new/played-since games, 6 parallel requests,
  app scope via `startSync`), per-game refresh. Auto-sync when last sync > 6 h.
- `data/update/UpdateManager.kt`: checks `releases/latest` of `BuildConfig.UPDATE_REPO` on launch/resume (2 min throttle),
  downloads the APK to cache, installs via FileProvider (`REQUEST_INSTALL_PACKAGES`).
- `ui/theme/`: `AppColors` light/dark (Agricompte palette), `Radius`, iOS type ramp, `LocalHazeState`, `AppTheme.barStyle`.
- `ui/components/`: Card, HeroCard, HeroStat, Group/GroupTitle/GroupFooter/GroupDivider, GroupCell (lazy groups),
  IconTile, ListRow, AppButton, GlassIconButton, AppTextField, SearchField, SegmentedControl, Chip, Pill/Tone,
  ProgressBar, ProgressRing, GlassTabBar, SteamImage, RarityPill, LargeTitle, EmptyState, LoadingState, IOSAlert.
- `ui/navigation/AppNavigation.kt`: Setup when signed out; otherwise NavHost (library, stats, settings, game/{appId})
  inside a Haze source with the floating tab bar. `UpdatePrompt` overlays both.
- `ui/screens/*`: Setup, Library, Game detail, Stats, Settings (+ ViewModels via `appViewModel {}`).

## Done
- [x] Step 1: Gradle skeleton, CI.
- [x] Step 2: Data layer.
- [x] Step 3: Design system (first Liquid Glass version, replaced in step 5).
- [x] Step 4: Screens, ViewModels, navigation.
- [x] Step 5: Agricompte look, check/release workflows, in-app updater.
- [x] Release v1.0.0 published (secrets set, repo public).
- [x] 1.1.0: sign in with only a Steam ID / URL (sign-in helper), API key optional.
- [x] 1.2.0: Library home redesigned ("M1"): summary line + avatar progress ring, Next-up banner with key art
  (library_hero over header.jpg), filter/sort menus in the section header, search behind the header magnifier.
- [x] 1.3.0: liquid glass tab bar (Agricompte shader ported to Compose, `ui/components/LiquidGlass.kt`, Android 13+;
  Haze blur fallback on 12). Bar and sliding pill are lenses; pill magnifies on press. Values = Lahcen's Agricompte tune.
- [x] 1.4.0: Settings › Navigation bar: sliders for every glass/bar/pill value (as Agricompte), presets, copy values,
  reset; separate dark/light tunes (`data/settings/NavTune.kt`, SharedPreferences).
- [x] 1.5.0: remote settings without an APK: `config/remote.json` (raw.githubusercontent, main) is read on every
  launch/resume (`data/settings/RemoteConfig.kt`, cached offline). **Lahcen sends tab bar values → edit
  config/remote.json only, no version bump.** Raise `navbar.revision` to override values saved on phones.
  Only code/layout changes need a new APK (bump appVersion).
- [x] 1.6.0: iOS 26 top scroll-edge blur (Agricompte ProgressiveBlurView ported: `ui/components/TopEdgeBlur.kt`),
  shown after scrolling on Library/Stats/Settings; values in NavTune (`top*`, `tint*`, `showAt`) and remote.json.
  Settings screen renamed "Glass & blur".
- [x] 1.7.0: Next up card = canvas concept C1 (`ui/screens/library/NextUpCard.kt`): key art + liquid glass panel
  bending the card's own art + completion ring, whole card tappable. Tunable (`card*`, `panel*`, `ring*`, `titleSize`,
  `showTag`) in Glass & blur (live preview) and remote.json.
- [x] 1.7.1: update check uses github.com/<repo>/releases/latest redirect (no rate limit) before the API
  (anonymous API = 60 req/h per IP, mobile CGNAT ran out → "Couldn't check for updates"). APK URL assumes
  the release asset name steam-tracker-<version>.apk — keep release.yml naming.
- [x] 1.8.0: Buttons section in Glass & blur (round glass buttons, pill buttons, pop-up menus; live preview);
  `round*`, `pill*` (pillHeight/Corner/Text/Press), `menu*` keys in NavTune + remote.json. `AppDropdownMenu` for menus.
- [x] 1.9.0: floating top buttons (`ui/components/FloatingBar.kt`): screens call `FloatingButtons(left, right, below)`;
  drawn above the page (outside the glass source) so round GlassIconButtons there are real liquid glass
  (`roundGlass`, `roundRefraction/Bezel/Blur`). Library: search + avatar ring float top-right; back buttons float.
  Glass & blur pins Card and Buttons previews in the floating layer. More card keys: subtitleSize, ringTrack,
  ringText, panelPad, panelMargin, artDim, artFocus, tagGlass.
- [x] 1.10.0: menus (`BoxScope.AppDropdownMenu`) and alerts (`IOSAlert`) drawn in-window via `OverlayHost`/
  `InAppOverlay` above the page → liquid glass (`menu*`, `alert*` keys, section "Menus & alerts"); system popup/dialog
  fallback without host (sign-in) or glass off. UpdatePrompt moved inside MainScaffold when signed in.
- [x] 1.11.0: app icon = owner's pick "20.1 Platinum rosette – Refined" (canvas). Adaptive vectors in
  `res/drawable/ic_launcher_{background,foreground,monochrome}.xml` + `mipmap-anydpi-v26/ic_launcher(_round).xml`;
  design 100-box mapped to the 72dp visible area (scale 0.72, offset 18). Source generator lives outside the repo.
- [x] 1.12.0: Steam-style perfect badge (`PerfectBadge`, `BadgeProgress` in library/PerfectShelf.kt). Home (All, no
  search): folded "N perfect games" row under Next up, drops down the 3 latest + "Show all N" (→ Perfect filter) (1.12.1, concept E2; state in prefs `library_ui`), list below is
  "To complete" (non-perfect). No perfect games → `FirstBadgeCard` for the Next up game. Rows use the badge for 100%.

- [x] 1.13.0: Steam Family (shared) games. GetOwnedGames lists owned games only; sync also reads
  `GetRecentlyPlayedGames` (last 2 weeks, includes shared games) and adds non-owned ones with `Game.shared = true`
  (DB v2, migration keeps data). Shared games stay until removed (trash button on the game page). "+" on Library
  opens AddGameScreen: Steam store search (`store.steampowered.com/api/storesearch`, no key) → `addSharedGame`
  (needs achievement data on the profile). The full family library needs a login token (IFamilyGroupsService,
  undocumented) — owner chose not to. Worker: added the GetRecentlyPlayedGames route; must be redeployed.

- [x] 1.13.1: home card shows the game with the most recent unlock (`List<Game>.latestUnlockGame()`, also used by
  the settings preview); tag "LATEST UNLOCK", or "JUST PERFECTED" with gold ring when that game is 100%.

- [x] 1.13.2: library rows = concept B1: 100% games show the 26dp badge instead of the %, and a gold
  "Perfect · N of N · date" line; other rows show the % only.

- [x] 1.13.3: home list shows all games again ("All games"), perfect ones with the B1 badge; the perfect drop-down
  is a shortcut (owner: B1 should be visible on home).

- [x] 1.13.4: owner removed the "N perfect games" row from home (`PerfectShelf` kept in code, unused). The
  first-badge hint still shows when there are no perfect games.

- [x] 1.14.0: game page summary = Steam app's achievement banner (`game/AchievementBanner.kt`): "x/y achievements
  unlocked (p%)" + blue bar; at 100% blue→purple panel with drifting stars and a sparkle on the badge.

- [x] 1.14.1: badge redrawn as Steam's new flat achievement badge (8-point star with round hole, two ribbon pieces,
  base; 64×88 box). One colour: `BadgeBlue` in lists, white on the 100% banner; `BadgeProgress` grey with a green
  ring in the hole.

- [x] 1.14.2: banner polished against a Steam app recording: blue badge (31dp), 2dp corners, darker steel-blue→purple
  panel with bottom shade, few faint stars hugging the top edge (seamless 48 s loop), small white glint hopping
  between badge points with pauses, 9dp pill bar, grey "(100%)".

- [x] 1.14.3: banner corners back to 12dp; 100% banner shows the game's unlocked achievement icons (rarest first)
  faintly tiled and tilted behind the stars, like Steam's pattern (`bannerIcons` in GameDetailUiState).

- [x] 1.14.4: banner motion rebuilt from frame-by-frame analysis of the Steam recording: background art static,
  blue-tinted, ~32% then masked to the top right; stars spawn at fixed top-edge spots 38dp apart, grow to ~9dp, fall
  down-left (−8dp x, +10dp y) shrinking/fading over 0.7s, own rhythms + a burst every 6s; glint hops over 8 badge
  points every 0.75s. One 60s clock, all periods divide 60.

- [x] 1.15.0: Steam's rare treatment (`game/RareGlow.kt`): unlocked achievements under 10% get a gold rim, halo and
  ~16 rays turning anticlockwise at 18°/s (measured from a recording). Banner shows "N rare" in gold. Locked
  achievements use Steam's grey icon at full strength. Hidden locked achievements show as "Hidden achievement",
  tap to reveal; descriptions come from GetPlayerAchievements `l=english` (worker route now allows `l`; redeploy).
  Game page refetches once per launch if a hidden achievement has no description.

- [x] 1.15.1: rare glow redone from frame measurements: no hard rim; three blurred layers (wide halo 45%, 30 thin
  rays as one pattern turning anticlockwise 18°/s, tight bright edge). Uses Modifier.blur (minSdk 31).

- [x] 1.15.2: rare glow brighter and bigger: minimum sizes (ray band ≥ 11dp, halo blur ≥ 5dp), higher alphas;
  achievement icons 52dp. Worker redeployed with `l` on GetPlayerAchievements (version b9d4e942).

- [x] 1.15.3: owner-supplied RareGlow.kt (rebuilt from Steam's community-page CSS): rays masked by a generated
  spiky texture turning backwards every 18 s, gold conic sweep inside turning forwards every 6 s, soft-square mask,
  Steam's two icon shadows. Ray mask raised to 256 px; masks pre-built at start-up (`prewarmRareGlow`).

- [x] 1.16.0: home list 100% rows = concept P5 "Medallion" (`library/PerfectMedallion.kt`): art with a Steam-blue
  frame whose glow breathes (3 s), a sheen crossing every 4.5 s, badge with a twinkling sparkle; rows staggered by
  app id. Subtitle "Perfected in 81 h · 8 rare" (per-game rare counts from `observeRareCounts`).

- [x] 1.17.0: Settings › Game list (`GameListSettingsScreen`, `data/settings/ListTune.kt`): ~40 options in 7 groups
  (layout: grouped/cards/art edge/glass art; art; text; progress: percent/ring/bar/segments; 100%: medallion/Steam
  banner/pill/badge; animation speeds and on/off; glass style), presets, live preview of your games pinned on top,
  Copy values, Reset. Library rows are `GameListItem` driven by the tune. Remote defaults: `"list": {"revision", "values"}`
  in config/remote.json. Real liquid glass isn't used on rows (they are inside the glass backdrop source).

- [x] 1.17.1: "Recently played" order fixed. Shared games used the sync time as last-played (Steam gives none),
  so they jumped to the top; now their newest unlock stands in (old rows corrected on sync). Recent sort uses
  max(lastPlayed, lastUnlockTime) for every game.

- [x] 1.17.2: library syncs when the app comes back (`syncIfStale`, at most every 5 min; was only at launch after 6 h),
  so "Recently played" follows what was just played.

- [x] 1.17.3: "Recently played": 100% games sort by the day they were finished (last unlock); reopening a finished
  game bumps Steam's rtime_last_played, which put Control (2025) above L.A. Noire (2026).

- [x] 1.18.0: home card = game being played now (GetPlayerSummaries `gameid`, read on every sync and on resume;
  tag "● NOW PLAYING"), else the last played (max of last played and newest unlock; tag "LAST PLAYED").
  `List<Game>.cardGame(nowPlaying)`. The helper Worker caches player summaries for 5 min.

- [x] 1.18.1: live refresh: while on screen the app syncs every 30 s (`repeatOnLifecycle` in MainActivity); each sync
  re-reads the now-playing game and the 2 most recent games (Steam updates last-played only when a session ends);
  game page re-reads on open. Worker cache: summaries/owned/recent 10 s, player achievements 5 s (schema 1 day).

- [x] 1.19.0: achievement notifications (Settings › Notifications; `notify/AchievementWatchService.kt`). Foreground
  service (specialUse; ongoing min-priority notice) checks now-playing every 60 s and, while in a game, that game's
  achievements every 10 s (`repository.checkNewUnlocks`); high-priority notification with icon, description and
  rarity per new unlock. Started on app launch, after reboot/update (`WatchRestartReceiver`); stops when turned off.

- [x] 1.19.1: the Steam Family game being played right now is added to the list at once (from the profile's
  `gameid`/`gameextrainfo`), instead of waiting for Steam's "recently played"; so notifications work for it too.

- [x] 1.19.2: family games keep the time they were last seen being played (sync + watcher), so they stay at the top
  after you quit; removed the old "last played = newest unlock" reset for shared games.

- [x] 1.19.3: hidden achievement descriptions also from IPlayerService/GetGameAchievements (keyless, direct), used
  only when the schema and player list have none.

- [x] 1.20.0: game page rows expand on tap (concept X1; `game/AchievementCell.kt`): full description, worldwide %
  bar, friends who have it (`repository.friendsForGame`, GetFriendList + friends' GetPlayerAchievements, up to 60),
  YouTube/Google guide search, pin (`PinStore`, pinned first). Worker needs the GetFriendList route (in proxy/worker.js).

- [x] 1.20.1: missing games — DB v3 re-reads games stored with 0 achievements; when GetSchemaForGame is empty the
  app uses IPlayerService/GetGameAchievements (`getClientAchievements`). "Recently played" now sorts every game by
  max(last played, newest unlock), like Steam/Tenacity (no more finish-date rule for 100% games).

- [x] 1.20.2: one game failing no longer aborts the whole sync (games after it stayed unread and hidden). A never-read
  game whose player list Steam refuses is stored with 0 unlocked and `syncedLastPlayed = -1` (read again next sync).

- [x] 1.20.3: "+" adds a family game even with nothing unlocked (no player list needed; client-list fallback);
  it lands at the top (last played = when added).

- [x] 1.21.0: Settings › Game list › Home style (ListTune "home" + heroH, heroGlass, tint): Classic, Glass hero
  (iOS 26 concept Dk01), Art tint (iOS 27, Dk04; colour picked from the header art), Cards (HarmonyOS 7, Dk07).
  `library/HomeStyles.kt`.

- [x] 1.21.1: Home style switch also right on the Settings page (owner couldn't find it under Game list).

- [x] 1.21.2: fixed Cards crash (bad format string "% of"). New list styles 4 Glass group / 5 Square / 6 Card group;
  picking a home style on Settings sets its list style. Glass hero: white title with shadow, frosted-art glass card.

- [x] 1.22.0: big card of each home style uses tunable liquid glass (heroLiquid, heroTint, heroRefraction, heroBezel,
  heroBlur over the tab bar's glass) + per-style size/corner options; Game list preview can show the big card.
  Settings › Game list hides options that do nothing for the current choices (`ListSpec.visible`). Rows squish on
  press (`press`), name weight and percent size options.

- [x] 1.22.1: Lahcen's Game list values (1/12/2026) are the code defaults (Art tint home, Glass group list, 128×59
  art, bar progress, …). Art tint card options: tintReach, tintGlow, tintFocus, tintGreet, tintTag, tintPanel,
  tintPanelW, tintTitle, tintProgress.

- [x] 1.22.2: friends work without the Worker route: when GetFriendList isn't allowed, friend IDs come from the
  public steamcommunity.com/profiles/<id>/friends/ page (`data-steamid`). Worker route still worth deploying.

- [x] 1.23.0: Glass hero — the big art stays put (heroScroll: stays / parallax / scrolls away) and is recorded as a
  GlassBackdrop; the card's panel is true liquid glass bending that art as it scrolls across it. heroFocus, heroFadeFrom.
  Worker GetFriendList route deployed (version 772f5ec4).

- [x] 1.23.1: Glass hero art scrolls with the page by default (heroScroll: Scrolls / Stays / Parallax / Fades);
  still recorded so the card's liquid glass bends it.

- [x] 1.23.2: Glass hero picture no longer vanishes once the title scrolls off (scroll distance now sums the
  remembered sizes of the items above the first visible one).

- [x] 1.23.3: Lahcen's values of 1/12/2026 02:23 are the Game list defaults (Glass hero home, Fades scroll,
  glass tint 0.06 / refraction 40.5 / bezel 40, 100% games last, faster medallion breathing, no sheen, …).

- [x] 1.24.0 (AAA batch 1): offline/freshness line on Library ("Updated x ago" / "Offline · showing saved games");
  crash log saved on the phone (`data/health/CrashLog.kt`, Settings › Crash reports, share); Settings › Sync health
  (`SyncHealthStore`: last read, games read, refused games with reasons, unread / no-achievement counts, refresh
  everything); list content types; startup profile (`src/main/baseline-prof.txt` + profileinstaller).

- [x] 1.25.0 (AAA batch 2): shared art transition list → game page (`ui/feel/Feel.kt` sharedArt, SharedTransitionLayout
  in AppNavHost); haptics (tabs, segments, switches, pin, achievement rows); 100% celebration (`CelebrationStore`,
  repository `onPerfected`, `ui/feel/Celebration.kt` with confetti); predictive back (manifest flag + shrink pop
  transition); skeleton loading (shimmer for the library, first sync rows and every SteamImage).

- [x] 1.26.0 (AAA batch 3): guides open in a Custom Tabs sheet in the app (androidx.browser); Stats › "Next best"
  (locked, not hidden, highest % of players, `observeNextBest`) and "How rare your unlocks are" chart
  (`observeRarityPoints`, 6 rarity bands); game page "About N h to 100% at your pace" (`estimateToPerfect`).
  SteamImage stops shining on load errors.

- [x] 1.27.0 (AAA batch 4): live "Now playing" notification while playing (channel `live`: art, progress bar,
  session chronometer, "+N this session"); themed icon already set (adaptive monochrome); Settings search (static
  rows + ListSpecs + TuneSpecs); onboarding (3 pages before first sign-in, `OnboardingPrefs`, asks notification
  permission); watcher starts right after sign-in.

- [x] 1.28.0 (AAA batch 5): Stats › Friends' activity (`friendActivity`: 30 friends × 2 recent games, unlocks in
  14 days, cached 10 min); share card image (`ui/share/ShareCard.kt`, 1080×1350, FileProvider cache/share) from the
  game page and the 100% celebration; tablet split view (≥ 840 dp: Library left, game right, `embedded`); language
  setting (Phone / English / Français / العربية) with `tr()` in shared components + key screens, Arabic RTL.

- [x] 1.28.1: undid in-app guides (owner's request): YouTube/Google open in the YouTube app or browser again;
  androidx.browser removed.

- [x] 1.28.2: Glass hero title readable on bright art: dark top shade (`heroShade`, default 0.55), stronger text
  shadow, white "Updated…" line over the art.

- [x] 1.29.0: game page — search achievements; sections Pinned / Unlocked / Locked / Hidden with sticky headers;
  your own marks Missable / Skip (`AchievementTagStore`) with a "Hide skipped" chip; tap an achievement icon for a
  big view (`AchievementViewer`, rare glow).

- [x] 1.30.0: Library — long-press a game for a sheet (pin to top, hide, open on Steam, share); `GameMarks` (pinned
  first with a pin icon, hidden removed; Settings › Hidden games to show again); pull-to-refresh with the Steam badge
  (fills while pulling, spins while syncing); tapping the current tab again scrolls to the top (`LocalTabReselect`).

- [x] 1.31.0: Settings › Accent colour (Blue, Green, Gold, Purple, Red, Pink, Game = from the current game's art;
  `ui/theme/Accent.kt`, theme primary override). Translation: `ui/i18n/LangMore.kt` (~270 more FR/AR strings:
  Game list and Glass & blur options, game page, menus); settings option labels, sections and chips go through `tr()`.
  Still English: notifications, alert/error messages built with numbers.

- [x] 1.31.1: rare glow on small achievement icons back (tap area no longer clips).
- [x] 1.32.0: undid the badge pull-to-refresh (default indicator again). Back-to-top button: liquid glass circle
  beside the tab bar (MainScaffold, `LocalScrollTop`), springs out of the bar's edge once the Library is scrolled
  past 3 rows; tap scrolls to the top.

- [x] 1.32.1: back-to-top circle uses the tab bar's exact glass (`GlassBarCircle`).
- [x] 1.33.0: menus and alerts use the tab bar's glass recipe (`Modifier.popupGlass`: lens + bar tint colour + sheen +
  light rim); new NavTune keys menuSheen, menuRim, alertSheen, alertRim; clearer defaults (tint 0.2, blur 1,
  menu refraction 30 / bezel 20, alert bezel 24; remote.json navbar revision 1). Glass & blur › Menus & alerts has a
  live preview (menu + alert over game art).

- [x] 1.34.0 (Apple batch A): collapsing small title in the floating bar (FloatingButtons(title), shown with the top
  blur); spring page transitions; pull down to close the game page (`Modifier.pullDownToClose`); long-press = iOS
  context menu (blurred page, lifted game card, GlassMenuPanel); filter & sort sheet with half/full stops and smart
  filters (Almost done, Has rare, Family, Not played in 6 months); `RollingText` numbers; `LaunchReveal` badge zoom.

- [x] 1.35.0 (Apple batch B): Ui.Space / Ui.Radius tokens; `UiPrefs` (theme mode System/Light/Dark/AMOLED with
  `AmoledColors`, "Show all options"); Game list and Glass & blur show main options only unless switched on;
  preset picture cards (list presets draw a real row; glass presets a real glass capsule); `UndoState` + glass Undo
  bar (hide/unpin game, unpin achievement, remove mark); friendlier sync error card and empty states.

- [x] 1.36.0 (Apple batch C): one search (`ui/screens/search/SearchScreen.kt`: games, achievements via
  `searchAchievements`, friends, recent searches); deep links (`DeepLinks`, singleTop, `game/{appId}?a=`; game page
  `focus` searches and opens the achievement); unlock notifications grouped per game with a summary, tap opens the
  achievement, "Open guide" action; `DigestWorker` (WorkManager, daily ~19:00): Sunday weekly summary, "almost
  there" nudge once per game; Settings › Notifications switches.

- [x] 1.37.0 (Apple batch D): Stats › Activity rings (today 3, week 15, rare this month 3), year chart (best month
  gold), milestones with dates, "Your year in review" card + story-style slides with share (`stats/Insights.kt`,
  `stats/InsightsUi.kt`, `observeAllUnlocks`).

- [x] 1.38.0 (Apple batch E): home-screen widgets (`widget/Widgets.kt`: Now playing with art/progress, Perfect games;
  RemoteViews, refreshed on library changes and new unlocks); Quick Settings tile (`AlertsTile`); app shortcuts
  (Search, Now playing, Stats via `open` extra); app icon choice (activity-aliases IconDefault/Gold/Purple/Black/Red,
  Settings › App icon); profiles (AccountStore.profiles, `switchProfile`, Settings › Profiles); shared Coil image
  loader instead of new loaders (performance).

- [x] 1.39.0 (design system): `ui/feel/Motion.kt` (quick/normal/bouncy/gentle) replaces every ad-hoc spring;
  corners use Ui.Radius (s 10, m 14, l 20, xl 26) everywhere; tighter Apple-like tracking in the type ramp; haptics
  map documented (tick/light/toggle/confirm/strong), AppButton and Chip haptics, `AppSwitch` everywhere;
  `Modifier.pressable` (squeeze, no ripple) replaces bare clickables in screens. Icons were already all Rounded.

- [x] 1.40.0: Settings redesigned like iPhone Settings: profile, one group of pages (Appearance, Home and game list,
  Glass & blur, Notifications, Profiles; route `settings/page/{kind}`, `SettingsPage`), Library data (sync, health,
  hidden, crashes, update, API key), sign out. Search links to the pages.

- [x] 1.41.0 (ui/feel/Moments.kt): `Modifier.cascade(index, since)` staggered rows (Library, game detail);
  `PageBlur`/`BlurPageBehind()` page blur under menus, filter sheet, alerts (spring, AppNavigation);
  `BigHaptics.celebrate` (100%, completed ring, rare unlock); `Chime` synthesized chime, `UiPrefs.sounds` off by
  default (Settings › Notifications › Sounds); `repository.playingSince` + `liveLabel()` session timer on the home card.

- [x] 1.41.1: translation review: alerts (title, message, buttons) now go through tr(); missing FR/AR strings added;
  a few wordings fixed (EN JEU, Arabic press/zoom labels).

- [x] 1.48.0 (release polish): Settings › "Home and game list" moved into the hidden Developer group (tap the
  version 7 times; haptic per tap, "N taps" hint from tap 4, 2 s pause restarts the count); Home style / Game list
  search hits only in developer mode. Performance: `dao.getGame(appId)` replaces whole-table reads per game during
  sync; watcher's 10 s in-game check reads only the player list and does the full refresh only on a change (was 4-5
  calls every 10 s); idle notice posted once; widgets redraw only on new unlocks; Library/Game/Stats state built on
  Dispatchers.Default; library rows memoised; duplicate 60 s now-playing poll removed; live timer ticks only while
  playing. Bugs: sign-out / profile switch wait for a running sync (watcher sync could write old games back or
  re-save the signed-out account); non-JSON answers → `SteamException.BadResponse`; truncated update APK rejected
  (Accept-Encoding identity + length check); crash list read off the main thread; doubled divider in Developer;
  deprecated LocalClipboardManager replaced (`copyText`), so the build has no compiler warnings.

- [x] 1.49.0 (release polish 2): window theme `Theme.SteamTracker` (values/values-night themes.xml, bg = AppColors.bg,
  no dark flash at light-mode launch); MainActivity handles config changes itself (rotate, unfold, dark mode: no
  restart/replayed launch zoom); system bar icons follow the app's theme incl. in-app Light/Dark (enableEdgeToEdge in
  a DisposableEffect). Game page shows "Game not in your list" instead of loading forever (`loaded` flag). Search:
  keyboard opens by itself (`SearchField(autoFocus)`), Search IME key, 40 dp clear target, no "No results" flash.
  Tab bar: `selectable` + Role.Tab for TalkBack. Performance: medallion, twinkle badge and shimmer read animations
  in draw only (no per-frame recomposition); liquid glass caches its clip path, top blur its blur effects; widgets
  debounced (600 ms) and skipped when none are placed; Stats perfect list / cover wall memoised.

- [x] 1.49.1: Accent "Game" no longer starts blue then switches: the last game colour (and its app id) is saved in
  AccentStore (`lastGameColor`) and used from the first frame; kept while the library loads or the art is offline;
  recomputed only when the card game changes.

## Next
- [ ] Owner: deploy the Worker and set repo variable `STEAM_PROXY_URL` (proxy/README.md) BEFORE 1.1.0 is released.
- [ ] Follow-ups: unit tests (parsing, version compare, sorting).

## Notes
- The Claude cloud container blocks `dl.google.com` (Android SDK + Google Maven) and Steam hosts, so builds are verified on GitHub Actions only.
- The session cannot manage repo secrets or settings; the owner does those in the GitHub UI.
- R8 shrinking is off until the release build can be tested on a device.
