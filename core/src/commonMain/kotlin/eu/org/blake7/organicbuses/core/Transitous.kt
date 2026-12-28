package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TrPlanResponse(val itineraries: List<TrItinerary> = emptyList())

@Serializable
data class TrItinerary(
    val duration: Int = 0,
    val startTime: String = "",
    val endTime: String = "",
    val transfers: Int = 0,
    val legs: List<TrLeg> = emptyList(),
)

@Serializable
data class TrLeg(
    val mode: String = "",
    val realTime: Boolean = false,
    val startTime: String = "",
    val endTime: String = "",
    val duration: Int = 0,
    val headsign: String? = null,
    val displayName: String? = null,
    val routeShortName: String? = null,
    val routeLongName: String? = null,
    val routeColor: String? = null,
    val routeTextColor: String? = null,
    val from: TrPlace? = null,
    val to: TrPlace? = null,
    val cancelled: Boolean = false,
)

@Serializable
data class TrPlace(
    val name: String? = null,
    val stopId: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val departure: String? = null,
    val arrival: String? = null,
    val scheduledDeparture: String? = null,
    val scheduledArrival: String? = null,
    val track: String? = null,
)

/**
 * Keyless public trip planning via Transitous (community-run MOTIS). It folds GTFS-RT trip updates
 * into itinerary times where the region has a realtime feed configured.
 */
class TransitousApi(private val client: HttpClient = HttpClient()) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun plan(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double,
        timeIso: String,
        arriveBy: Boolean = false,
        numItineraries: Int = 5,
    ): List<TrItinerary> {
        val text = client.get("https://api.transitous.org/api/v1/plan") {
            parameter("fromPlace", "$fromLat,$fromLon")
            parameter("toPlace", "$toLat,$toLon")
            parameter("time", timeIso)
            parameter("arriveBy", arriveBy)
            parameter("numItineraries", numItineraries)
        }.bodyAsText()
        return json.decodeFromString<TrPlanResponse>(text).itineraries
    }
}
