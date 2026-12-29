package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TripShareTest {
    private val journey = UiJourney(
        startHm = "08:15",
        arriveHm = "08:47",
        durationMin = 32,
        live = true,
        localRouteId = "route-107",
        legs = listOf(
            UiLeg(
                mode = "WALK",
                routeShortName = "",
                headsign = "",
                colorHex = "455A64",
                textColorHex = "FFFFFF",
                fromName = "Start | 100%",
                toName = "Main St\nStop",
                startHm = "08:15",
                endHm = "08:20",
                durationMin = 5,
                realTime = false,
            ),
            UiLeg(
                mode = "BUS",
                routeShortName = "107",
                headsign = "Terrace End",
                colorHex = "2E86DE",
                textColorHex = "FFFFFF",
                fromName = "Main St\nStop",
                toName = "Terrace End",
                startHm = "08:23",
                endHm = "08:47",
                durationMin = 24,
                realTime = true,
            ),
        ),
    )

    @Test
    fun sharedTripTokenRoundTripsAllFieldsAndSpecialCharacters() {
        val token = encodeSharedTrip(journey)
        assertTrue(token.isNotEmpty())
        assertTrue('|' !in token && '\n' !in token && ' ' !in token)
        assertEquals(journey, decodeSharedTrip(token))
    }

    @Test
    fun sharedTripRoundTripsStopCoordinatesAndKeepsLegacyTokens() {
        val withCoords = journey.copy(
            legs = listOf(
                journey.legs[0].copy(toLat = -40.35, toLon = 175.61),
                journey.legs[1].copy(fromLat = -40.35, fromLon = 175.61, toLat = -40.36, toLon = 175.62),
            ),
        )
        assertEquals(withCoords, decodeSharedTrip(encodeSharedTrip(withCoords)))
        val legacy = kotlin.io.encoding.Base64.UrlSafe.encode(
            ("v1\n08:15|08:47|32|1|route-107\n" +
                "WALK|||455A64|FFFFFF|Start|Main St|08:15|08:20|5|0").encodeToByteArray(),
        ).trimEnd('=')
        val decoded = assertNotNull(decodeSharedTrip(legacy))
        assertEquals(1, decoded.legs.size)
        assertNull(decoded.legs[0].fromLat)
        assertNull(decoded.legs[0].toLon)
    }

    @Test
    fun shareUrlCarriesRegionDestinationAndRestorableTrip() {
        val url = buildTripShareUrl("mdb-674", "750489", journey)
        assertTrue(url.startsWith(SHARE_BASE_URL + "?"))
        val query = url.substringAfter("?")
        val parts = query.split("&").associate { part ->
            val idx = part.indexOf('=')
            part.substring(0, idx) to part.substring(idx + 1)
        }
        assertEquals("mdb-674", parts["region"])
        assertEquals("750489", parts["dest"])
        val trip = assertNotNull(parts["trip"])
        assertEquals(journey, decodeSharedTrip(trip))
    }

    @Test
    fun invalidSharedTripsDecodeToNull() {
        assertNull(decodeSharedTrip(""))
        assertNull(decodeSharedTrip("not-base64***"))
        val wrongVersion = kotlin.io.encoding.Base64.UrlSafe.encode("v2\n08:15|08:47|32|1|\n".encodeToByteArray())
        assertNull(decodeSharedTrip(wrongVersion))
    }

    @Test
    fun shareSummaryListsDestinationTimesAndTransitRoutes() {
        val summary = tripShareSummary(journey, "Terrace End")
        assertEquals("To Terrace End · 08:15–08:47 · 32 min · 107", summary)
        assertEquals(
            "A Terrace End · 08:15–08:47 · 32 min · 107",
            tripShareSummary(journey, "Terrace End", appStringsFor("es")),
        )
    }
}
