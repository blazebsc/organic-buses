import Foundation
import ActivityKit

@available(iOS 16.1, *)
final class TripLiveActivityController {
    static let shared = TripLiveActivityController()
    private var observer: NSObjectProtocol?

    private init() {}

    func start() {
        observer = NotificationCenter.default.addObserver(
            forName: Notification.Name("OrganicBusesTripLiveActivity"),
            object: nil,
            queue: .main
        ) { [weak self] notification in
            guard let info = notification.userInfo else { return }
            let active = (info["active"] as? Bool) ?? false
            let title = (info["title"] as? String) ?? ""
            let detail = (info["detail"] as? String) ?? ""
            let destination = (info["destination"] as? String) ?? ""
            let endsEpoch = Double((info["endsAtEpoch"] as? String) ?? "") ?? (Date().timeIntervalSince1970 + 1800)
            self?.update(
                active: active,
                title: title,
                detail: detail,
                destination: destination,
                endsAt: Date(timeIntervalSince1970: endsEpoch)
            )
        }
    }

    private func update(active: Bool, title: String, detail: String, destination: String, endsAt: Date) {
        if !active {
            for activity in Activity<OrganicBusesTripAttributes>.activities {
                Task {
                    if #available(iOS 16.2, *) {
                        await activity.end(nil, dismissalPolicy: .immediate)
                    } else {
                        await activity.end(using: nil, dismissalPolicy: .immediate)
                    }
                }
            }
            return
        }
        let state = OrganicBusesTripAttributes.ContentState(
            title: title,
            detail: detail,
            destination: destination,
            endsAtEpoch: endsAt.timeIntervalSince1970
        )
        if let existing = Activity<OrganicBusesTripAttributes>.activities.first {
            Task {
                if #available(iOS 16.2, *) {
                    let content = ActivityContent(state: state, staleDate: endsAt.addingTimeInterval(300))
                    await existing.update(content)
                } else {
                    await existing.update(using: state)
                }
            }
            return
        }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let attributes = OrganicBusesTripAttributes(tripId: destination.isEmpty ? "go" : destination)
        do {
            if #available(iOS 16.2, *) {
                let content = ActivityContent(state: state, staleDate: endsAt.addingTimeInterval(300))
                _ = try Activity.request(attributes: attributes, content: content, pushType: nil)
            } else {
                _ = try Activity.request(attributes: attributes, contentState: state, pushType: nil)
            }
        } catch {
            NSLog("Organic Buses live activity failed: \(error)")
        }
    }
}
