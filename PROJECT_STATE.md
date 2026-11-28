# Project State

Steam Achievement Tracker: native Android app, built entirely via GitHub Actions (no local Android Studio).

## Stack
| Item | Value |
|---|---|
| Package / applicationId | `com.steamtracker` |
| minSdk / target / compile | 31 / 35 / 35 |
| Language / UI | Kotlin 2.1.20, Jetpack Compose (BOM 2025.05.00), Material 3 |
| Build | Gradle 8.14.3 wrapper, AGP 8.9.1, Kotlin DSL, version catalog (`gradle/libs.versions.toml`) |
| Architecture | MVVM (lifecycle-viewmodel-compose 2.8.7), manual DI (`AppContainer`) |
| Libraries | Room 2.7.1 (KSP 2.1.20-2.0.1), Navigation Compose 2.8.9, material-icons-core, Coil 2.7.0, Haze 1.6.10 (backdrop blur) |
| Networking | `HttpURLConnection` + `org.json` (no extra deps) |
| JDK (CI) | Temurin 17 |

## CI
- `.github/workflows/build.yml`: `assembleDebug` on push to `main`, PRs, manual dispatch.
- APK artifact: `steam-tracker-debug-apk` (30-day retention), on the workflow run page.

## Product decisions (owner-approved)
- Achievement tracker for Steam (feature set similar to Tenacity; own name/design).
- Sign-in: user enters Steam profile (SteamID64 / profile URL / custom URL) + own Steam Web API key in app; stored on device only.
- MVP: game library + progress, per-game achievement list, rarity + stats, offline cache.
- Design: Claude designs an iOS 26-style "Liquid Glass" look; owner reviews the APK.

## Architecture
- `data/remote/SteamApi.kt`: ResolveVanityURL, GetPlayerSummaries, GetOwnedGames, GetSchemaForGame, GetPlayerAchievements, GetGlobalAchievementPercentagesForApp.
- `data/local/`: Room DB (`games`, `achievements`), DAO with stats queries (totals, rarest, recent).
- `data/account/AccountStore.kt`: account + API key in private SharedPreferences (`allowBackup=false`).
- `ui/theme/`: `GlassColors` dark/light tokens, iOS type ramp, `LocalHazeState`, `GlassTheme.barStyle`.
- `ui/components/`: GlassSurface/GlassCard, LiquidBackground, GlassButton, GlassIconButton, GlassTextField,
  GlassSegmentedControl, GlassChip, GlassProgressBar, ProgressRing, GlassTabBar (Haze blur), SteamImage,
  RarityBadge, StatTile, SectionHeader, LargeTitle, EmptyState, LoadingState.
- `data/SteamRepository.kt`: sign-in validation, incremental sync (only new/played-since games, 6 parallel requests,
  runs in app scope via `startSync`), per-game refresh. Auto-sync when last sync > 6 h.
- `ui/navigation/AppNavigation.kt`: Setup when signed out; otherwise NavHost (library, stats, settings, game/{appId})
  inside a Haze source with the floating `GlassTabBar`.
- `ui/screens/*`: Setup, Library (search, filter, sort, summary ring, sync banner, pull-to-refresh),
  Game detail (hero, progress ring, filter/sort, hidden reveal, rarity, unlock dates), Stats (tiles, rarest, recent),
  Settings (account, sync/full resync, profile link, sign out). Each has a ViewModel created via `appViewModel {}`.

## Done
- [x] Step 1: Gradle skeleton, placeholder Compose screen, CI workflow.
- [x] Step 2: Data layer (Steam API client, Room cache, account store, repository, DI container).
- [x] Step 3: Liquid Glass design system (theme tokens, reusable glass components).
- [x] Step 4: Screens + ViewModels: Setup, Library, Game detail, Stats, Settings; navigation; floating glass tab bar.

## Next
- [ ] Owner tests the APK on a device and reports issues / design feedback.
- [ ] Possible follow-ups: app icon, release signing, unit tests for parsing/sorting, background sync (WorkManager).

## Notes
- The Claude cloud container blocks `dl.google.com` (Android SDK + Google Maven) and Steam hosts, so builds are verified on GitHub Actions only.
- Debug APK is signed with the default debug key; release signing not configured yet.
