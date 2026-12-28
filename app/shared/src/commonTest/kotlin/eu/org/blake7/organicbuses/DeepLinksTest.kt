package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinksTest {
    @Test
    fun parsesWebDeepLinkWithAllParameters() {
        val link = parseDeepLinkUrl(
            "https://buses.blake7.eu.org/?region=mdb-674&route=107&stop=750489&dest=Cairns%20Central&trip=abc_-",
        )
        assertEquals(
            InitialDeepLink(
                regionId = "mdb-674",
                routeId = "107",
                stopId = "750489",
                destinationId = "Cairns Central",
                tripToken = "abc_-",
            ),
            link,
        )
    }

    @Test
    fun parsesCustomSchemeAndUtf8Values() {
        val link = parseDeepLinkUrl("organicbuses://open?region=newzealand-horizons&stop=M%C4%81ori%20Hill&dest=A+B")
        assertEquals("newzealand-horizons", link?.regionId)
        assertEquals("Māori Hill", link?.stopId)
        assertEquals("A B", link?.destinationId)
    }

    @Test
    fun ignoresHashAndMissingPairsAndRejectsEmptyLinks() {
        assertNull(parseDeepLinkUrl(null))
        assertNull(parseDeepLinkUrl(""))
        assertNull(parseDeepLinkUrl("https://buses.blake7.eu.org/"))
        assertNull(parseDeepLinkUrl("https://buses.blake7.eu.org/?region=&route="))
        val link = parseDeepLinkUrl("https://buses.blake7.eu.org/?region=mdb-674#map")
        assertEquals("mdb-674", link?.regionId)
    }
}
