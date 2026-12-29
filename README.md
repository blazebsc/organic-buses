# Organic Buses

A free, open source transit app that works worldwide — live buses, ferries, trams and trains. No accounts, no keys for users, no tracking.

## Features

- Live nearby departures with route colours, destination, stop name, walking distance and live flags
- Swipe-down nearby sheet with active lines and an expandable inactive lines list
- Dark map with route lines, all region stops coloured by route, and live bus markers showing seconds since last GPS ping
- Pinned favourite routes and stops: star a route or stop to show a pinned strip on the home sheet; favourites persist across restarts on Android (`SharedPreferences`), web (`localStorage`) and iOS (`NSUserDefaults`). Active service alerts affecting a favourite route or stop trigger a local notification (Android, iOS via `UNUserNotificationCenter`, browser where notifications are allowed), with persisted deduplication across restarts
- Route detail with direction toggle, stop list, next departures and route-specific alerts
- GTFS route_type awareness: trams, metro, trains, ferries, trolleybuses and funiculars get matching map markers, mode labels and icons instead of all looking like buses
- Bike-share integration (CityBikes / GBFS): numbered free-bike station markers on the map and an expandable Bike share section on the home sheet with station distance, free bikes and empty docks wherever a CityBikes network is near the selected area
- Android alert delivery options in Alert settings: on-device alerts, optional 15-minute background alert polling (JobScheduler), ntfy-topic polling, or UnifiedPush distributor registration (Sunup / ntfy distributor app) backed by the Worker `/push/register` endpoint and 15-minute cron encrypted WebPush sender
- Crowdsourced crowding: "How busy is this route?" Seats / Standing / Packed reports stored in the Worker KV (45-minute window, one vote per client per route per window; repeat taps update the same vote), with crowd labels on route details and nearby departures
- Fare information from GTFS `fare_attributes.txt` / `fare_rules.txt`: price and currency, pay-on-board vs pay-before-boarding, transfer count/default and transfer validity shown on route details
- Localisation and accessibility: English/Spanish strings for the app UI, GO guidance, alerts, widget snapshots, share/diagnostics and accessible labels for the sheet, search fields, map controls and favourite state, selected from the device language
- Home-screen widgets: Android app widget and iOS WidgetKit widget (small/medium) show pinned-route departures when available, otherwise nearby departures, with destination, countdown, live flag, accessibility labels and tap-to-open; both read the latest snapshot published by the shared app
- Wear OS companion app (`app/wearApp`): receives the latest widget snapshot from the phone over the Wear Data Layer API and shows pinned/nearby departures on round watches
- iOS GO Live Activity: starting a GO trip publishes the current leg, detail and destination to the Lock Screen, Dynamic Island and StandBy; updates as the trip progresses and ends when GO closes
- Native offline maps on Android/desktop/iOS: once a region loads, MapLibre `OfflineStorage` downloads its style, glyphs and tiles for the region bounds and zoom range, shows progress (`Saving map for offline use · N%`) and stores the pack (`Map saved offline · X MB`); the world region catalog is cached locally so offline relaunches restore the selected region
- Stop boards with live-adjusted times
- Search stops and routes, and a trip planner with walking, direct and transfer trips
- Worldwide region catalog generated from Mobility Database and Organic Maps (2,532 regions in 84 countries: 196 with keyless live vehicles, 100 with keyed live feeds and 160 with service alerts). The region picker browses by country, city and operator, with ranked global city/region/provider/country search. Static timetables, live feeds and alerts are loaded on demand.
- Service alerts banner with active-period filtering and cleaned alert text, plus a full alerts overlay (effect labels, full descriptions, affected route badges) and route-specific alerts in line details
- Optional per-region free API key entry for keyed live feeds (stored on-device, passed through the Worker)
- Trip planner with leave-now, +30 min, +1 hr and arrive-by time options (via Transitous), selectable start stop (near you or any stop search), plus step-by-step details: walking legs, board/alight stops, times, live trip flags and an Open route action
- Live trip sharing: share a selected trip from trip steps or GO; the link encodes the itinerary and restores the trip detail on web, and native share sheets are used on Android/iOS
- GO trip guidance: live countdown to leave/board/get off/arrive (clock time for trips over an hour out), current-leg highlighting, milestones, leave-now and get-off alert banner, plus a compass/distance walking card with GPS distance, heading-relative direction arrow and at-stop alert; local notifications on Android, iOS (`UNUserNotificationCenter`) and web where allowed
- Departure reminders: schedule a local reminder 5 minutes before a planned trip departs from the journey details (AlarmManager notification on Android, `UNUserNotificationCenter` on iOS, browser Notification on web)
- Fifteen NZ regions and cities with timetables parsed on the device from GTFS, cached for offline reuse: Auckland, Christchurch/Canterbury, Dunedin, Gisborne, Hamilton/Waikato, Hawke's Bay, Invercargill/Southland, Manawatū-Whanganui, Marlborough, Nelson, Northland/Whangārei, Queenstown, Taranaki, Tauranga/Bay of Plenty and Wellington
- Live buses in Auckland, Christchurch, Dunedin, Gisborne, Hamilton, Hawke's Bay, Invercargill, Manawatū-Whanganui, Nelson, Northland, Queenstown, Taranaki, Tauranga and Wellington
- Transitous planner for keyless realtime trip times where their feeds publish GTFS-RT
- Optional Cloudflare Worker proxy for keyed live feeds in Auckland, Wellington and Christchurch
- Android, desktop and web (Kotlin/JS + MapLibre Compose); iOS target and Xcode host scaffold

See [docs/TRANSIT_PARITY.md](docs/TRANSIT_PARITY.md) for the feature-by-feature comparison against Transit, tracked gaps and external blockers.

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
- Generic GTFS-RT: the Worker `/gtfsrt` endpoint decodes standard VehiclePositions/TripUpdates protobuf and JSON feeds for any world region with a keyless feed, and passes optional user API keys through with `X-Upstream-Key` (and `keyParam`/`keyIn`). Service alerts use `/alerts?url=...`. The catalog is built by `tools/build_world_catalog.py`.
- Organic Maps gtfs-osm-matcher extras: `tools/build_world_catalog.py` merges match-report regions not already in Mobility Database (for example many Japanese municipal operators).
- Web CORS fallback: on Kotlin/JS, static GTFS feeds and the Horizons/Organic Maps JSON endpoints route through the Worker `/feed?url=...` endpoint, which only fetches hosts allowlisted from the catalog (`live-proxy/src/feed-hosts.js`).
- Not covered yet: Timaru/South Canterbury (MyWay by Metro is on-demand only, no fixed routes or public GTFS) and the West Coast (no local public bus service or GTFS; only commercial coaches)
- Keyless trip planning and realtime times: Transitous (`api.transitous.org`, community MOTIS)
- Bike share availability: CityBikes public API (`api.citybik.es`, keyless GBFS aggregator)
- Android alert delivery options in Alert settings: on-device alerts, optional 15-minute background alert polling (JobScheduler), ntfy-topic polling, or UnifiedPush distributor registration (Sunup / ntfy distributor app) backed by the Worker `/push/register` endpoint and 15-minute cron encrypted WebPush sender
- Crowdsourced crowding: Worker `/crowding/report` and `/crowding`, stored in Cloudflare KV (`CROWD_KV`)
- Basemap: CARTO Dark Matter and OpenFreeMap Liberty (OpenStreetMap data)

## Modules

- `core/` shared logic: APIs, GTFS parser, departures, planner, Transitous, live proxy client
- `app/shared/` Compose Multiplatform UI and MapLibre map
- `app/androidApp/` Android app (MapLibre map, widget, deep links)
- `app/wearApp/` Wear OS companion app (Data Layer snapshot receiver)
- `app/desktopApp/` desktop entry
- `app/webApp/` web entry (Kotlin/JS, ES modules, installable PWA)
- `web-proxy/` static-assets Worker hosting the PWA at buses.blake7.eu.org
- `app/iosApp/` iOS XcodeGen project and SwiftUI host (build on macOS)
- `live-proxy/` optional Cloudflare Worker for live vehicle positions
- `server/` unused Ktor scaffold

## Build

Requirements: JDK 21 and the Android SDK.

```sh
./gradlew :app:androidApp:assembleDebug
./gradlew :app:wearApp:assembleDebug
./gradlew :app:androidApp:installDebug
./gradlew :app:desktopApp:runBuses
./gradlew :core:jvmTest
```

### Web

```sh
./gradlew :app:webApp:jsBrowserDistribution
python3 -m http.server 8080 -d app/webApp/build/dist/js/productionExecutable
```

Then open http://localhost:8080. The production bundle is Kotlin/JS with ES modules and
MapLibre Compose's web runtime (Skiko WebAssembly). Web builds need Node.js/Yarn as managed by
the Kotlin Gradle plugin. Static GTFS fetches are CORS-proxied through the Worker `/feed` endpoint.

The web app is also an installable PWA with a Web App Manifest and service worker: the app shell,
previously loaded GTFS timetables, world catalog, alerts, bike-share responses and basemap
styles/sprites/glyphs/tiles are cached so the last viewed map and schedules render offline after an
online load; an Install action appears in the top bar when the browser offers installation.

LibreWolf / Firefox with `privacy.resistFingerprinting=true` is supported: the bootstrap lowers
the effective `devicePixelRatio` when WebGL reports a 2048px texture cap, so MapLibre Compose
can composite the map; if WebGL is blocked entirely, the loading screen explains how to allow it.

Deep links keep the address bar shareable and restore views on load:
`?region=<regionId>&route=<routeId|shortName>&stop=<stopId>&dest=<stopId|stopName>&trip=<token>`
(e.g. `?region=mdb-674&dest=750489` opens Cairns trip planning to Cairns Central Terminus). `trip`
carries an encoded selected journey so a shared trip reopens directly on its Trip steps detail.
Android also accepts `https://buses.blake7.eu.org/?...` (App Links verified against
`app/webApp/src/jsMain/resources/.well-known/assetlinks.json`; replace the debug signing fingerprint
with the release certificate before shipping a release APK) and `organicbuses://open?...` intent
links; iOS accepts the `organicbuses://` URL scheme. Deploy the
hosted PWA with `cd web-proxy && npx wrangler deploy` (see [web-proxy/README.md](web-proxy/README.md)).
Public URL: https://buses.blake7.eu.org

### iOS

Requires macOS with Xcode (Kotlin/Native iOS targets cannot build on Linux). See
[app/iosApp/README.md](app/iosApp/README.md) for the XcodeGen setup, linker flags and current
iOS wiring gaps (location updates and `NSUserDefaults` persistence).

### Unsigned IPA for sideloading / jailbreak

No App Store distribution is planned. Build an unsigned device `.ipa` for sideloaders (AltStore,
Sideloadly, etc. re-sign it) and jailbroken/TrollStore users:

```sh
scripts/build-ipa.sh
# → dist/OrganicBuses-unsigned.ipa
```

The script uses Release/iphoneos with code signing disabled, embeds the app extensions and zips
`Payload/OrganicBuses.app`. On Linux it uses `x86sim tool xcodebuild` when `xcodebuild` is absent.
Verified output: a ~19 MB arm64 IPA containing `Frameworks/Shared.framework`,
`PlugIns/OrganicBusesWidgetExtension.appex`, Live Activities support and the `organicbuses://`
URL scheme (no watchOS target). Sideloading tools may need to re-sign the embedded widget extension and grant the App
Group entitlement (`group.eu.org.blake7.organicbuses`) for the home widget snapshot.

## Optional live proxy

The app works without it. The public Worker at `https://organicbuses.blake7.eu.org` serves the keyless live feeds for Bay of Plenty, Waikato, Hawke's Bay, Taranaki, Nelson, Dunedin and Queenstown. Auckland, Wellington and Christchurch live buses use free agency API keys held as Worker secrets, enabled with "Live vehicle proxy" in the region picker. To run your own Worker, deploy `live-proxy/` and add the keys as secrets. See [live-proxy/README.md](live-proxy/README.md).

## Licence

MIT, see [LICENSE](LICENSE).

## External blockers

- **iOS build tooling:** verified on the x86sim iPhone 17 simulator via `x86sim tool xcodebuild`; a real device build still needs Xcode/macOS with signing.
