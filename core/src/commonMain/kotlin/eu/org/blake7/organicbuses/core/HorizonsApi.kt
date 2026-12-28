package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json

/**
 * Client for the Horizons "Connect" rider API (Dynamis platform).
 *
 * Plain HTTPS+JSON, no auth. Endpoints used here are the publicly served ones:
 *   /api/routes, /api/stops, /api/routes/{id}/vehicles
 */
class HorizonsApi(
    private val baseUrl: String = "https://horizons.dynamis.live",
    private val client: HttpClient = HttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    private suspend inline fun <reified T> get(path: String): T =
        json.decodeFromString(client.get(platformFeedUrl("$baseUrl$path")).bodyAsText())

    suspend fun routes(): List<Route> = get("/api/routes")

    suspend fun stops(): List<Stop> = get("/api/stops")

    suspend fun vehicles(routeId: String): List<Vehicle> = get("/api/routes/$routeId/vehicles")

    suspend fun shape(shapeId: String): Shape = get("/api/shapes/$shapeId")

    suspend fun trips(): List<Trip> = get("/api/trips")

    fun close() = client.close()
}
