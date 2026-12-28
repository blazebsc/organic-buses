# Organic Buses

A free, open source bus app for New Zealand. No accounts, no keys for users, no tracking.

## Features

- Live nearby departures with route colours, destination, stop name, walking distance and live flags
- Swipe-down nearby sheet with active lines and an expandable inactive lines list
- Dark map with route lines, all region stops coloured by route, and live bus markers showing seconds since last GPS ping
- Route detail with direction toggle, stop list and next departures
- Stop boards with live-adjusted times
- Search stops and routes, and a trip planner with walking, direct and transfer trips
- Worldwide region catalog generated from Mobility Database (about 1,400 regions in 75 countries, 145 with keyless live vehicles). The region picker browses by country then region, with global city/region/country search. Static timetables and live feeds are loaded on demand.
- Fifteen NZ regions and cities with timetables parsed on the device from GTFS, cached for offline reuse: Auckland, Christchurch/Canterbury, Dunedin, Gisborne, Hamilton/Waikato, Hawke's Bay, Invercargill/Southland, Manawatū-Whanganui, Marlborough, Nelson, Northland/Whangārei, Queenstown, Taranaki, Tauranga/Bay of Plenty and Wellington
- Live buses in Auckland, Christchurch, Dunedin, Gisborne, Hamilton, Hawke's Bay, Invercargill, Manawatū-Whanganui, Nelson, Northland, Queenstown, Taranaki, Tauranga and Wellington
- Transitous planner for keyless realtime trip times where their feeds publish GTFS-RT
- Optional Cloudflare Worker proxy for keyed live feeds in Auckland, Wellington and Christchurch
- Optional Organic Maps engine screen

## Data sources

- Region registry and feed URLs: Organic Maps gtfs-osm-matcher `match-report.json`
- Static timetables: each council or operator GTFS feed
- Horizons live data: `horizons.dynamis.live/api`
- Horizons static route stop lists (for nearby inactive lines): `goconnect.org.nz` GTFS zip
- Waikato and Nelson live data: Ride Guide (Radiola) realtime WebSocket, proxied by the Worker
- Bay of Plenty and Taranaki live data: public Baybus and Te Pahi GTFS-RT JSON endpoints
- Dunedin and Queenstown (Otago) live data: Orbus Mattersoft realtime WebSocket
- Hawke's Bay live data: Ride Guide realtime WebSocket
- Northland, Gisborne and Invercargill live data: Ride Guide realtime WebSocket via the Worker
- Gisborne, Marlborough and Invercargill static timetables: generated from the public Ride Guide schedule API by `tools/build_rideguide_gtfs.py` and committed under `feeds/`
- Generic GTFS-RT: the Worker `/gtfsrt` endpoint decodes standard VehiclePositions/TripUpdates protobuf and JSON feeds for any world region with a keyless feed. The catalog is built by `tools/build_world_catalog.py`.
- Not covered yet: Timaru/South Canterbury (MyWay by Metro is on-demand only, no fixed routes or public GTFS) and the West Coast (no local public bus service or GTFS; only commercial coaches)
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

The app works without it. The public Worker at `https://organicbuses.blake7.eu.org` serves the keyless live feeds for Bay of Plenty, Waikato, Hawke's Bay, Taranaki, Nelson, Dunedin and Queenstown. Auckland, Wellington and Christchurch live buses use free agency API keys held as Worker secrets, enabled with "Live vehicle proxy" in the region picker. To run your own Worker, deploy `live-proxy/` and add the keys as secrets. See [live-proxy/README.md](live-proxy/README.md).

## Licence

MIT, see [LICENSE](LICENSE).
