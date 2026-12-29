import SwiftUI
import WatchConnectivity

final class SnapshotModel: NSObject, ObservableObject, WCSessionDelegate {
    @Published var title = "Organic Buses"
    @Published var subtitle = "Waiting for phone"
    @Published var lines: [String] = []

    override init() {
        super.init()
        if WCSession.isSupported() {
            let session = WCSession.default
            session.delegate = self
            session.activate()
        }
    }

    func session(_ session: WCSession, activationDidCompleteWith activationState: WCSessionActivationState, error: Error?) {
        apply(session.receivedApplicationContext)
    }

    func session(_ session: WCSession, didReceiveApplicationContext applicationContext: [String: Any]) {
        DispatchQueue.main.async { self.apply(applicationContext) }
    }

    private func apply(_ context: [String: Any]) {
        guard !context.isEmpty else { return }
        if let title = context["title"] as? String { self.title = title }
        if let subtitle = context["subtitle"] as? String { self.subtitle = subtitle }
        if let lines = context["lines"] as? [String] { self.lines = lines }
    }
}

struct WatchContentView: View {
    @ObservedObject var model: SnapshotModel

    var body: some View {
        ScrollView {
            VStack(spacing: 4) {
                Text("Organic Buses")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(Color(red: 0.21, green: 0.77, blue: 0.42))
                Text(model.title)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundColor(.white)
                    .multilineTextAlignment(.center)
                Text(model.subtitle)
                    .font(.system(size: 10))
                    .foregroundColor(Color(red: 0.6, green: 0.66, blue: 0.72))
                    .multilineTextAlignment(.center)
                if model.lines.isEmpty {
                    Text("Open Organic Buses on your phone to sync departures")
                        .font(.system(size: 11))
                        .foregroundColor(Color(red: 0.6, green: 0.66, blue: 0.72))
                        .multilineTextAlignment(.center)
                        .padding(.top, 4)
                } else {
                    ForEach(Array(model.lines.prefix(3).enumerated()), id: \.offset) { _, line in
                        Text(line)
                            .font(.system(size: 12))
                            .foregroundColor(Color(red: 0.91, green: 0.93, blue: 0.96))
                            .multilineTextAlignment(.center)
                            .padding(.top, 2)
                    }
                }
            }
            .padding(.horizontal, 8)
        }
        .background(Color(red: 0.043, green: 0.059, blue: 0.078))
        .accessibilityElement(children: .combine)
    }
}

@main
struct OrganicBusesWatchApp: App {
    @StateObject private var model = SnapshotModel()

    var body: some Scene {
        WindowGroup {
            WatchContentView(model: model)
        }
    }
}
