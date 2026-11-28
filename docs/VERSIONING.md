# Versioning

Releases are versioned by **release date**, starting **2026.11.21**.

| Item | Format | Example |
|---|---|---|
| `versionName` (shown in About, used in the zip name) | `YYYY.MM.DD` — add `.N` for a 2nd, 3rd… release on the same day | `2026.11.21`, `2026.11.21.2` |
| `versionCode` / "Build number" | `YYYYMMDD × 100 + N` (N = 1 when omitted); derived automatically | `2026112101`, `2026112102` |
| Source zip | `Weather-v<versionName>.zip` | `Weather-v2026.11.21.zip` |

## Releasing
1. Change **only** `appVersionName` at the top of `app/build.gradle.kts` (versionCode follows; the build fails on a malformed value).
2. Add a `ChangelogEntry` with the same `versionName` in `feature/about/AboutInfo.kt`. The About screen shows only the entry
   that matches the installed version and never falls back to another release; `AboutInfoTest.installedVersionHasItsOwnChangelog`
   fails the build if the entry is missing.
3. Name the source archive `Weather-v<versionName>.zip`.

`versionCode` stays below Android's 2 147 483 647 limit until the year 2147, and always increases with the date.

## Other About-standard values
- Product website: `PRODUCT_WEBSITE` build-config field (`app/build.gradle.kts`). Blank → the entry is omitted. Currently `https://my-weather.patronhubdevs.com`
  (the My Weather address named in the PatronHubDevs About standard); it has **not** been verified as live from this environment.
- Publisher identity (`PatronHubDevs IT Services`, `https://patronhubdevs.com`) is fixed in `Publisher`.
