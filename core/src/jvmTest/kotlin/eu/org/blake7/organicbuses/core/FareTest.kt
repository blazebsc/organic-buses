package eu.org.blake7.organicbuses.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FareTest {
    private val fare = FareInfo("only_fare", 3.75, "CAD", 0, null, 7200)

    @Test
    fun summarizesFareDetails() {
        assertEquals("$3.75 CAD · Pay on board · Transfers within 120 min", fareSummary(fare))
        assertEquals("€2 EUR · Pay before boarding · Unlimited transfers", fareSummary(FareInfo("f", 2.0, "EUR", 1, null, null)))
        assertEquals("$2.50 USD · Pay on board · No transfers", fareSummary(FareInfo("f", 2.5, "USD", 0, 0, null)))
    }

    @Test
    fun resolvesSingleFareRouteAndDefaultRules() {
        val single = resolveRouteFares(listOf(fare), emptyList(), listOf("r1", "r2"))
        assertEquals(2, single.size)
        assertEquals(fareSummary(fare), single["r1"]?.let(::fareSummary))

        val routeFare = FareInfo("r1fare", 2.0, "USD", 0, 1, null)
        val resolved = resolveRouteFares(
            fares = listOf(fare, routeFare),
            rules = listOf(FareRule("r1fare", "r1")),
            routeIds = listOf("r1", "r2"),
        )
        assertEquals("r1fare", resolved["r1"]?.fareId)
        assertNull(resolved["r2"])
    }
}
