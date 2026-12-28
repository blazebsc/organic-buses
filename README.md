# Organic Buses

A free, open source bus app for New Zealand. No accounts, no keys for users, no tracking.

## Features

- Live nearby departures with route colours, destination, stop name, walking distance and live flags
- Swipe-down nearby sheet with active lines and an expandable inactive lines list
- Dark map with route lines, all region stops coloured by route, and live bus markers showing seconds since last GPS ping
- Route detail with direction toggle, stop list and next departures
- Stop boards with live-adjusted times
- Search stops and routes, and a trip planner with walking, direct and transfer trips
- Ten NZ regions with timetables parsed on the device from GTFS, cached for offline reuse
- Horizons (Palmerston North, Whanganui, Horowhenua) live vehicles via the public Dynamis API
- Transitous planner for keyless realtime trip times where their feeds publish GTFS-RT
- Optional Cloudflare Worker proxy for live vehicle dots in Auckland, Wellington and Christchurch
- Optional Organic Maps engine screen

## Data sources

- Region registry and feed URLs: Organic Maps gtfs-osm-matcher `match-report.json`
- Static timetables: each council or operator GTFS feed
- Horizons live data: `horizons.dynamis.live/api`
- Horizons static route stop lists (for nearby inactive lines): `goconnect.org.nz` GTFS zip
- Keyless trip planning and realtime times: Transitous (`api.transitous.org`, community MOTIS)
- Basemap: CARTO Dark Matter and OpenFreeMap Liberty (OpenStreetMap data)

## Modules

- `core/` shared logic: APIs, GTFS parser, departures, planner, Transitous, live proxy client
- `app/shared/` Compose Multiplatform UI and MapLibre map
- `app/androidApp/` Android app and Organic Maps engine screen
- `app/desktopApp/` desktop entry
- `live-proxy/` optional Cloudflare Worker for live vehicle positions
- `server/` unused Ktor scaffold

## Build

Requirements: JDK 21, Android SDK, and a local Organic Maps SDK build for the Android app.

The Android app uses a locally published Organic Maps SDK AAR (`0.0.0-sdk-check`). Build it from an `organicmaps` checkout placed next to this repo:

```sh
(cd ../organicmaps/android && ./gradlew -Parm64 -Px86_64 -PsdkVersion=0.0.0-sdk-check publishSdkForChecks)
```

If your checkout is elsewhere, set `ORGANIC_MAPS_SDK_REPO` or pass `-PorganicMapsSdkRepo=/path/to/repository`.

```sh
./gradlew :app:androidApp:assembleDebug
./gradlew :app:androidApp:installDebug
./gradlew :app:desktopApp:runBuses
```

## Optional live proxy

The app works without it. To show live bus dots in Auckland, Wellington and Christchurch, deploy the Worker in `live-proxy/` and add free API keys as Worker secrets. Then open the region picker in the app and turn on "Live vehicle proxy". See [live-proxy/README.md](live-proxy/README.md).

## Licence

MIT, see [LICENSE](LICENSE).
