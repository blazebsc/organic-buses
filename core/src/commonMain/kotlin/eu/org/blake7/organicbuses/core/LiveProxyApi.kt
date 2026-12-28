package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json

/** Optional client for the Organic Buses Cloudflare Worker live feed proxy. */
class LiveProxyApi(private val baseUrl: String, private val client: HttpClient = HttpClient()) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun vehicles(region: String): List<Vehicle> {
        val text = client.get(baseUrl.trimEnd('/') + "/vehicles") {
            parameter("region", region)
        }.bodyAsText()
        return json.decodeFromString<List<Vehicle>>(text)
    }

    suspend fun alerts(url: String): List<ServiceAlert> {
        val text = client.get(baseUrl.trimEnd('/') + "/alerts") {
            parameter("url", url)
        }.bodyAsText()
        return json.decodeFromString<List<ServiceAlert>>(text)
    }

    /** Generic standard GTFS-RT feed via the Worker's /gtfsrt endpoint. */
    suspend fun gtfsrt(
        vehiclesUrl: String,
        tripsUrl: String?,
        timezone: String?,
        apiKey: String? = null,
        keyParam: String? = null,
        keyIn: String? = null,
    ): List<Vehicle> {
        val text = client.get(baseUrl.trimEnd('/') + "/gtfsrt") {
            parameter("url", vehiclesUrl)
            if (!tripsUrl.isNullOrBlank()) parameter("trips", tripsUrl)
            if (!timezone.isNullOrBlank()) parameter("tz", timezone)
            if (!keyParam.isNullOrBlank()) parameter("keyParam", keyParam)
            if (!keyIn.isNullOrBlank()) parameter("keyIn", keyIn)
            if (!apiKey.isNullOrBlank()) header("X-Upstream-Key", apiKey)
        }.bodyAsText()
        return json.decodeFromString<List<Vehicle>>(text)
    }
}
