package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.ServiceAlert
import eu.org.blake7.organicbuses.core.Stop

internal data class FavoriteAlertNotification(
    val key: String,
    val title: String,
    val message: String,
    val routeIds: Set<String>,
    val stopIds: Set<String> = emptySet(),
)

private fun alertKey(alert: ServiceAlert): String =
    alert.id.ifBlank {
        listOf(
            alert.header,
            alert.description,
            alert.start.toString(),
            alert.end.toString(),
            alert.routeIds.joinToString(","),
            alert.stopIds.joinToString(","),
        ).joinToString("|")
    }

private fun routeAffectedByAlert(route: Route, alert: ServiceAlert): Boolean =
    route.id in alert.routeIds || (route.shortName.isNotBlank() && route.shortName in alert.routeIds)

private fun stopLabel(stop: Stop): String =
    stop.name.ifBlank { stop.code }.ifBlank { stop.id }

/**
 * Active alerts affecting favourite routes or stops, one notification per alert, skipping alerts
 * already notified. Favourite IDs are matched against loaded routes and stops so alerts from
 * another region cannot match by coincidence.
 */
internal fun favoriteAlertNotifications(
    alerts: List<ServiceAlert>,
    routes: List<Route>,
    favoriteRouteIds: Set<String>,
    alreadyNotified: Set<String> = emptySet(),
    stops: List<Stop> = emptyList(),
    favoriteStopIds: Set<String> = emptySet(),
    strings: AppStrings = EnglishStrings,
): List<FavoriteAlertNotification> {
    if (alerts.isEmpty()) return emptyList()
    if (favoriteRouteIds.isEmpty() && favoriteStopIds.isEmpty()) return emptyList()
    val favoriteRoutes = if (favoriteRouteIds.isEmpty()) emptyList() else routes.filter { it.id in favoriteRouteIds }
    val favoriteStops = if (favoriteStopIds.isEmpty()) emptyList() else stops.filter { it.id in favoriteStopIds }
    if (favoriteRoutes.isEmpty() && favoriteStops.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    return alerts.mapNotNull { alert ->
        val key = alertKey(alert)
        if (key in alreadyNotified || !seen.add(key)) return@mapNotNull null
        val matchedRoutes = if (favoriteRoutes.isEmpty()) {
            emptyList()
        } else {
            favoriteRoutes.filter { routeAffectedByAlert(it, alert) }
        }
        val matchedStops = if (favoriteStops.isEmpty()) {
            emptyList()
        } else {
            favoriteStops.filter { it.id in alert.stopIds }
        }
        if (matchedRoutes.isEmpty() && matchedStops.isEmpty()) return@mapNotNull null
        val title = when {
            matchedRoutes.isNotEmpty() -> {
                val labels = matchedRoutes.map { it.shortName.ifBlank { it.id } }.distinct()
                if (labels.size == 1) {
                    strings.serviceAlertRoute(labels[0])
                } else {
                    strings.serviceAlertRoutes(labels.joinToString(", "))
                }
            }
            matchedStops.size == 1 -> strings.serviceAlertStop(stopLabel(matchedStops[0]))
            else -> strings.serviceAlertStops(matchedStops.map(::stopLabel).distinct().joinToString(", "))
        }
        val message = listOf(alert.header, alert.description)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" — ")
            .ifBlank {
                if (matchedRoutes.isNotEmpty()) {
                    strings.favouriteRouteAlertFallback()
                } else {
                    strings.favouriteStopAlertFallback()
                }
            }
        FavoriteAlertNotification(
            key = key,
            title = title,
            message = message,
            routeIds = matchedRoutes.mapTo(LinkedHashSet()) { it.id },
            stopIds = matchedStops.mapTo(LinkedHashSet()) { it.id },
        )
    }
}

internal const val MAX_NOTIFIED_ALERT_KEYS = 200

/** Adds newly delivered alert keys, keeps newest last, and bounds the persisted history. */
internal fun mergeNotifiedAlertKeys(
    existing: List<String>,
    newKeys: List<String>,
    maxEntries: Int = MAX_NOTIFIED_ALERT_KEYS,
): List<String> {
    val merged = LinkedHashSet<String>()
    existing.filterTo(merged) { it.isNotBlank() }
    for (key in newKeys) {
        if (key.isBlank()) continue
        merged.remove(key)
        merged.add(key)
    }
    while (merged.size > maxEntries.coerceAtLeast(1)) {
        merged.remove(merged.first())
    }
    return merged.toList()
}
