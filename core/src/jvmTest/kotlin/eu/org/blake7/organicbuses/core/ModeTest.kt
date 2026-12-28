package eu.org.blake7.organicbuses.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ModeTest {
    @Test
    fun mapsBasicAndExtendedRouteTypes() {
        assertEquals("Tram", routeModeLabel(0))
        assertEquals("Metro", routeModeLabel(1))
        assertEquals("Train", routeModeLabel(2))
        assertEquals("Bus", routeModeLabel(3))
        assertEquals("Ferry", routeModeLabel(4))
        assertEquals("Trolleybus", routeModeLabel(11))
        assertEquals("Train", routeModeLabel(106))
        assertEquals("Bus", routeModeLabel(700))
        assertEquals("Ferry", routeModeLabel(1000))
        assertEquals("Transit", routeModeLabel(9999))
    }
}
