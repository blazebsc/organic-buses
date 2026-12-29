import Foundation
import WatchConnectivity

@available(iOS 16.1, *)
final class WatchSnapshotSender {
    static let shared = WatchSnapshotSender()
    private var observer: NSObjectProtocol?

    private init() {}

    func start() {
        guard WCSession.isSupported() else { return }
        let session = WCSession.default
        session.activate()
        observer = NotificationCenter.default.addObserver(
            forName: Notification.Name("OrganicBusesWatchSnapshot"),
            object: nil,
            queue: .main
        ) { [weak self] notification in
            self?.send(notification.userInfo ?? [:])
        }
    }

    private func send(_ info: [AnyHashable: Any]) {
        let session = WCSession.default
        guard session.activationState == .activated else { return }
        var payload: [String: Any] = [:]
        payload["title"] = (info["title"] as? String) ?? "Organic Buses"
        payload["subtitle"] = (info["subtitle"] as? String) ?? ""
        payload["lines"] = (info["lines"] as? String)?.split(separator: "\n").map(String.init) ?? []
        try? session.updateApplicationContext(payload)
    }
}
