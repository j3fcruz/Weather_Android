# Licensing review for commercial distribution

Reviewed 15 Nov 2026 from the providers' own pages and search summaries. **This is engineering due diligence, not legal advice;
confirm each point with the provider (and a lawyer) before shipping.** Because the publisher is a company
(PatronHubDevs IT Services), distribution of this app should be treated as **commercial** unless a provider says otherwise in writing.
Do not assume a free tier covers it.

## Conclusion

**The app as configured is NOT cleared for commercial distribution.** Two of its three network providers' free terms exclude it, and the third needs a change.

| Provider / component | What the app uses it for | Terms found | Commercial distribution? | Action |
|---|---|---|---|---|
| **Open-Meteo free API** (`api.open-meteo.com`, `air-quality-api…`, `geocoding-api…`) | Forecast, air quality, city search | Free API is for **non-commercial** use only: < 10,000 calls/day, 5,000/hour, 600/minute, no SLA; attribution required. Paid Standard / Professional / Enterprise plans give a commercial licence on a dedicated host (`customer-api.open-meteo.com`) with an API key in the URL (`&apikey=`). Open-Meteo's own announcement lists Professional at $99/month (5 M calls); Standard price/limits (1 M calls/month) should be confirmed on the live pricing page. | **No** on the free tier | Buy a plan (or self-host, AGPLv3). **Put the API key in a server-side proxy, never in the APK**, then set `forecastBaseUrl`/`airQualityBaseUrl`/`geocodingBaseUrl`. Ask Open-Meteo whether the Geocoding and Air Quality APIs are covered by the plan you buy. |
| Open-Meteo **data** licence | The returned data | CC BY 4.0 (attribution), which itself permits commercial reuse. This is *separate* from API access terms above. | Yes, with attribution | Keep the visible "Weather data by Open-Meteo.com" link (already present). |
| **RainViewer** public radar API | Radar overlay | Free for **personal, educational and small-scale community** use; "not intended for high-volume commercial applications"; no SLA. Since 1 Jan 2026: past frames only, max zoom 7, ~100 requests/IP/minute. Attribution with link required. | **No** (not without their consent) | Obtain written permission/commercial terms, or point `radarApiBase` at a self-hosted RainViewer-v2-compatible server, or replace the radar provider. |
| **OpenStreetMap public tile server** (`tile.openstreetmap.org`) | Radar base map | Run by volunteers/donations; apps **must** send an identifiable, unique User-Agent (blocked otherwise), attribution required; heavy use must move to own/third-party tile servers; commercial users are advised to run their own tiles. | **Not for production-scale use** | UA fix applied in `RadarScreen.kt`. Before launch use a commercial tile provider or self-host. The OSM *data* (ODbL) is commercially usable with attribution; the *free tile server* is the limit. |
| **Leaflet** (loaded from `unpkg.com` at runtime) | Map rendering | Leaflet is permissively licensed (BSD-style); unpkg is a free public CDN with no SLA. | Likely yes | Vendor `leaflet.js`/`.css` into `assets/` (privacy: avoids a third-party request; reliability). Verify the licence text ships with it. |
| Android `Geocoder`, Google Play services location | Naming the current place; location | Platform API / Google Play services terms apply. | Yes (standard Android terms) | Disclose in your privacy policy that coordinates may go to the device's geocoding backend. |

## Privacy / store-listing notes

Coordinates are sent to Open-Meteo (forecast), and tile/radar requests reveal the user's IP and viewed area to OSM and RainViewer
(and to unpkg for Leaflet). A Play Store listing needs a privacy policy and Data-safety form reflecting this.

## Cost sanity check (free vs paid)

One forecast + one air-quality request per place per refresh. With a 60-minute default interval: ≈ 48 calls/day/place from a
single device, so 1,000 daily active users with ~2 places ≈ 100k calls/day. That exceeds the *free* quota by 10× and is the
scale at which a paid plan (1 M calls/month ≈ 33k/day) also needs checking. Consider server-side caching in the proxy.
