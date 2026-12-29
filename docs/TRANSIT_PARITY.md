# Transit parity matrix

Comparison of Organic Buses against the Transit app (Transit App, Inc.) as of December 2026.
Statuses describe this repository, not marketing claims. “Transit” reflects commonly available
features of the Transit app; some capabilities vary by city, agency feed and region.

## Matrix

| Capability | Transit | Organic Buses | Status |
| --- | --- | --- | --- |
| Nearby departures with route colours, destinations, stop names and live markers | Yes | Yes, including walking distance and live countdowns | Done |
| Real-time vehicle positions on a map | Yes | Yes, on a MapLibre dark map with seconds since last GPS ping | Done |
| Worldwide region/operator coverage | Yes | 2,532 regions in 84 countries from Mobility Database + Organic Maps; 196 keyless live feeds | Done |
| Trip planning (walk, transit, transfers) | Yes, multimodal | Yes, via Transitous; leave-now, +30 min, +1 hr, arrive-by, selectable origin | Done |
| Turn-by-turn GO guidance | Yes | Live countdowns, current-leg highlighting, leave/board/get-off/arrive milestones; walking compass/distance mode shows live distance, relative direction arrow and an at-stop alert | Done for transit legs and compass/distance walking guidance; street-by-street directions not included |
| Trip and departure notifications | Yes, including push | Local notifications for GO, departure reminders and leave/get-off alerts on Android, web and iOS (`UNUserNotificationCenter`); iOS foreground banners | Done while the app is running/scheduled; no remote APNs push |
| Service alerts | Yes | Active-period filtering, alerts overlay, affected route badges, route-specific alerts | Done |
| Disruption alerts for favourites | Yes | Favourite-route and favourite-stop alert matching with persisted per-alert deduplication and local notifications; Android offers 15-minute background alert polling, ntfy-topic polling and UnifiedPush distributor registration (Sunup/ntfy) in Alert settings, with Worker `/push/register` + 15-minute cron encrypted WebPush dispatch | Done on-device and via Worker push sender (Sunup runtime-verified); iOS APNs push not planned |
| Fare information | Yes | GTFS fare attributes/rules shown on route panels (price, currency, payment timing, transfers) | Done |
| Bike share | Yes (plus scooters in some cities) | Keyless CityBikes stations, free bikes/docks, map markers and home-sheet section | Done for bikes; scooters/ride-hail not integrated |
| Crowding / occupancy | Yes | Crowdsourced Seats / Standing / Packed reports stored in Worker KV (45-minute window) | Done (crowdsourced); agency occupancy feeds not ingested |
| Offline maps and schedules | Partial | Native MapLibre offline packs on Android/desktop/iOS; PWA shell, map and feed caches on web; cached world catalog | Done for maps/timetables; trip planning still needs network |
| Accounts and cross-device sync | Optional account sync | No accounts, no tracking; favourites/preferences stored on-device | Intentional privacy trade-off; no cross-device sync |
| Home-screen widgets / Live Activities / watch apps | Yes, on supported platforms | Android app widget and iOS WidgetKit widget (small/medium) read the shared pinned/nearby snapshot; iOS GO Live Activity shows current leg and countdown; Wear OS companion app receives the phone snapshot over the Wear Data Layer API | Partial: Android + iOS widgets, iOS GO Live Activity and Wear OS companion done; watchOS intentionally not implemented |
| Live trip sharing / share ETA with friends | Yes | Share trip link from trip steps or GO encodes the selected itinerary into a web link that restores the trip detail; native share sheets on Android/iOS and browser share/clipboard fallback | Done (share link opens the web app) |
| Deep links / web app | Yes (web + app links) | Installable PWA, shareable `?region=&route=&stop=&dest=&trip=` links; Android App Links for `https://buses.blake7.eu.org` verified on emulator plus `organicbuses://`; iOS handles `organicbuses://` | Partial: Android/web links and custom schemes done; iOS universal links / AASA need Apple Team ID |
| Walking turn-by-turn navigation | Yes | Compass/distance mode: live GPS distance and bearing to the next boarding stop or destination, device-heading-relative arrow, localised direction text, and an at-stop notification; north-up fallback without compass heading | Done for compass/distance mode (chosen scope); street-by-street routing not included |
| Scooters and ride-hail | Yes in some cities | Keyless bike share only; no scooter or ride-hail providers | Out of scope for now |
| Cross-device account sync | Optional account sync | No accounts; favourites/settings stay on-device | Out of scope / intentional no-account design |
| Official crowding / occupancy feeds | Yes, where agencies publish them | Crowdsourced reports only | Out of scope for now |
| Keyed agency feeds without server-stored user keys | Yes (account-based in some regions) | Optional per-region keys stored on-device and passed through the Worker | Done |
| Languages and accessibility | Multiple languages; platform accessibility | English + Spanish strings for the entire visible UI (home/sheet/map, search, region picker, journey/route/stop, GO, alerts, crowds/fares, share, diagnostics, widgets); localised accessibility labels for sheet, search fields, clear buttons, map controls, widget cards and favourite state | Done for app-owned UI and controls; upstream network/feed error text shown as received |

## External blockers

- **iOS distribution:** no App Store release planned; sideloaders/jailbroken users get an unsigned
  `.ipa` built with `scripts/build-ipa.sh`. Signing and installing on a stock device still require
  the user's own signing tool/account.
- **Background push:** local notifications cover open/polling paths; Android offers optional
  15-minute background alert polling, ntfy-topic polling and UnifiedPush distributor registration
  (Sunup/ntfy distributor apps via the UnifiedPush Android connector). The app registers its
  endpoint, WebPush keys and favourite routes with the Worker (`POST /push/register`), and a
  15-minute cron trigger polls registered alerts feeds and sends matching alerts as encrypted
  WebPush notifications. iOS APNs push is out of scope without Apple Developer Program credentials.
- **iOS universal links / AASA (not planned without Apple Developer Program):** `organicbuses://`
  links and Android App Links are implemented; Apple universal links need an Apple Team ID in
  `apple-app-site-association` plus Associated Domains entitlement, so they are out of scope for the
  sideload-only iOS distribution.

## Next achievable gap

All agreed in-repo parity items are implemented, including the chosen compass/distance walking
guidance mode. watchOS, iOS closed-app APNs push, iOS universal links/AASA and street-by-street
routing are intentionally out of scope.

## Verification notes

- Android alert delivery runtime-verified on RFCW80JVHKP: mock `/alerts` via `adb reverse` + forced JobScheduler job delivered `Test alert route 107`; mock ntfy topic delivered `ntfy test alert`; UnifiedPush end-to-end verified with the Sunup distributor (`org.unifiedpush.distributor.sunup`) and a WebPush message accepted by Mozilla autopush (HTTP 201), delivered to the app `PushService` and shown as notification `UnifiedPush test 2` / `Sunup delivered this alert`.
- Unsigned IPA rebuilt from updated iOS source (`cb2dca9`): `dist/OrganicBuses-unsigned.ipa`, 19 MB, SHA-256 `3ee03773619464b16bd43fc60ad22062103d8bf3f003d30216544874f4982562`; contains arm64 `OrganicBuses`, `Shared.framework`, WidgetKit extension, compiles the GO compass/distance strings, `organicbuses://` scheme and `NSSupportsLiveActivities=true`, with no watch directory. Stock-device installation still requires sideload signing.
- UnifiedPush Worker sender runtime-verified: production Worker version `6295b5fa-88fe-43f4-abec-76a5f8f4ef6a` (15-minute cron `*/15 * * * *`) stored the phone's Sunup endpoint, WebPush keys and favourite route `107` via app `POST /push/register`. `POST /push/dispatch` (admin token) and the deployed cron sender ran in Cloudflare production; with the subscription temporarily pointed at Adelaide Metro's public GTFS-RT service alerts feed and route `245`, the Worker matched active alerts, encrypted them (RFC 8291), delivered via Mozilla autopush, and the phone showed the real alerts (`Stop closure - Stop 2 South Rd...`); a later cron run re-delivered a cleared alert and updated `lastCheckedAt`/`seen`. Subscription and 15-minute cron were then restored. The phone's current Horizons region has no alerts feed, so its live `alertsUrl` is empty; regions with a GTFS-RT alerts URL register it automatically.
- Walking compass/distance guidance runtime-verified on RFCW80JVHKP (`walk_build` tests: 35 shared JVM tests): GO showed `Walk 120 m to 65 Brightwater Tce` with a rotating direction arrow and relative instruction; a second trip with the stop at the current position showed `You're at 65 Brightwater Tce` and delivered the notification `At the stop` / `You're at 65 Brightwater Tce`. Deep-link destination restore race fixed by loading each region once.
