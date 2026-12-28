# Organic Buses iOS app

The shared Compose UI lives in `app/shared`. The iOS targets (`iosArm64`, `iosSimulatorArm64`) build a
static `Shared.framework`; MapLibre Compose supplies the Metal map runtime.

Building requires macOS with Xcode 16 or newer (Kotlin/Native iOS targets cannot build on Linux).

## Build

```sh
brew install xcodegen   # once
cd app/iosApp
xcodegen generate
open OrganicBuses.xcodeproj
```

Run the `OrganicBuses` scheme on an iOS 15.5+ simulator or device. The pre-build script runs
`./gradlew :app:shared:embedAndSignAppleFrameworkForXcode`, which builds and embeds `Shared.framework`.

The Xcode target links `-lc++` and `-lz`; MapLibre Compose also needs Metal, CoreFoundation,
CoreGraphics, CoreText, Foundation, ImageIO and QuartzCore (all auto-linked via Swift/UIKit imports,
but add them under Other Linker Flags if the linker asks).

## Host wiring

- `ContentView.swift` owns a `CLLocationManager` (`LocationController`) and forwards updates to
  `IosHostState.updateLocation(latitude:longitude:)`, which feeds the shared Compose `App`.
- `IosHostState` in `app/shared/src/iosMain/.../MainViewController.kt` persists region, favourites
  (routes and stops), proxy settings and keyed API keys in `NSUserDefaults`.
- GTFS zip caching on iOS is still in-memory (`core/src/iosMain/.../FeedCache.ios.kt`); add
  `NSFileManager` caching if cold-start feed reloads need to be avoided.
- This wiring has not been compiled yet: iOS Kotlin/Native targets require macOS with Xcode.
