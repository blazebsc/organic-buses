package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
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
}
