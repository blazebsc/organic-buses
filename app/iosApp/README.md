# Organic Buses iOS app

The shared Compose UI lives in `app/shared`. The iOS targets (`iosArm64`, `iosSimulatorArm64`) build a
dynamic `Shared.framework` (`isStatic = false`); MapLibre Compose supplies the Metal map runtime.
The dynamic framework is linked and embedded into `OrganicBuses.app/Frameworks` by the pre-build
`embedAndSignAppleFrameworkForXcode` task (a static framework produced an invalid-`__objc_selrefs`
crash under x86sim).

The generated `OrganicBuses.xcodeproj` and `iosApp/Info.plist` are checked in; regenerate them after
editing `project.yml`:

```sh
cd app/iosApp
xcodegen generate
```

`Info.plist` includes `CADisableMinimumFrameDurationOnPhone` (required by Compose Multiplatform on
ProMotion iPhones) and `NSLocationWhenInUseUsageDescription`.

## Build

On macOS with Xcode 16+:

```sh
cd app/iosApp
xcodegen generate
open OrganicBuses.xcodeproj
```

On Linux with x86sim/xtool (verified against the iPhone 17 iOS 27.2 simulator):

```sh
cd app/iosApp
x86sim tool xcodebuild -project OrganicBuses.xcodeproj -scheme OrganicBuses \
  -destination "generic/platform=iOS Simulator" -configuration Debug \
  -derivedDataPath /tmp/opencode/DerivedData-OrganicBuses ENABLE_DEBUG_DYLIB=NO build
x86sim --phone "iPhone 17" install /tmp/opencode/DerivedData-OrganicBuses/Build/Products/Debug-iphonesimulator/OrganicBuses.app
x86sim --phone "iPhone 17" launch --terminate-running-process eu.org.blake7.organicbuses
```

Pass `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES` when the framework is already built and only Swift/plist
inputs changed.

The Xcode target links `-lc++` and `-lz`; MapLibre Compose also needs Metal, CoreFoundation,
CoreGraphics, CoreText, Foundation, ImageIO and QuartzCore (all auto-linked via Swift/UIKit imports,
but add them under Other Linker Flags if the linker asks).

## Host wiring

- `ContentView.swift` owns a `CLLocationManager` (`LocationController`) and forwards updates to
  `IosHostState.updateLocation(latitude:longitude:)`, which feeds the shared Compose `App`.
- `IosHostState` in `app/shared/src/iosMain/.../MainViewController.kt` persists region, favourites
  (routes and stops), proxy settings and keyed API keys in `NSUserDefaults`.
- Local notifications use `UNUserNotificationCenter` in `Platform.ios.kt` for GO alerts, departure
  reminders and favourite-route/stop disruption alerts, with per-alert dedupe keys persisted in
  `NSUserDefaults`; `AppDelegate` in `iOSApp.swift` presents banners while the app is foreground.
- Trip sharing opens the native `UIActivityViewController` share sheet from `Platform.ios.kt`.
- The app registers the `organicbuses://` URL scheme (`CFBundleURLTypes` in `project.yml`);
  `iOSApp.swift` forwards opened URLs to `initIosDeepLink` and recreates the Compose host so
  `?region=&dest=&trip=` links restore the shared trip or destination.
- `Shared/OrganicBusesTripAttributes.swift` defines the ActivityKit attributes used by both the
  app and widget extension. During GO mode `Platform.ios.kt` posts `OrganicBusesTripLiveActivity`
  updates with the current leg/countdown/destination; `LiveActivityController.swift` starts,
  updates and ends the live activity, and `Widget/OrganicBusesWidget.swift` provides the Lock
  Screen/Dynamic Island UI (`NSSupportsLiveActivities` in `Info.plist`).
- `Widget/OrganicBusesWidget.swift` is a WidgetKit extension (`OrganicBusesWidgetExtension`) that
  reads the latest widget snapshot from the shared App Group `group.eu.org.blake7.organicbuses`.
  Both targets carry App Group entitlements; `Platform.ios.kt` writes `title`, `subtitle` and
  `lines` to the suite and posts `OrganicBusesWidgetNeedsReload`, which `iOSApp.swift` turns into
  `WidgetCenter.shared.reloadAllTimelines()`.
- Verified on the simulator: live map/home with arrivals, simulated location ("Near you" and the
  map blue dot), favourite toggle persisted in `NSUserDefaults` (`favorites = 107`), and the pinned
  route surviving a terminate/relaunch.
- GTFS zip caching on iOS is still in-memory (`core/src/iosMain/.../FeedCache.ios.kt`); add
  `NSFileManager` caching if cold-start feed reloads need to be avoided.
