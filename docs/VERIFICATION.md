# Build verification report

**Date:** 2026-11-15 · **Verdict: the build and all device checks are BLOCKED in the authoring environment. No APK, AAB, instrumented-test result or on-device behavior has been produced or verified.** Nothing below marks untested functionality as complete.

Legend: **PASS** executed and succeeded · **FAIL** executed and failed · **BLOCKED** cannot be executed here (exact blocker given) · **PARTIAL** some of it executed.
Raw evidence is in `verification-output/` (files named in the table).

## The exact blockers (reproducible)

Evidence: `verification-output/00-environment.txt`, `01-wrapper.txt`.

| # | Blocker | Evidence |
|---|---|---|
| B1 | Gradle distribution unreachable: `services.gradle.org` does not resolve (HTTP 000). `./gradlew --version` exits 1 with `java.net.UnknownHostException: services.gradle.org`. | `01-wrapper.txt` |
| B2 | Google Maven, Maven Central, Gradle Plugin Portal and `dl.google.com` unreachable (HTTP 000). AGP, Compose, Room, Hilt, Glance, WorkManager etc. cannot be resolved, and no Android SDK can be installed. | `00-environment.txt` |
| B3 | No Android SDK (`ANDROID_HOME` empty; no `adb`, `emulator`, `sdkmanager`). | `00-environment.txt` |
| B4 | No hardware virtualization (`/dev/kvm` absent), 1 CPU, ~4 GB RAM: an Android emulator cannot run here even if an SDK were provided. No physical device is attached. | `00-environment.txt` |
| B5 | Live APIs unreachable from the sandbox: `api.open-meteo.com`, `geocoding-api.open-meteo.com`, `api.rainviewer.com`, `tile.openstreetmap.org`, `unpkg.com` (all HTTP 000). | `00-environment.txt` |

Only GitHub, npm, PyPI and conda hosts are reachable, none of which serve the Android/Gradle dependency graph.

**To clear them** (any one of): run on a machine with internet + Android SDK 35 + JDK 17 and execute `./scripts/verify.sh` (writes the same kind of `verification-output/` evidence, including APK/AAB/test reports); or push the repo to GitHub, where `.github/workflows/android.yml` runs the build, unit tests, lint, release bundle and emulator tests (KVM-enabled runner) and uploads the reports.

## Results by requested step

| # | Step | Result | Detail |
|---|---|---|---|
| 1 | Generate and include the official Gradle Wrapper | **PASS** (files) / **BLOCKED** (execution) | `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` taken from the official `gradle/gradle` repo at tag `v8.9.0`. Jar SHA-256 `498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17` matches the published 8.9 wrapper checksum (confirmed by several independent wrapper-update PRs citing gradle.org/release-checksums; I could not open gradle.org itself). `distributionSha256Sum=d725d707…cecab` is pinned. The wrapper starts and stops at the distribution download (B1). `01-wrapper.txt` |
| 2 | Verify Gradle/AGP/Kotlin/Compose/Glance compatibility | **PARTIAL** (documentation review only; Gradle never resolved the graph) | See "Compatibility review" below. |
| 3 | Complete clean Gradle build | **BLOCKED** (B1, B2, B3) | `./gradlew clean :app:assembleDebug` never started. |
| 4 | JVM unit tests with real project dependencies | **BLOCKED** (B1, B2) | The 32-case run below used a hand-written JUnit shim and is **not** a substitute. |
| 5 | Fix every compilation error / failing test | **BLOCKED** | No compiler run with real dependencies, so no errors could be observed. Defects found by code review are listed below. Compile errors may still exist. |
| 6 | Instrumented tests on emulator/device | **BLOCKED** (B3, B4) | Tests are written (`src/androidTest`), never run. |
| 7 | Debug APK and release AAB | **BLOCKED** (B1–B3) | **No APK or AAB exists.** |
| 8a | App launch and navigation | **BLOCKED** (B3, B4) | |
| 8b | Live weather API requests | **BLOCKED** (B5) | Request parameters written from docs, never sent. Provider tested only against MockWebServer *in code that has not been executed*. |
| 8c | Location permissions | **BLOCKED** (B4) | |
| 8d | Offline caching | **PARTIAL** | Repository offline semantics are covered by tests that have **not** been run (need coroutines/Gradle). Not verified on device. |
| 8e | All five widgets | **BLOCKED** (B4) | |
| 8f | Widget resizing and configuration | **BLOCKED** (B4) | |
| 8g | Background updates with app closed | **BLOCKED** (B4) | |
| 8h | Widget tap navigation | **BLOCKED** (B4) | |
| 8i | Radar rendering + provider limitations | **BLOCKED** (B4, B5) | Limitations text is in the UI and docs (see licensing review); rendering never observed. |
| 9 | API licensing review for commercial distribution | **DONE (review)** | **Not cleared for commercial distribution as-is.** See `docs/LICENSING_REVIEW.md`. |
| 10 | This report with explicit results | **DONE** | |

## What *was* executed (all of it, with its real limits)

| Check | Output file | Result |
|---|---|---|
| Wrapper jar checksum vs published value | `01-wrapper.txt` | match |
| Pinned versions exist as upstream release tags (dagger 2.52, KSP 2.0.21-1.0.28, Kotlin 2.0.21, Retrofit 2.11.0, OkHttp 4.12.0, kotlinx.serialization 1.7.3, coroutines 1.9.0, Gradle 8.9.0; negative control 404) | `02-version-tags.txt` | all exist. Google-hosted artifacts could not be checked |
| `kotlinc 2.0.21` compile of the pure-Kotlin logic (real project files + annotation stubs) and run of 32 test cases through a reflective shim | `03-shim-harness.txt` | **32 passed, 0 failed.** Covers `Units`, `WeatherCodes`, `OpenMeteoMapper` (DTO-built fixture), `WeatherAlertEvaluator`, `LocationResolver`, settings helpers. *Shim-based; not a Gradle result.* |
| Static cross-checks (resource refs, manifest classes, version-catalog refs, brace balance, XML well-formedness) | (previous run; no resource changes since) | no problems |

## Compatibility review (documentation only: not a resolved build)

| Pair | Finding | Confidence |
|---|---|---|
| AGP 8.7.x ↔ Gradle 8.9 | Matches the commonly published pairing (AGP 8.7 → Gradle 8.9). | Medium (secondary sources; official table not retrieved for 8.7) |
| compileSdk/targetSdk 35 ↔ AGP | Official AGP 8.7 notes: API 35 needs AGP ≥ 8.6.0 and Android Studio Koala FD+. | High |
| AGP 8.7 ↔ JDK | AGP 8.x requires JDK 17; the build targets 17 (the sandbox's JDK 21 is also fine for running Gradle). | High |
| Kotlin 2.0.21 ↔ AGP 8.7.3 | Not confirmed. KGP 2.0.x is tested against older AGP; newer AGP usually builds with a warning. **Open risk.** | Low |
| Glance 1.1.1 | Exists and is listed as the current stable release on developer.android.com (pages dated May–July 2026). Whether it compiles against Compose from BOM 2024.12.01 was not verified. | Medium |
| Compose BOM 2024.12.01 ↔ Kotlin 2.0.21 | Uses the Kotlin Compose compiler plugin (2.0 style) — consistent. BOM contents not retrieved. | Medium |
| Hilt 2.52 / KSP 2.0.21-1.0.28 / Room 2.6.1 | Hilt and KSP versions exist upstream (see tags). KSP is pinned to the Kotlin version prefix. Room 2.6.1 with KSP is the documented setup. | Medium |

**If the first real build reports a conflict:** bump within the catalog (`gradle/libs.versions.toml`); AGP 8.7.3 ↔ Kotlin 2.1.x is the first thing to try, adjusting KSP to the matching `2.1.x-…` release.

## Defects found by review (fixed, never compiled)

1. `Geocoder` coroutine wrapper lacked an explicit type argument (inference failure).
2. `decodeFromString` import missing in `Repositories.kt` and a test.
3. Ambiguous Compose test assertions (`"8°"` matched several nodes) → tag-based.
4. Radar `WebView` sent a generic User-Agent; OSM's tile policy requires an identifiable one → app token appended (`RadarScreen.kt`).

## Build run 1 (user's machine, real Gradle): FAIL, fixed, awaiting re-run

`./gradlew assembleDebug` (Windows) failed in `:app:compileDebugKotlin` with exactly two errors (log: `verification-output/04-user-build-run-1.txt`).
Reaching that task shows the wrapper, dependency resolution and annotation processing (Hilt/Room/KSP) worked.
Both errors were mine and are fixed (missing `padding` import; nullable `Address` smart-cast). **Not yet re-built: status is FAIL until a re-run passes.** Further compile errors may appear once these are cleared.
The "Unable to strip … libandroidx.graphics.path.so, libdatastore_shared_counter.so" line is a normal informational message (no NDK installed), not an error.

## Manual checklist (run after `./scripts/verify.sh` passes)

Steps 8a–8i cannot be scripted fully; do them on a device/emulator and record PASS/FAIL here.

```bash
./gradlew :app:installDebug
adb shell pm grant dev.patronhubdevs.weather android.permission.POST_NOTIFICATIONS
```

1. **Launch/navigation:** add a city; Today, Forecast, Radar, Places, Settings all open; no crash in `adb logcat`.
2. **Live API:** confirm real data (compare with open-meteo.com for the same coordinates); attribution visible.
3. **Location:** grant approximate-only, then precise; deny; manual search still works; `adb shell dumpsys package dev.patronhubdevs.weather | grep -i location` shows no background-location permission.
4. **Offline:** `adb shell svc wifi disable; adb shell svc data disable` → app and widgets show cached data (banner / "Outdated"); re-enable → refresh works.
5. **Widgets (each of Small, Medium, Large, Hourly, Minimal):** add (config screen; back discards), resize, reconfigure via long-press, tap target (Today for small/medium/minimal; Forecast for large/hourly), light/dark, dynamic background.
6. **Background with app closed:** swipe app away; `adb shell dumpsys jobscheduler dev.patronhubdevs.weather` (or Background Task Inspector) shows `weather_refresh`; confirm widget updates; also under `dumpsys deviceidle force-idle` and standby bucket `rare`.
7. **Radar:** frames render and animate; on-screen text states past-only / zoom 7 / coverage limits; tap attribution opens the browser, not the WebView; OSM tiles load (not "Access blocked").
8. **Release:** repeat 1–5 on the minified build (R8 with kotlinx.serialization/Room/Hilt).

## Change log after build run 1: city search

Search now parses "Sta. Rosa, Laguna, Philippines" (expands Sta/Sto/Gen/Pres, splits place from province/country, filters by country server-side, ranks by province match then population, shows "Laguna, Calabarzon, Philippines"). `PlaceQueryTest` (13 cases) passes through the kotlinc shim runner; the repository wiring and live Open-Meteo responses (and whether every municipality exists in their dataset) are **not verified here**: check on device.
