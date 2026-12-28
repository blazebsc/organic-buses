package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.DepartureOption
import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.Trip
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetSnapshotTest {
    private fun departure(
        routeId: String,
        shortName: String,
        headsign: String,
        etaSecs: Int,
        minsUntil: Int,
        live: Boolean = false,
    ) = DepartureOption(
        route = Route(id = routeId, shortName = shortName),
        trip = Trip(id = "trip-$routeId"),
        stopId = "stop-1",
        headsign = headsign,
        directionId = "dir-1",
        scheduledSecs = etaSecs,
        etaSecs = etaSecs,
        minsUntil = minsUntil,
        live = live,
    )

    @Test
    fun prioritisesPinnedRouteDeparturesAndBoundsLines() {
        val rows = listOf(
            departure("r101", "101", "Massey", 60, 1, live = true),
            departure("r107", "107", "Terrace End", 300, 5),
            departure("r122", "122", "City West", 120, 2),
            departure("r106", "106", "Pioneer Highway", 180, 3),
        )
        val snapshot = buildWidgetSnapshot(
            regionName = "Manawatū-Whanganui",
            referenceLabel = "Palmerston North city centre",
            rows = rows,
            favoriteRouteIds = setOf("r107", "r122", "r106"),
        )
        assertEquals("Organic Buses · Manawatū-Whanganui", snapshot.title)
        assertEquals("Pinned departures", snapshot.subtitle)
        assertEquals(
            listOf(
                "122 → City West · 2 min",
                "106 → Pioneer Highway · 3 min",
                "107 → Terrace End · 5 min",
            ),
            snapshot.lines,
        )
    }

    @Test
    fun fallsBackToNearbyDeparturesWhenNoPinnedRouteHasRows() {
        val rows = listOf(
            departure("r101", "101", "Massey", 30, 0, live = true),
            departure("r102", "102", "Maxwells Line", 120, 2),
        )
        val snapshot = buildWidgetSnapshot(
            regionName = "Manawatū-Whanganui",
            referenceLabel = "Near you",
            rows = rows,
            favoriteRouteIds = setOf("r999"),
        )
        assertEquals("Nearby · Near you", snapshot.subtitle)
        assertEquals(
            listOf("101 → Massey · now · live", "102 → Maxwells Line · 2 min"),
            snapshot.lines,
        )
    }

    @Test
    fun handlesEmptyRowsAndBlankLabels() {
        val snapshot = buildWidgetSnapshot(
            regionName = "",
            referenceLabel = "",
            rows = emptyList(),
            favoriteRouteIds = emptySet(),
        )
        assertEquals("Organic Buses", snapshot.title)
        assertEquals("Nearby departures", snapshot.subtitle)
        assertEquals(listOf("No upcoming departures"), snapshot.lines)
    }

    @Test
    fun localisesWidgetSnapshotStrings() {
        val rows = listOf(departure("r107", "107", "Terrace End", 30, 0, live = true))
        val snapshot = buildWidgetSnapshot(
            regionName = "Manawatū-Whanganui",
            referenceLabel = "Centro",
            rows = rows,
            favoriteRouteIds = setOf("r107"),
            strings = appStringsFor("es-NZ"),
        )
        assertEquals("Salidas fijadas", snapshot.subtitle)
        assertEquals(listOf("107 → Terrace End · ahora · en vivo"), snapshot.lines)
    }
}
