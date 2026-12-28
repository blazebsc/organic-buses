package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.ServiceAlert

internal data class FavoriteAlertNotification(
    val key: String,
    val title: String,
    val message: String,
    val routeIds: Set<String>,
)

private fun alertKey(alert: ServiceAlert): String =
    alert.id.ifBlank {
        listOf(
            alert.header,
            alert.description,
            alert.start.toString(),
            alert.end.toString(),
            alert.routeIds.joinToString(","),
        ).joinToString("|")
    }

private fun routeAffectedByAlert(route: Route, alert: ServiceAlert): Boolean =
    route.id in alert.routeIds || (route.shortName.isNotBlank() && route.shortName in alert.routeIds)

/**
 * Active alerts affecting favourite routes, one notification per alert, skipping alerts already
 * notified in this session. Favourite IDs are matched against the loaded routes so alerts from
 * another region cannot match by coincidence.
 */
internal fun favoriteAlertNotifications(
    alerts: List<ServiceAlert>,
    routes: List<Route>,
    favoriteRouteIds: Set<String>,
    alreadyNotified: Set<String> = emptySet(),
): List<FavoriteAlertNotification> {
    if (favoriteRouteIds.isEmpty() || alerts.isEmpty() || routes.isEmpty()) return emptyList()
    val favoriteRoutes = routes.filter { it.id in favoriteRouteIds }
    if (favoriteRoutes.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    return alerts.mapNotNull { alert ->
        val key = alertKey(alert)
        if (key in alreadyNotified || !seen.add(key)) return@mapNotNull null
        val matched = favoriteRoutes.filter { routeAffectedByAlert(it, alert) }
        if (matched.isEmpty()) return@mapNotNull null
        val labels = matched.map { it.shortName.ifBlank { it.id } }.distinct()
        val title = if (labels.size == 1) {
            "Service alert: Route ${labels[0]}"
        } else {
            "Service alert: Routes ${labels.joinToString(", ")}"
        }
        val message = listOf(alert.header, alert.description)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" — ")
            .ifBlank { "A service alert affects your favourite route." }
        FavoriteAlertNotification(
            key = key,
            title = title,
            message = message,
            routeIds = matched.mapTo(LinkedHashSet()) { it.id },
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
