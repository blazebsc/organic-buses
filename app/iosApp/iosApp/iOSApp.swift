import SwiftUI
import UIKit
import UserNotifications
import WidgetKit
import Combine
import Shared

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        if #available(iOS 16.1, *) {
            TripLiveActivityController.shared.start()
        }
        if #available(iOS 16.1, *) {
            WatchSnapshotSender.shared.start()
        }
        return true
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var composeID = UUID()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .id(composeID)
                .onOpenURL { url in
                    Platform_iosKt.doInitIosDeepLink(url: url.absoluteString)
                    composeID = UUID()
                }
                .onReceive(
                    NotificationCenter.default
                        .publisher(for: Notification.Name("OrganicBusesWidgetNeedsReload"))
                        .receive(on: RunLoop.main)
                ) { _ in
                    WidgetCenter.shared.reloadAllTimelines()
                }
        }
    }
}
