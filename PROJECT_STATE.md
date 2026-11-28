# Project State

Steam Achievement Tracker: native Android app, built entirely via GitHub Actions (no local Android Studio).

## Stack
| Item | Value |
|---|---|
| Package / applicationId | `com.steamtracker` |
| minSdk / target / compile | 31 / 35 / 35 |
| Language / UI | Kotlin 2.1.20, Jetpack Compose (BOM 2024.12.01), Material 3 |
| Build | Gradle 8.14.3 wrapper, AGP 8.9.1, Kotlin DSL, version catalog (`gradle/libs.versions.toml`) |
| Architecture | MVVM (lifecycle-viewmodel-compose 2.8.7) |
| JDK (CI) | Temurin 17 |

## CI
- `.github/workflows/build.yml`: `assembleDebug` on push to `main`, PRs, manual dispatch.
- APK artifact: `steam-tracker-debug-apk` (30-day retention), on the workflow run page.

## Done
- [x] Step 1: Gradle skeleton, placeholder Compose screen, CI workflow.

## Next
- [ ] Step 2: MVVM package structure (ui / data / domain), navigation.
- [ ] Step 3: Liquid Glass design system (theme tokens, reusable glass components). **Needs design spec from owner.**
- [ ] Step 4+: Screens and Steam Web API integration.

## Notes
- The Claude cloud container blocks `dl.google.com` (Android SDK + Google Maven), so builds are verified on GitHub Actions only.
- Debug APK is signed with the default debug key; release signing not configured yet.
