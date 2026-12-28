package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class BikeNetworkList(val networks: List<BikeNetwork> = emptyList())

@Serializable
data class BikeNetwork(
    val id: String = "",
    val name: String = "",
    val location: BikeNetworkLocation? = null,
)

@Serializable
data class BikeNetworkLocation(
    val latitude: JsonPrimitive? = null,
    val longitude: JsonPrimitive? = null,
    val city: String = "",
    val country: String = "",
)

@Serializable
data class BikeNetworkDetail(val network: BikeNetworkData? = null)

@Serializable
data class BikeNetworkData(
    val id: String = "",
    val name: String = "",
    val stations: List<BikeStation> = emptyList(),
)

@Serializable
data class BikeStation(
    val id: String = "",
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("free_bikes") val freeBikes: Int = 0,
    @SerialName("empty_slots") val emptySlots: Int = 0,
)

/** Nearest CityBikes network to a coordinate, rejecting entries with missing or malformed locations. */
fun nearestBikeNetwork(
    networks: List<BikeNetwork>,
    lat: Double,
    lon: Double,
    maxMeters: Double,
): BikeNetwork? {
    var best: BikeNetwork? = null
    var bestDist = maxMeters
    for (network in networks) {
        val loc = network.location ?: continue
        val nLat = loc.latitude?.content?.toDoubleOrNull() ?: continue
        val nLon = loc.longitude?.content?.toDoubleOrNull() ?: continue
        val dist = haversineMeters(lat, lon, nLat, nLon)
        if (dist <= bestDist) {
            best = network
            bestDist = dist
        }
    }
    return best
}

/**
 * Keyless bike-share availability from CityBikes (a public GBFS aggregator).
 * Networks and station responses are cached in memory; callers still refresh stations periodically.
 */
class BikeShareApi(private val client: HttpClient = HttpClient()) {
    private val json = Json { ignoreUnknownKeys = true }
    private var networks: List<BikeNetwork>? = null
    private var stationsCache: Pair<String, List<BikeStation>>? = null

    suspend fun networks(): List<BikeNetwork> {
        networks?.let { return it }
        val text = client.get("https://api.citybik.es/v2/networks").bodyAsText()
        val list = json.decodeFromString<BikeNetworkList>(text).networks
        networks = list
        return list
    }

    suspend fun networkNear(lat: Double, lon: Double, maxMeters: Double = 12_000.0): BikeNetwork? =
        nearestBikeNetwork(networks(), lat, lon, maxMeters)

    suspend fun stations(networkId: String): List<BikeStation> {
        val cached = stationsCache
        if (cached != null && cached.first == networkId) return cached.second
        val text = client.get("https://api.citybik.es/v2/networks/$networkId").bodyAsText()
        val stations = json.decodeFromString<BikeNetworkDetail>(text).network?.stations.orEmpty()
        stationsCache = networkId to stations
        return stations
    }
}
