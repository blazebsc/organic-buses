package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GoTripTest {
    private fun leg(
        mode: String,
        from: String,
        to: String,
        start: String,
        end: String,
        route: String = "",
        mins: Int = 10,
    ) = UiLeg(
        mode = mode,
        routeShortName = route,
        headsign = "",
        colorHex = "1E88E5",
        textColorHex = "FFFFFF",
        fromName = from,
        toName = to,
        startHm = start,
        endHm = end,
        durationMin = mins,
        realTime = false,
    )

    private val trip = UiJourney(
        startHm = "08:00",
        arriveHm = "08:35",
        durationMin = 35,
        live = true,
        legs = listOf(
            leg("WALK", "Home", "Aramoho Shops", "08:00", "08:05", mins = 5),
            leg("BUS", "Aramoho Shops", "Victoria Ave", "08:10", "08:25", route = "12", mins = 15),
            leg("WALK", "Victoria Ave", "Destination", "08:25", "08:35", mins = 10),
        ),
    )

    @Test
    fun beforeStartCountsDownToLeave() {
        val s = goStatus(trip, timeOfDay(7, 54))
        assertEquals(GoPhase.WAIT, s.phase)
        assertEquals(0, s.legIndex)
        assertEquals(360, s.secondsUntil)
        assertEquals("Leave in 6 min", s.title)
        assertTrue("Walk 5 min" in s.detail)
    }

    @Test
    fun walkThenRideThenTransferWait() {
        val walking = goStatus(trip, timeOfDay(8, 2))
        assertEquals(GoPhase.WALK, walking.phase)
        assertEquals(0, walking.legIndex)
        assertEquals(180, walking.secondsUntil)

        val waitingForBus = goStatus(trip, timeOfDay(8, 7))
        assertEquals(GoPhase.WAIT, waitingForBus.phase)
        assertEquals(1, waitingForBus.legIndex)
        assertEquals(1, waitingForBus.legsDone)
        assertEquals("Wait 3 min", waitingForBus.title)

        val riding = goStatus(trip, timeOfDay(8, 15))
        assertEquals(GoPhase.RIDE, riding.phase)
        assertEquals(1, riding.legIndex)
        assertEquals(600, riding.secondsUntil)
        assertEquals("Ride 12", riding.title)
        assertEquals("Get off at Victoria Ave", riding.detail)
    }

    @Test
    fun finalWalkAndArrival() {
        val lastWalk = goStatus(trip, timeOfDay(8, 28))
        assertEquals(GoPhase.WALK, lastWalk.phase)
        assertEquals(2, lastWalk.legIndex)
        assertEquals(2, lastWalk.legsDone)

        val arrived = goStatus(trip, timeOfDay(8, 36))
        assertEquals(GoPhase.ARRIVED, arrived.phase)
        assertEquals(3, arrived.legsDone)
        assertEquals("Arrived", arrived.title)
    }

    @Test
    fun overnightTimesResolveForwardAcrossMidnight() {
        val night = UiJourney(
            startHm = "23:55",
            arriveHm = "00:20",
            durationMin = 25,
            live = false,
            legs = listOf(
                leg("WALK", "Home", "Stop", "23:55", "00:00", mins = 5),
                leg("BUS", "Stop", "Dest", "00:05", "00:20", route = "N1", mins = 15),
            ),
        )
        val before = goStatus(night, timeOfDay(23, 50))
        assertEquals(GoPhase.WAIT, before.phase)
        assertEquals(5 * 60, before.secondsUntil)

        val ridingAfterMidnight = goStatus(night, timeOfDay(0, 10) + 24 * 3600)
        assertEquals(GoPhase.RIDE, ridingAfterMidnight.phase)
        assertEquals("Ride N1", ridingAfterMidnight.title)
        assertEquals(10 * 60, ridingAfterMidnight.secondsUntil)

        val startEpoch = 1_800_000_000L
        val session = startGoSession(night, startEpoch, timeOfDay(23, 50))
        val sessionRide = goStatus(session, startEpoch + 20 * 60)
        assertEquals(GoPhase.RIDE, sessionRide.phase)
        assertEquals("Ride N1", sessionRide.title)
        assertEquals(10 * 60, sessionRide.secondsUntil)
    }

    @Test
    fun farFutureWaitShowsClockTimeInsteadOfHugeMinutes() {
        val tomorrow = UiJourney(
            startHm = "06:52",
            arriveHm = "07:46",
            durationMin = 54,
            live = false,
            legs = listOf(
                leg("WALK", "Home", "Stop", "06:52", "07:06", mins = 14),
                leg("BUS", "Stop", "Dest", "07:10", "07:46", route = "133", mins = 36),
            ),
        )
        val s = goStatus(tomorrow, timeOfDay(20, 0))
        assertEquals(GoPhase.WAIT, s.phase)
        assertEquals("Leave at 06:52", s.title)
        assertTrue(s.minutesUntil > 60)
    }

    @Test
    fun reminderDelaySchedulesBeforeDeparture() {
        assertEquals(300, reminderDelaySeconds("08:10", timeOfDay(8, 0)))
        assertEquals(5, reminderDelaySeconds("08:03", timeOfDay(8, 0)))
        assertEquals(600, reminderDelaySeconds("00:05", timeOfDay(23, 50)))
        assertEquals(null, reminderDelaySeconds("", 0))
    }

    private fun timeOfDay(h: Int, m: Int) = h * 3600 + m * 60
}
