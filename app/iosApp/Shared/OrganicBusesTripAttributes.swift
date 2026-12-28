import Foundation
import ActivityKit

@available(iOS 16.1, *)
struct OrganicBusesTripAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var title: String
        var detail: String
        var destination: String
        var endsAtEpoch: Double
    }

    var tripId: String
}
