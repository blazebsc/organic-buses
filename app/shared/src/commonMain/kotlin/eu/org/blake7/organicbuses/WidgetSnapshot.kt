package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.DepartureOption

internal data class WidgetSnapshot(
    val title: String,
    val subtitle: String,
    val lines: List<String>,
)

internal fun buildWidgetSnapshot(
    regionName: String,
    referenceLabel: String,
    rows: List<DepartureOption>,
    favoriteRouteIds: Set<String>,
    strings: AppStrings = EnglishStrings,
    maxLines: Int = 3,
): WidgetSnapshot {
    val sorted = rows.sortedWith(compareBy({ it.etaSecs }, { it.route.shortName.lowercase() }))
    val pinned = sorted.filter { it.route.id in favoriteRouteIds }
    val selected = (if (pinned.isNotEmpty()) pinned else sorted).take(maxLines.coerceAtLeast(1))
    val title = if (regionName.isNotBlank()) "Organic Buses · $regionName" else "Organic Buses"
    val subtitle = when {
        pinned.isNotEmpty() -> strings.pinnedDepartures
        referenceLabel.isNotBlank() -> "${strings.nearbyLabel} · $referenceLabel"
        else -> strings.nearbyDepartures
    }
    val lines = if (selected.isEmpty()) {
        listOf(strings.noUpcomingDepartures)
    } else {
        selected.map { formatWidgetDeparture(it, strings) }
    }
    return WidgetSnapshot(title = title, subtitle = subtitle, lines = lines)
}

private fun formatWidgetDeparture(departure: DepartureOption, strings: AppStrings): String {
    val route = departure.route.shortName.ifBlank {
        departure.route.longName.ifBlank { departure.route.id }
    }
    val toward = departure.headsign.trim()
    val eta = if (departure.minsUntil <= 0) strings.nowLabel else "${departure.minsUntil} ${strings.minLabel}"
    return buildString {
        append(route)
        if (toward.isNotBlank()) append(" → ").append(toward)
        append(" · ").append(eta)
        if (departure.live) append(" · ").append(strings.liveLabel)
    }
}
