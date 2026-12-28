package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A NZ region the app can show. Horizons is live via its Dynamis API; the rest are GTFS static feeds. */
data class TransitRegion(
    val id: String,
    val name: String,
    val shortName: String,
    val source: String,
    val live: Boolean,
    val centerLat: Double?,
    val centerLon: Double?,
    val liveVehicleUrl: String? = null,
    val liveTripUrl: String? = null,
    val liveAlertsUrl: String? = null,
    val keyLiveVehicleUrl: String? = null,
    val keyLiveTripUrl: String? = null,
    val keyParam: String? = null,
    val keyIn: String? = null,
    val keyInfo: String? = null,
    val provider: String = "",
    val country: String = "",
)

@Serializable
private data class MatchReport(val matchedRegions: List<MatchRegion> = emptyList())

@Serializable
private data class MatchRegion(
    val region: String = "",
    val source: String = "",
    val liveUpdates: Boolean = false,
    val credit: String = "",
)

/**
 * NZ region registry. The Organic Maps gtfs-osm-matcher publishes every region and its current GTFS
 * source at pt.organicmaps.app/data/match-report.json — we read that at startup and fall back to the
 * built-in list when offline. Built-in sources are the current public feed URLs; the matcher's report
 * can lag behind (some entries still point at old snapshots).
 */
const val DEFAULT_LIVE_PROXY_URL = "https://organicbuses.blake7.eu.org"
const val HORIZONS_STATIC_GTFS_URL = "https://www.goconnect.org.nz/media/vpifjqgl/hrc_gtfs_production.zip"
const val WORLD_CATALOG_URL = "https://raw.githubusercontent.com/blazebsc/organic-buses/main/feeds/world-regions.json"

@Serializable
private data class WorldCatalog(val regions: List<WorldRegion> = emptyList())

@Serializable
private data class WorldRegion(
    val id: String = "",
    val name: String = "",
    val shortName: String = "",
    val provider: String = "",
    val country: String = "",
    val cc: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val source: String = "",
    val vp: String? = null,
    val tu: String? = null,
    val sa: String? = null,
    val keyVp: String? = null,
    val keyTu: String? = null,
    val keyParam: String? = null,
    val keyIn: String? = null,
    val keyInfo: String? = null,
)

object NzRegions {
    const val HORIZONS_ID = "newzealand-horizons"
    const val DUNEDIN_ID = "newzealand-dunedin"
    const val QUEENSTOWN_ID = "newzealand-queenstown"
    const val OTAGO_SOURCE = "https://www.orc.govt.nz/transit/google_transit.zip"

    val builtin: List<TransitRegion> = listOf(
        TransitRegion(HORIZONS_ID, "Manawatū-Whanganui", "Manawatū-Whanganui", "https://horizons.dynamis.live/api", true, -40.356, 175.611),
        TransitRegion("newzealand-auckland-transport", "Auckland", "Auckland", "https://gtfs.at.govt.nz/gtfs.zip", false, -36.8485, 174.7633),
        TransitRegion("newzealand-wellington-metlink", "Wellington", "Wellington", "https://static.opendata.metlink.org.nz/v1/gtfs/full.zip", false, -41.2865, 174.7762),
        TransitRegion("newzealand-canterbury", "Christchurch · Canterbury", "Canterbury", "https://organicbuses.blake7.eu.org/static/canterbury.zip", false, -43.5321, 172.6362),
        TransitRegion("newzealand-baybus", "Tauranga · Bay of Plenty", "Bay of Plenty", "https://au-gtfs.remix.com/boprc-nz-public.zip", true, -37.6878, 176.1651),
        TransitRegion("newzealand-busit", "Hamilton · Waikato", "Waikato", "https://wrcscheduledata.blob.core.windows.net/wrcgtfs/busit-nz-public.zip", true, -37.7870, 175.2793),
        TransitRegion("newzealand-gobay", "Hawke's Bay", "Hawke's Bay", "https://data.trilliumtransit.com/gtfs/hbrc-nz/hbrc-nz.zip", true, -39.4928, 176.9120),
        TransitRegion("newzealand-taranaki", "Taranaki", "Taranaki", "https://data.trilliumtransit.com/gtfs/trc-nz/trc-nz.zip", true, -39.0556, 174.0752),
        TransitRegion("newzealand-nelson", "Nelson", "Nelson", "https://data.trilliumtransit.com/gtfs/nsn-nz/nsn-nz.zip", true, -41.2706, 173.2840),
        TransitRegion(DUNEDIN_ID, "Dunedin", "Dunedin", OTAGO_SOURCE, true, -45.8788, 170.5028),
        TransitRegion(QUEENSTOWN_ID, "Queenstown", "Queenstown", OTAGO_SOURCE, true, -45.0312, 168.6626),
        TransitRegion("newzealand-northland", "Whangārei · Northland", "Northland", "https://au-gtfs.remix.com/nrc-nz-public.zip", true, -35.7251, 174.3237),
        TransitRegion("newzealand-gisborne", "Gisborne", "Gisborne", "https://raw.githubusercontent.com/blazebsc/organic-buses/main/feeds/gisborne.zip", true, -38.6623, 178.0176),
        TransitRegion("newzealand-marlborough", "Marlborough", "Marlborough", "https://raw.githubusercontent.com/blazebsc/organic-buses/main/feeds/marlborough.zip", false, -41.5134, 173.9546),
        TransitRegion("newzealand-southland", "Invercargill · Southland", "Southland", "https://raw.githubusercontent.com/blazebsc/organic-buses/main/feeds/invercargill.zip", true, -46.4132, 168.3538),
    ).map { it.copy(country = "New Zealand") }

    suspend fun load(client: HttpClient = HttpClient()): List<TransitRegion> {
        return try {
            val text = client.get(platformFeedUrl("https://pt.organicmaps.app/data/match-report.json")).bodyAsText()
            val report = Json { ignoreUnknownKeys = true }.decodeFromString<MatchReport>(text)
            val byId = report.matchedRegions
                .filter { it.region.startsWith("newzealand-") }
                .associateBy { it.region }
            val extras = byId.keys
                .filter { id -> builtin.none { it.id == id } && id != "newzealand-otago" }
                .map { id ->
                    val m = byId.getValue(id)
                    TransitRegion(
                        id = id,
                        name = prettyName(id),
                        shortName = prettyShort(id),
                        source = m.source,
                        live = false,
                        centerLat = null,
                        centerLon = null,
                    )
                }
            builtin + extras
        } catch (t: Throwable) {
            builtin
        }
    }

    /** Worldwide region catalog generated from Mobility Database (static GTFS + keyless GTFS-RT). */
    suspend fun loadWorld(client: HttpClient = HttpClient(), cacheDir: String? = null): List<TransitRegion> {
        val cacheKey = "world-catalog-json"
        return try {
            val text = client.get(WORLD_CATALOG_URL).bodyAsText()
            if (cacheDir != null) writeFeedCache(cacheDir, cacheKey, text.encodeToByteArray())
            parseWorldCatalog(text)
        } catch (t: Throwable) {
            val cached = if (cacheDir != null) readFeedCache(cacheDir, cacheKey, Long.MAX_VALUE) else null
            if (cached != null) parseWorldCatalog(cached.decodeToString()) else emptyList()
        }
    }

    private fun parseWorldCatalog(text: String): List<TransitRegion> {
        val catalog = Json { ignoreUnknownKeys = true }.decodeFromString<WorldCatalog>(text)
        return catalog.regions.mapNotNull { r ->
            if (r.id.isBlank() || r.source.isBlank()) return@mapNotNull null
            val place = r.shortName.ifBlank { r.name }.ifBlank { r.provider.ifBlank { r.id } }
            TransitRegion(
                id = r.id,
                name = r.name.ifBlank { place },
                shortName = place,
                source = r.source,
                live = !r.vp.isNullOrBlank(),
                centerLat = r.lat,
                centerLon = r.lon,
                liveVehicleUrl = r.vp?.takeIf { it.isNotBlank() },
                liveTripUrl = r.tu?.takeIf { it.isNotBlank() },
                liveAlertsUrl = r.sa?.takeIf { it.isNotBlank() },
                keyLiveVehicleUrl = r.keyVp?.takeIf { it.isNotBlank() },
                keyLiveTripUrl = r.keyTu?.takeIf { it.isNotBlank() },
                keyParam = r.keyParam?.takeIf { it.isNotBlank() },
                keyIn = r.keyIn?.takeIf { it.isNotBlank() },
                keyInfo = r.keyInfo?.takeIf { it.isNotBlank() },
                provider = r.provider,
                country = r.country,
            )
        }
    }

    private fun prettyName(id: String): String =
        id.removePrefix("newzealand-").split('-').joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } }

    private fun prettyShort(id: String): String = id.removePrefix("newzealand-")

    /** Nearest region to a point, among those with a known centre. */
    fun nearest(lat: Double, lon: Double, regions: List<TransitRegion>): TransitRegion? =
        regions.filter { it.centerLat != null && it.centerLon != null }
            .minByOrNull { haversineMeters(lat, lon, it.centerLat!!, it.centerLon!!) }
}

/** Region key accepted by the optional live proxy Worker, or null when there is no GTFS-RT feed. */
fun proxyRegionKey(regionId: String): String? = when (regionId) {
    "newzealand-auckland-transport" -> "auckland"
    "newzealand-wellington-metlink" -> "wellington"
    "newzealand-canterbury" -> "canterbury"
    else -> null
}

/** Keyless public live feed served by the live proxy Worker (no user proxy toggle or key needed). */
fun publicLiveRegionKey(regionId: String): String? = when (regionId) {
    "newzealand-baybus" -> "bayofplenty"
    "newzealand-busit" -> "waikato"
    "newzealand-gobay" -> "hawkesbay"
    "newzealand-taranaki" -> "taranaki"
    "newzealand-nelson" -> "nelson"
    "newzealand-northland" -> "northland"
    "newzealand-gisborne" -> "gisborne"
    "newzealand-southland" -> "southland"
    NzRegions.DUNEDIN_ID, NzRegions.QUEENSTOWN_ID -> "otago"
    else -> null
}

fun isOtagoCity(regionId: String): Boolean = regionId == NzRegions.DUNEDIN_ID || regionId == NzRegions.QUEENSTOWN_ID
