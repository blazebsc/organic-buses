package eu.org.blake7.organicbuses.core

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class CrowdingTest {
    @Test
    fun parsesWorkerCrowdingResponse() {
        val batch = Json.decodeFromString<CrowdingBatch>(
            """{"routes":{"r1":{"level":2,"label":"Standing room","reports":3,"recent":true,"updated":100},"r2":{"level":0,"label":"No reports","reports":0,"recent":false,"updated":0}}}""",
        )
        assertEquals(2, batch.routes["r1"]?.level)
        assertEquals("Standing room", batch.routes["r1"]?.label)
        assertEquals(3, batch.routes["r1"]?.reports)
        assertEquals(0, batch.routes["r2"]?.reports)
    }
}
