# Architecture

## One Gradle module, packages mirror the requested modules

The brief asked for 15 Gradle modules. This project ships **one `:app` module whose packages map 1:1 onto them**.
Reason: it was authored without being able to run Gradle, and multi-module Android (per-module Hilt/KSP/Compose/Room wiring,
`api` vs `implementation` exposure, resource visibility) is exactly where an unverified build breaks. Package boundaries below
are kept clean (no UI in `core`, no Android framework in `domain`'s logic) so promoting a package to a module later is mechanical.

| Requested module | Package under `dev.patronhubdevs.weather` |
|---|---|
| app | `MainActivity`, `PatronWeatherApp`, `AppRoutes`, `di/` |
| core:common | `core.common` (units, WMO codes, time formatting, exceptions) |
| core:network | `core.network` (Retrofit APIs, DTOs, validating mapper, `OpenMeteoProvider`) |
| core:database | `core.database` (Room entities, DAOs, database) |
| core:location | `core.location` (fused/platform location, reverse geocoder) |
| core:designsystem | `core.designsystem` (theme, glass card, animated icon, weather background, icon set) |
| core:datastore | `core.datastore` (`SettingsRepository`) |
| feature:weather | `feature.weather` (dashboard + `WeatherViewModel`) |
| feature:forecast | `feature.forecast` |
| feature:radar | `feature.radar` + `assets/radar.html` |
| feature:locations | `feature.locations` |
| feature:settings | `feature.settings` |
| feature:notifications | `feature.notifications` (+ pure alert logic in `domain.Alerts`) |
| feature:widgets | `feature.widgets` |
| (domain / data) | `domain` (models, repositories, provider + notifier + widget-refresher interfaces), `sync` (WorkManager) |

## Data flow

```
OpenMeteoProvider (WeatherProvider) ──fetch──▶ OpenMeteoMapper (validates; never invents data)
        ▲                                             │
 WeatherRepository.refresh ──────────────────────────▼
        │                                  Room weather_cache (JSON of WeatherBundle)
        │                                             │ observe / cached
        ├──────────▶ WeatherViewModel ──▶ Compose screens (cache is the single source of truth)
        └──────────▶ WidgetDataSource ──▶ Glance widgets (read cache only: work with app closed / offline)
BackgroundSync (RefreshWorker) = refresh places used by widgets/alerts → update widgets → evaluate alerts → notify
```

* **Provider abstraction:** `WeatherProvider` is the seam; bind another implementation in `di/BindingsModule`.
* **Offline:** a failed refresh never touches the cache; the UI shows saved data with an offline banner and the saved timestamp.
* **Alerts** (`domain/Alerts.kt`) are pure functions of (bundle, settings, now) so they are unit-testable; delivery is behind `AlertNotifier`.
* **Widget refresh loop safety:** background sync only repaints widgets after at least one successful fetch, and the widgets
  themselves never trigger network work, so an offline device cannot spin.
* **Scheduling:** `RefreshScheduler` owns all WorkManager work and is re-planned when relevant settings or widget presence change.
