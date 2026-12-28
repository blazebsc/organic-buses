import SwiftUI
import WidgetKit

private let appGroup = "group.eu.org.blake7.organicbuses"

struct OrganicBusesEntry: TimelineEntry {
    let date: Date
    let title: String
    let subtitle: String
    let lines: [String]
}

struct OrganicBusesProvider: TimelineProvider {
    func placeholder(in context: Context) -> OrganicBusesEntry {
        OrganicBusesEntry(
            date: Date(),
            title: "Organic Buses",
            subtitle: "Nearby departures",
            lines: ["107 → Terrace End · 3 min", "108 → Rugby St · 8 min"]
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (OrganicBusesEntry) -> Void) {
        completion(load())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<OrganicBusesEntry>) -> Void) {
        let entry = load()
        let refresh = Date().addingTimeInterval(15 * 60)
        completion(Timeline(entries: [entry], policy: .after(refresh)))
    }

    private func load() -> OrganicBusesEntry {
        let defaults = UserDefaults(suiteName: appGroup)
        let title = defaults?.string(forKey: "title") ?? "Organic Buses"
        let subtitle = defaults?.string(forKey: "subtitle") ?? "Open app to load departures"
        let raw = defaults?.string(forKey: "lines") ?? ""
        let lines = raw.split(separator: "\n").map(String.init).filter { !$0.isEmpty }
        return OrganicBusesEntry(
            date: Date(),
            title: title,
            subtitle: subtitle,
            lines: lines.isEmpty ? ["No upcoming departures"] : lines
        )
    }
}

struct OrganicBusesWidgetView: View {
    let entry: OrganicBusesEntry
    @Environment(\.widgetFamily) private var family

    private var visibleLines: [String] {
        Array(entry.lines.prefix(family == .systemSmall ? 2 : 3))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(entry.title)
                .font(.system(size: 13, weight: .bold))
                .foregroundColor(.white)
                .lineLimit(1)
            Text(entry.subtitle)
                .font(.system(size: 10))
                .foregroundColor(Color(red: 0.6, green: 0.66, blue: 0.72))
                .lineLimit(1)
            Spacer(minLength: 2)
            ForEach(Array(visibleLines.enumerated()), id: \.offset) { _, line in
                Text(line)
                    .font(.system(size: 12))
                    .foregroundColor(Color(red: 0.91, green: 0.93, blue: 0.96))
                    .lineLimit(1)
            }
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .padding(12)
        .widgetBackground(Color(red: 0.043, green: 0.059, blue: 0.078))
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(entry.title), \(entry.subtitle), \(visibleLines.joined(separator: ", "))")
    }
}

private extension View {
    @ViewBuilder func widgetBackground(_ color: Color) -> some View {
        if #available(iOS 17.0, *) {
            containerBackground(color, for: .widget)
        } else {
            background(color)
        }
    }
}

@main
struct OrganicBusesWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "OrganicBusesWidget", provider: OrganicBusesProvider()) { entry in
            OrganicBusesWidgetView(entry: entry)
        }
        .configurationDisplayName("Organic Buses")
        .description("Pinned or nearby departures")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
