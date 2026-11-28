# PatronHubDevs Weather

Android weather app with first-class home-screen widgets.
**Publisher:** PatronHubDevs IT Services · **Application ID:** `dev.patronhubdevs.weather`

Kotlin · Jetpack Compose + Material 3 · Coroutines/Flow · Retrofit/OkHttp · Room · DataStore · WorkManager · Jetpack Glance · Hilt · MVVM + clean layering.

> **Read `docs/VERIFICATION.md` first.** The authoring environment had no Android SDK, no emulator and no access to
> Gradle/Maven repositories, so the Gradle build, APK/AAB, instrumented tests and all on-device checks are **BLOCKED / not run**.
> Only pure-Kotlin logic was compiled and run (32 cases, shim-based). Run `./scripts/verify.sh` (or the GitHub Actions workflow)
> on a machine with the SDK to produce real results. **Not cleared for commercial distribution as-is: see `docs/LICENSING_REVIEW.md`.**

## Build

Requirements: Android Studio (Ladybug or newer) or JDK 17+ and the Android SDK (API 35).

```bash
# the official Gradle 8.9 wrapper is included (checksum-pinned)
./scripts/verify.sh                      # full verification: build, tests, lint, APK/AAB, install + launch, evidence in verification-output/

./gradlew :app:assembleDebug             # debug APK  -> app/build/outputs/apk/debug
./gradlew :app:testDebugUnitTest         # JVM unit + MockWebServer integration tests
./gradlew :app:connectedDebugAndroidTest # Room, Compose UI, widget-config, permission tests (device/emulator)
./gradlew :app:assembleRelease :app:bundleRelease   # needs signing, below
```

If dependency resolution fails, a pinned version in `gradle/libs.versions.toml` has moved or been withdrawn: bump it
(the set is meant to be mutually compatible: AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Hilt 2.52, Compose BOM 2024.12.01, Room 2.6.1, Glance 1.1.1, WorkManager 2.10.0).

### Release signing (no secrets in the repo)

Put these in `~/.gradle/gradle.properties` or pass with `-P`. Without them the release build is simply unsigned.

```
PHD_KEYSTORE_FILE=/path/to/release.jks
PHD_KEYSTORE_PASSWORD=...
PHD_KEY_ALIAS=...
PHD_KEY_PASSWORD=...
```

### Provider endpoints

Defaults need no key. To point at a different host or your own proxy, set any of `forecastBaseUrl`, `airQualityBaseUrl`,
`geocodingBaseUrl`, `radarApiBase` in `gradle.properties`. See `docs/PROVIDERS.md` (including licensing for commercial use).

## What's in the app

| Area | Implementation |
|---|---|
| Dashboard | Current/feels-like, condition + animated icon, humidity, wind + direction, UV, visibility, pressure, sunrise/sunset, US AQI, precipitation, 24 h strip, forecast-derived severe advisory banner, pull-to-refresh, offline banner |
| Forecast | 48 h hourly (probability, rain, snow) and 14-day daily (high/low range bar, probability, rain/snow sums) |
| Radar | Leaflet page in a locked-down WebView: OSM base + RainViewer past radar, play/scrub, provider limits stated on screen |
| Locations | Manual city search (Open-Meteo geocoding), multiple saved places, "use my location" (foreground, approximate OK) |
| Widgets | Small 2×2, Medium 4×2, Large 4×4, Hourly, Minimal (transparent). Resizable, light/dark/system/dynamic backgrounds, per-widget location, config screen (also re-configurable), picker previews, tap-to-open the relevant screen, offline cache |
| Background | One battery-aware periodic WorkManager job (only exists while widgets/alerts need it) + daily-summary job |
| Notifications | Rain approaching, forecast-based severe advisory, daily summary, temperature thresholds. All opt-in, de-duplicated, skipped when data is stale or permission is missing |
| Settings | Units, theme, refresh interval, notification toggles/thresholds |
| About | Settings → About: version/build, package, build type, Android version, version-specific What's New, official product + publisher websites (HTTPS, default browser), data attributions, copyright. Works offline |
| Launcher icon | Sun icon by day, moon icon after sunset (manifest `activity-alias` pair, switched from the selected place's cached sunrise/sunset; clock fallback 06:00–18:00) |

## Versioning
Date-based, starting `2026.11.21` — see `docs/VERSIONING.md`.

## Privacy

No accounts, ads, analytics or trackers. Permissions: `INTERNET`, coarse/fine location (foreground only, never background),
`POST_NOTIFICATIONS`. Coordinates go only to the weather provider (and the platform `Geocoder` to name "current location",
which may use the device's geocoding backend). Cleartext traffic is disabled, there is no request logging, backups are off,
and no API secret exists anywhere in the project.

## Architecture

See `docs/ARCHITECTURE.md` (note: single Gradle module with packages mirroring the requested modules, and why).

## Known limitations (all deliberate or provider-imposed)

* **Not built/run in the authoring environment** — see `docs/VERIFICATION.md` for exact blockers.
* **Commercial use needs paid/consented providers** — see `docs/LICENSING_REVIEW.md`.
* **Hourly widget cannot scroll.** RemoteViews/Glance have no horizontal scroller; it shows as many hours as its width fits.
* **No official severe-weather warnings.** Open-Meteo doesn't provide them. The "severe" feature is a model-derived advisory and is labelled as such.
* **Radar is limited by RainViewer's free tier:** past frames only, zoom ≤ 7, personal/educational use, ~100 requests/IP/min.
* **Widgets/alerts for "current location"** use the last position seen while the app was open (no background location, by design).
* **Open-Meteo's free API is non-commercial.** A commercial release needs their paid plan (see `docs/PROVIDERS.md`).
* **UI strings are inline English** (not yet in `strings.xml`), so there is no translation yet.
* Background timing is best-effort: Doze, battery saver and app-standby buckets can delay WorkManager jobs.
