import SwiftUI
import UIKit
import CoreLocation
import Shared

final class LocationController: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private let host: IosHostState

    init(host: IosHostState) {
        self.host = host
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()
        manager.startUpdatingHeading()
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways:
            manager.startUpdatingLocation()
        default:
            break
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else { return }
        host.updateLocation(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude
        )
    }

    func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        let value = newHeading.trueHeading >= 0 ? newHeading.trueHeading : newHeading.magneticHeading
        host.updateHeading(degrees: value)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}

struct ComposeView: UIViewControllerRepresentable {
    let host: IosHostState

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(host: host)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    @StateObject private var location: LocationController
    private let host: IosHostState

    init() {
        let state = IosHostState()
        host = state
        _location = StateObject(wrappedValue: LocationController(host: state))
    }

    var body: some View {
        ComposeView(host: host)
            .ignoresSafeArea(.keyboard)
    }
}
