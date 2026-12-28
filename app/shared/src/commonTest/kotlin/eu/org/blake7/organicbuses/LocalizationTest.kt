package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalizationTest {
    @Test
    fun resolvesSpanishAndFallsBackToEnglish() {
        assertEquals("es", appStringsFor("es-NZ").languageTag)
        assertEquals("¿A dónde?", appStringsFor("es").whereTo)
        assertEquals("en", appStringsFor("en-GB").languageTag)
        assertEquals("Where to?", appStringsFor(null).whereTo)
        assertEquals("Where to?", appStringsFor("fr").whereTo)
    }

    @Test
    fun allLocalizedFieldsAreNonBlank() {
        for (strings in listOf(EnglishStrings, SpanishStrings)) {
            val fields = listOf(
                strings.whereTo, strings.searchStopsRoutes, strings.mapStyle, strings.recenterMap,
                strings.nearbyStopsFollow, strings.pinned, strings.showNearbyLines, strings.hidePanelForMap,
                strings.favourite, strings.stop, strings.startTripGo, strings.share, strings.endTrip,
                strings.searchStartStop, strings.pinnedDepartures, strings.nearbyDepartures,
                strings.nearbyLabel, strings.noUpcomingDepartures, strings.liveLabel, strings.nowLabel,
                strings.minLabel, strings.back, strings.goYourTrip, strings.goKeepOpen,
                strings.goTransfer, strings.goWalking, strings.goOnBoard, strings.goDone,
                strings.goNextUp, strings.howBusy, strings.seats, strings.standing,
                strings.packed, strings.thanksReporting, strings.fare, strings.serviceAlerts,
                strings.noActiveAlerts, strings.noLiveVehicles, strings.openRoute,
            )
            assertTrue(fields.all { it.isNotBlank() }, "blank string in ${strings.languageTag}")
        }
    }
}
