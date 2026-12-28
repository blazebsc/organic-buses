package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.ServiceAlert
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoriteAlertsTest {
    private val routes = listOf(
        Route(id = "route-107", shortName = "107"),
        Route(id = "route-122", shortName = "122"),
        Route(id = "route-999", shortName = "999"),
    )

    @Test
    fun matchesFavoriteRouteByIdAndShortNameOnly() {
        val alerts = listOf(
            ServiceAlert(id = "a1", header = "Detour", description = "Route 107 diverted", routeIds = listOf("route-107")),
            ServiceAlert(id = "a2", header = "Cancelled", routeIds = listOf("122")),
            ServiceAlert(id = "a3", header = "Other route", routeIds = listOf("route-999")),
        )

        val notifications = favoriteAlertNotifications(
            alerts = alerts,
            routes = routes,
            favoriteRouteIds = setOf("route-107", "route-122"),
        )

        assertEquals(listOf("a1", "a2"), notifications.map { it.key })
        assertEquals("Service alert: Route 107", notifications[0].title)
        assertEquals("Detour — Route 107 diverted", notifications[0].message)
        assertEquals(setOf("route-107"), notifications[0].routeIds)
        assertEquals("Service alert: Route 122", notifications[1].title)
    }

    @Test
    fun skipsAlreadyNotifiedAndDeduplicatesBlankIds() {
        val alert = ServiceAlert(id = "", header = "Road closed", description = "No service", routeIds = listOf("107"))
        val alerts = listOf(alert, alert.copy())

        val first = favoriteAlertNotifications(
            alerts = alerts,
            routes = routes,
            favoriteRouteIds = setOf("route-107"),
        )
        assertEquals(1, first.size)
        assertTrue(first.single().key.isNotBlank())

        val second = favoriteAlertNotifications(
            alerts = alerts,
            routes = routes,
            favoriteRouteIds = setOf("route-107"),
            alreadyNotified = setOf(first.single().key),
        )
        assertTrue(second.isEmpty())
    }

    @Test
    fun combinesFavouriteRoutesIntoOneNotification() {
        val alert = ServiceAlert(
            id = "multi",
            header = "City disruption",
            description = "Buses delayed",
            routeIds = listOf("route-107", "route-122"),
        )

        val notifications = favoriteAlertNotifications(
            alerts = listOf(alert),
            routes = routes,
            favoriteRouteIds = setOf("route-107", "route-122"),
        )

        assertEquals(1, notifications.size)
        assertEquals("Service alert: Routes 107, 122", notifications.single().title)
        assertEquals(setOf("route-107", "route-122"), notifications.single().routeIds)
    }

    @Test
    fun ignoresFavoritesFromOtherRegionsAndEmptyFavorites() {
        assertTrue(
            favoriteAlertNotifications(
                alerts = listOf(ServiceAlert(id = "a1", routeIds = listOf("route-107"))),
                routes = routes,
                favoriteRouteIds = emptySet(),
            ).isEmpty(),
        )
        assertTrue(
            favoriteAlertNotifications(
                alerts = listOf(ServiceAlert(id = "a1", routeIds = listOf("other-region-route"))),
                routes = routes,
                favoriteRouteIds = setOf("other-region-route"),
            ).isEmpty(),
        )
    }

    @Test
    fun persistedKeysSurviveRestartAndStayBounded() {
        val alert = ServiceAlert(id = "a1", header = "Detour", routeIds = listOf("107"))
        val first = favoriteAlertNotifications(
            alerts = listOf(alert),
            routes = routes,
            favoriteRouteIds = setOf("route-107"),
        ).single()
        val persisted = mergeNotifiedAlertKeys(emptyList(), listOf(first.key))

        // Fresh process loads the saved keys and must not notify the same alert again.
        assertTrue(
            favoriteAlertNotifications(
                alerts = listOf(alert),
                routes = routes,
                favoriteRouteIds = setOf("route-107"),
                alreadyNotified = persisted.toSet(),
            ).isEmpty(),
        )

        val bounded = mergeNotifiedAlertKeys(listOf("old-1", "old-2"), listOf("new-1", "old-1"), maxEntries = 2)
        assertEquals(listOf("new-1", "old-1"), bounded)
        assertEquals(listOf("new-1", "old-1"), mergeNotifiedAlertKeys(listOf("new-1", "old-1"), emptyList(), maxEntries = 2))
    }
}
