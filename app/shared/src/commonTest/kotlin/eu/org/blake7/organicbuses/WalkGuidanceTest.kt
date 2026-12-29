package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WalkGuidanceTest {
    private fun leg(
        mode: String,
        from: String,
        to: String,
        start: String,
        end: String,
        fromLat: Double? = null,
        fromLon: Double? = null,
        toLat: Double? = null,
        toLon: Double? = null,
    ) = UiLeg(
        mode = mode,
        routeShortName = if (mode == "WALK") "Walk" else "12",
        headsign = "",
        colorHex = "1E88E5",
        textColorHex = "FFFFFF",
        fromName = from,
        toName = to,
        startHm = start,
        endHm = end,
        durationMin = 5,
        realTime = false,
        fromLat = fromLat,
        fromLon = fromLon,
        toLat = toLat,
        toLon = toLon,
    )

    private fun timeOfDay(h: Int, m: Int): Int = h * 3600 + m * 60

    private val trip = UiJourney(
        startHm = "08:00",
        arriveHm = "08:30",
        durationMin = 30,
        live = false,
        legs = listOf(
            leg("WALK", "Home", "Aramoho Shops", "08:00", "08:05", -40.3500, 175.6100, -40.3510, 175.6110),
            leg("BUS", "Aramoho Shops", "Victoria Ave", "08:10", "08:25", -40.3510, 175.6110, -40.3600, 175.6200),
            leg("WALK", "Victoria Ave", "Destination", "08:25", "08:30", -40.3600, 175.6200, -40.3610, 175.6210),
        ),
    )

    @Test
    fun targetsNextStopOrDestination() {
        val wait = goStatus(trip, timeOfDay(7, 50))
        val waitTarget = goWalkTarget(wait)
        assertNotNull(waitTarget)
        assertEquals("Aramoho Shops", waitTarget.name)
        assertTrue(waitTarget.isBoardingStop)
        assertEquals(-40.3510, waitTarget.latitude)

        val walk = goStatus(trip, timeOfDay(8, 2))
        val walkTarget = goWalkTarget(walk)
        assertNotNull(walkTarget)
        assertEquals("Aramoho Shops", walkTarget.name)
        assertTrue(walkTarget.isBoardingStop)

        val waitBus = goStatus(trip, timeOfDay(8, 7))
        val busTarget = goWalkTarget(waitBus)
        assertNotNull(busTarget)
        assertEquals("Aramoho Shops", busTarget.name)
        assertTrue(busTarget.isBoardingStop)
        assertEquals(-40.3510, busTarget.latitude)

        val ride = goStatus(trip, timeOfDay(8, 15))
        assertNull(goWalkTarget(ride))

        val finalWalk = goStatus(trip, timeOfDay(8, 27))
        val finalTarget = goWalkTarget(finalWalk)
        assertNotNull(finalTarget)
        assertEquals("Destination", finalTarget.name)
        assertEquals(-40.3610, finalTarget.latitude)
        assertTrue(!finalTarget.isBoardingStop)
    }

    @Test
    fun computesDistanceBearingAndRelativeTurn() {
        val user = LatLon(-40.3500, 175.6100)
        val status = goStatus(trip, timeOfDay(8, 2))
        val north = GoStatus(
            phase = GoPhase.WALK,
            legIndex = 0,
            legsDone = 0,
            title = "",
            detail = "",
            secondsUntil = 100,
            minutesUntil = 2,
            windows = status.windows,
            currentWindow = status.currentWindow?.copy(
                leg = status.currentLeg!!.copy(toLat = -40.3490, toLon = 175.6100),
            ),
        )
        val northGuidance = goWalkGuidance(user, north, 350f)!!
        assertTrue(northGuidance.distanceMeters in 105.0..115.0)
        assertTrue(northGuidance.bearingDegrees < 1.0 || northGuidance.bearingDegrees > 359.0)
        assertEquals(10f, northGuidance.arrowRotationDegrees, 0.5f)
        assertTrue(northGuidance.relativeDegrees!! in 9.0..11.0)

        val noHeading = goWalkGuidance(user, north, null)!!
        assertEquals(northGuidance.bearingDegrees.toFloat(), noHeading.arrowRotationDegrees, 0.5f)
        assertNull(noHeading.relativeDegrees)

        val east = GoStatus(
            phase = GoPhase.WALK,
            legIndex = 0,
            legsDone = 0,
            title = "",
            detail = "",
            secondsUntil = 100,
            minutesUntil = 2,
            windows = status.windows,
            currentWindow = status.currentWindow?.copy(
                leg = status.currentLeg!!.copy(toLat = -40.3500, toLon = 175.6110),
            ),
        )
        val eastGuidance = goWalkGuidance(user, east, 0f)!!
        assertTrue(eastGuidance.bearingDegrees in 88.0..92.0)
        assertEquals(WalkTurn.RIGHT, walkTurn(eastGuidance.relativeDegrees!!))
    }

    @Test
    fun compassBucketsAndLocalisedStrings() {
        assertEquals(0, compassPointIndex(0.0))
        assertEquals(1, compassPointIndex(45.0))
        assertEquals(2, compassPointIndex(90.0))
        assertEquals(7, compassPointIndex(315.0))
        assertEquals(WalkTurn.AHEAD, walkTurn(10.0))
        assertEquals(WalkTurn.SLIGHT_RIGHT, walkTurn(45.0))
        assertEquals(WalkTurn.RIGHT, walkTurn(100.0))
        assertEquals(WalkTurn.BEHIND, walkTurn(180.0))
        assertEquals(WalkTurn.LEFT, walkTurn(260.0))
        assertEquals(WalkTurn.SLIGHT_LEFT, walkTurn(310.0))

        assertEquals("120 m", EnglishStrings.walkDistance(123.0))
        assertEquals("12 m", EnglishStrings.walkDistance(12.0))
        assertEquals("1.2 km", EnglishStrings.walkDistance(1234.0))
        assertEquals("1,2 km", SpanishStrings.walkDistance(1234.0))
        assertEquals("Walk 120 m to Main St", EnglishStrings.goWalkDistanceTarget("120 m", "Main St"))
        assertEquals("Camina 120 m hasta Main St", SpanishStrings.goWalkDistanceTarget("120 m", "Main St"))
        assertEquals("Turn right", EnglishStrings.goRelativeDirection(100.0))
        assertEquals("Gira a la derecha", SpanishStrings.goRelativeDirection(100.0))
        assertEquals("Head east", EnglishStrings.goHeadCompass(90.0))
        assertEquals("Avanza hacia el este", SpanishStrings.goHeadCompass(90.0))
        assertEquals("You're at Main St", EnglishStrings.goAtStop("Main St"))
        assertEquals("Estás en Main St", SpanishStrings.goAtStop("Main St"))
        assertEquals("At the stop", EnglishStrings.goAtStopTitle())
        assertEquals("En la parada", SpanishStrings.goAtStopTitle())
        assertEquals("Direction to Main St", EnglishStrings.goArrowToStop("Main St"))
        assertEquals("Dirección a Main St", SpanishStrings.goArrowToStop("Main St"))
    }
}
