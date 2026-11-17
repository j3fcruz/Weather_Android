# Provider configuration guide

> Commercial-distribution analysis: **`docs/LICENSING_REVIEW.md`** (the free tiers described here do not cover a commercial release).

Checked against the providers' own pages on 15 Nov 2026. **Terms change: re-read them before shipping.**

## Weather, air quality, geocoding: Open-Meteo (chosen)

| Criterion | Open-Meteo |
|---|---|
| Forecast coverage | Global; 14-day daily, hourly (app requests 48 h) |
| API key | None for the free tier |
| Limits (free) | < 10,000 calls/day, 5,000/hour, 600/minute |
| Commercial use | **Not allowed on the free API.** Paid subscription plans exist for commercial use / higher volume |
| Attribution | Required (CC BY 4.0): visible link "Weather data by Open-Meteo.com" — shown in the dashboard, forecast and Settings |
| Air quality | Yes (`us_aqi`, PM2.5, PM10) via the Air Quality API |
| Radar / maps | **No** |
| Official severe-weather alerts | **No** (the app's "severe" feature is a forecast-derived advisory and labelled as such) |

Approximate request cost: one forecast + one air-quality call per refresh per place. With the default 60-minute interval and
a few widgets/places that is a few hundred calls/day, far below the free limit.

**Commercial / paid plan:** Open-Meteo's paid plans use an API key. *Do not put that key in this app* (anything in an APK can be
extracted). Run a small proxy that adds the key server-side and set `forecastBaseUrl` / `airQualityBaseUrl` / `geocodingBaseUrl`
to the proxy. Alternatively self-host Open-Meteo (AGPLv3) and point the same properties at it.

## Radar: RainViewer (chosen) + OpenStreetMap base map

* Free tier is for personal/educational/small-community use; no SLA. Not suitable for a commercial release without their consent.
* Since 1 Jan 2026: **past radar only** (10-minute steps), **max zoom 7**, one colour scheme, ~100 requests/IP/minute.
  The radar page therefore shows the last six frames and states this on screen.
* Attribution required ("Radar © RainViewer" + link) — shown in the map and Settings. OSM base tiles need
  "© OpenStreetMap contributors" and are subject to the OSM tile usage policy (fine for light use; use a commercial tile
  provider or self-hosting for heavy traffic).
* **Swap provider:** set `radarApiBase` to any RainViewer-v2-compatible host (e.g. a self-hosted LibreWXR) to remove the
  free-tier limits. For a different API shape, edit `app/src/main/assets/radar.html`.
* Leaflet is loaded from unpkg at runtime. For offline hardening, vendor `leaflet.js`/`leaflet.css` into `assets/` and
  tighten the page's Content-Security-Policy to `'self'`.

## Alternatives considered

Any provider with official alerts (e.g. national weather services' CAP feeds, or paid APIs) can be added by implementing
`WeatherProvider` (and an alert source) without touching the UI; none was integrated because it would need an API key or
region-specific terms that this project cannot hold for you.
