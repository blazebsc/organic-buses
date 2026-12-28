package eu.org.blake7.organicbuses.core

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BikeShareTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesCityBikesPayloadsAndFindsNearestNetwork() {
        val list = json.decodeFromString<BikeNetworkList>(
            """
            {"networks":[
              {"id":"madison","name":"BCycle","location":{"latitude":"43.0731","longitude":"-89.4012","city":"Madison","country":"US"}},
              {"id":"sobi-hamilton","name":"SoBi","location":{"latitude":43.2557,"longitude":-79.8711,"city":"Hamilton","country":"CA"}},
              {"id":"broken","name":"Broken","location":{"latitude":"","longitude":""}}
            ]}
            """.trimIndent(),
        )
        val nearest = nearestBikeNetwork(list.networks, 43.25, -79.87, 12_000.0)
        assertEquals("sobi-hamilton", nearest?.id)
        assertNull(nearestBikeNetwork(list.networks, 0.0, 0.0, 12_000.0))

        val detail = json.decodeFromString<BikeNetworkDetail>(
            """
            {"network":{"id":"sobi-hamilton","name":"SoBi","stations":[
              {"id":"s1","name":"Gore Park","latitude":43.255,"longitude":-79.869,"free_bikes":7,"empty_slots":5}
            ]}}
            """.trimIndent(),
        )
        val station = detail.network!!.stations.single()
        assertEquals("Gore Park", station.name)
        assertEquals(7, station.freeBikes)
        assertEquals(5, station.emptySlots)
    }
}
