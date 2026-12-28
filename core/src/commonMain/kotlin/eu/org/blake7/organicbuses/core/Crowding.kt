package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CrowdingSummary(
    val level: Int = 0,
    val label: String = "No reports",
    val reports: Int = 0,
    val recent: Boolean = false,
    val updated: Long = 0,
)

@Serializable
internal data class CrowdingBatch(val routes: Map<String, CrowdingSummary> = emptyMap())

@Serializable
private data class CrowdingReport(val routeId: String, val level: Int)

/** Crowdsourced route crowding reports aggregated by the live proxy Worker's KV store. */
class CrowdingApi(
    private val baseUrl: String = DEFAULT_LIVE_PROXY_URL,
    private val client: HttpClient = HttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun routes(ids: List<String>): Map<String, CrowdingSummary> {
        if (ids.isEmpty()) return emptyMap()
        val text = client.get(baseUrl.trimEnd('/') + "/crowding") {
            parameter("routes", ids.joinToString(","))
        }.bodyAsText()
        return json.decodeFromString<CrowdingBatch>(text).routes
    }

    suspend fun report(routeId: String, level: Int) {
        client.post(baseUrl.trimEnd('/') + "/crowding/report") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CrowdingReport(routeId, level)))
        }.bodyAsText()
    }
}
