package eu.org.blake7.organicbuses.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Static timetable data for a region, in the same model the live API uses. */
data class GtfsData(
    val routes: List<Route>,
    val stops: List<Stop>,
    val trips: List<Trip>,
    val shapes: Map<String, Shape>,
    val timezone: String = "UTC",
    val routeFares: Map<String, FareInfo> = emptyMap(),
)

/** Split the Otago feed into its Dunedin (OTA00) or Queenstown (OTA01) network. */
fun GtfsData.filterToOtagoNetwork(queenstown: Boolean): GtfsData {
    val prefix = if (queenstown) "OTA01" else "OTA00"
    val cityRoutes = routes.filter { it.id.startsWith(prefix) }
    val routeIds = cityRoutes.mapTo(HashSet()) { it.id }
    val cityTrips = trips.filter { it.routeId in routeIds }
    val cityStops = stops.filter { if (queenstown) it.lon < 169.5 else it.lon >= 169.5 }
    val shapeIds = cityRoutes.flatMapTo(HashSet()) { r -> r.directions.flatMap { d -> d.shapes } }
    return copy(
        routes = cityRoutes,
        stops = cityStops,
        trips = cityTrips,
        shapes = shapes.filterKeys { it in shapeIds },
    )
}

/** Downloads and parses a GTFS static zip entirely on the client, no server needed. */
class GtfsLoader(private val client: HttpClient = HttpClient()) {
    suspend fun fetch(sourceUrl: String): ByteArray =
        client.get(platformFeedUrl(sourceUrl)) { header("User-Agent", "OrganicBuses/1.0 (GTFS)") }.bodyAsBytes()

    /** Download (or reuse a fresh cached zip) + parse on a background dispatcher. */
    suspend fun load(
        sourceUrl: String,
        today: LocalDate? = null,
        cacheDir: String? = null,
        cacheKey: String? = null,
        maxCacheAgeSeconds: Long = 12 * 3600,
    ): GtfsData {
        val cached = if (cacheDir != null && cacheKey != null) readFeedCache(cacheDir, cacheKey, maxCacheAgeSeconds) else null
        val bytes = cached ?: fetch(sourceUrl).also { data ->
            if (cacheDir != null && cacheKey != null) writeFeedCache(cacheDir, cacheKey, data)
        }
        return withContext(Dispatchers.Default) { parseGtfs(ZipArchive(bytes), today) }
    }

    /** All stop ids served by each route, across every service in the feed. Used for nearby inactive lines. */
    suspend fun loadRouteStops(
        sourceUrl: String,
        cacheDir: String? = null,
        cacheKey: String? = null,
        maxCacheAgeSeconds: Long = 12 * 3600,
    ): Map<String, Set<String>> {
        val cached = if (cacheDir != null && cacheKey != null) readFeedCache(cacheDir, cacheKey, maxCacheAgeSeconds) else null
        val bytes = cached ?: fetch(sourceUrl).also { data ->
            if (cacheDir != null && cacheKey != null) writeFeedCache(cacheDir, cacheKey, data)
        }
        return withContext(Dispatchers.Default) { parseRouteStops(ZipArchive(bytes)) }
    }
}

private fun parseRouteStops(zip: ZipArchive): Map<String, Set<String>> {
    val tripRoute = HashMap<String, String>()
    zip.forEachCsv("trips.txt") { h, f ->
        val tid = h.col(f, "trip_id")
        val rid = h.col(f, "route_id")
        if (tid.isNotEmpty() && rid.isNotEmpty()) tripRoute[tid] = rid
    }
    val out = HashMap<String, MutableSet<String>>()
    zip.forEachCsv("stop_times.txt") { h, f ->
        val rid = tripRoute[h.col(f, "trip_id")] ?: return@forEachCsv
        val sid = h.col(f, "stop_id")
        if (sid.isNotEmpty()) out.getOrPut(rid) { LinkedHashSet() }.add(sid)
    }
    return out
}

fun todayNz(): LocalDate =
    Clock.System.now().toLocalDateTime(TimeZone.of("Pacific/Auckland")).date

private fun todayIn(timezone: String): LocalDate {
    val zone = runCatching { TimeZone.of(timezone) }.getOrNull() ?: TimeZone.currentSystemDefault()
    return Clock.System.now().toLocalDateTime(zone).date
}

/** RFC-4180-ish CSV line splitter: handles quoted fields, doubled quotes, commas in quotes. */
internal fun parseCsvLine(line: String): List<String> {
    val out = ArrayList<String>(16)
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    val n = line.length
    while (i < n) {
        val c = line[i]
        if (inQuotes) {
            if (c == '"') {
                if (i + 1 < n && line[i + 1] == '"') {
                    cur.append('"')
                    i += 1
                } else {
                    inQuotes = false
                }
            } else {
                cur.append(c)
            }
        } else {
            when (c) {
                '"' -> inQuotes = true
                ',' -> {
                    out.add(cur.toString())
                    cur.setLength(0)
                }
                '\r' -> {}
                else -> cur.append(c)
            }
        }
        i += 1
    }
    out.add(cur.toString())
    return out
}

private class CsvHeader(names: List<String>) {
    private val idx = HashMap<String, Int>(names.size * 2)
    init {
        names.forEachIndexed { i, n -> idx[n.trim().removePrefix("\uFEFF")] = i }
    }
    fun col(f: List<String>, name: String): String {
        val i = idx[name] ?: return ""
        return if (i in f.indices) f[i].trim() else ""
    }
}

private inline fun ZipArchive.forEachCsv(
    entry: String,
    crossinline block: (header: CsvHeader, fields: List<String>) -> Unit,
) {
    var header: CsvHeader? = null
    forEachLine(entry) { raw ->
        if (raw.isEmpty()) return@forEachLine
        val fields = parseCsvLine(raw)
        val h = header
        if (h == null) {
            header = CsvHeader(fields)
        } else {
            block(h, fields)
        }
    }
}

private fun dayOfWeekMon0(date: LocalDate): Int {
    val parts = date.toString().split("-")
    val y = parts[0].toInt()
    val m = parts[1].toInt()
    val d = parts[2].toInt()
    val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
    var yy = y
    if (m < 3) yy -= 1
    val dowSun0 = ((yy + yy / 4 - yy / 100 + yy / 400 + t[m - 1] + d) % 7 + 7) % 7
    return (dowSun0 + 6) % 7
}

private fun normalizeHex(color: String, fallback: String): String {
    val c = color.trim().removePrefix("#").uppercase()
    return if (c.length == 6 && c.all { it.isDigit() || it in 'A'..'F' }) c else fallback
}

private fun parseGtfs(zip: ZipArchive, todayOverride: LocalDate?): GtfsData {
    var agencyTimezone = ""
    zip.forEachCsv("agency.txt") { h, f ->
        if (agencyTimezone.isEmpty()) {
            val tz = h.col(f, "agency_timezone")
            if (tz.isNotEmpty()) agencyTimezone = tz
        }
    }
    val today = todayOverride ?: todayIn(agencyTimezone.ifBlank { "UTC" })
    val todayStr = today.toString().replace("-", "")
    val todayDow = dayOfWeekMon0(today)
    val dayCols = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")

    // 1. Which services run today?
    val activeServices = HashSet<String>()
    zip.forEachCsv("calendar.txt") { h, f ->
        val sid = h.col(f, "service_id")
        if (sid.isEmpty()) return@forEachCsv
        val start = h.col(f, "start_date")
        val end = h.col(f, "end_date")
        if (start.isNotEmpty() && end.isNotEmpty() && todayStr >= start && todayStr <= end) {
            if (h.col(f, dayCols[todayDow]) == "1") activeServices.add(sid)
        }
    }
    zip.forEachCsv("calendar_dates.txt") { h, f ->
        if (h.col(f, "date") != todayStr) return@forEachCsv
        val sid = h.col(f, "service_id")
        if (sid.isEmpty()) return@forEachCsv
        when (h.col(f, "exception_type")) {
            "1" -> activeServices.add(sid)
            "2" -> activeServices.remove(sid)
        }
    }

    // 2. Routes
    val routesRaw = LinkedHashMap<String, Route>()
    zip.forEachCsv("routes.txt") { h, f ->
        val id = h.col(f, "route_id")
        if (id.isEmpty()) return@forEachCsv
        val color = normalizeHex(h.col(f, "route_color"), "1E88E5")
        val textColor = normalizeHex(h.col(f, "route_text_color"), "FFFFFF")
        routesRaw[id] = Route(
            id = id,
            shortName = h.col(f, "route_short_name").ifEmpty { id },
            longName = h.col(f, "route_long_name"),
            color = color,
            textColor = textColor,
            operator = h.col(f, "agency_id"),
            routeType = h.col(f, "route_type").toIntOrNull() ?: 3,
        )
    }

    // 3. Stops
    val stops = ArrayList<Stop>()
    val stopById = HashMap<String, Stop>()
    zip.forEachCsv("stops.txt") { h, f ->
        val id = h.col(f, "stop_id")
        val lat = h.col(f, "stop_lat").toDoubleOrNull() ?: return@forEachCsv
        val lon = h.col(f, "stop_lon").toDoubleOrNull() ?: return@forEachCsv
        if (id.isEmpty()) return@forEachCsv
        val s = Stop(
            id = id,
            name = h.col(f, "stop_name"),
            code = h.col(f, "stop_code").ifEmpty { id },
            lat = lat,
            lon = lon,
        )
        stops.add(s)
        stopById[id] = s
    }

    // 4. Today's trips
    class Builder(
        val id: String,
        val routeId: String,
        val directionId: String,
        val shapeId: String,
        val headsign: String,
        val stops: MutableList<TripStop> = ArrayList(),
    )

    val builders = HashMap<String, Builder>()
    val usedShapes = HashSet<String>()
    zip.forEachCsv("trips.txt") { h, f ->
        val tripId = h.col(f, "trip_id")
        val serviceId = h.col(f, "service_id")
        val routeId = h.col(f, "route_id")
        if (tripId.isEmpty() || serviceId !in activeServices || routeId !in routesRaw) return@forEachCsv
        val shapeId = h.col(f, "shape_id")
        if (shapeId.isNotEmpty()) usedShapes.add(shapeId)
        builders[tripId] = Builder(
            id = tripId,
            routeId = routeId,
            directionId = h.col(f, "direction_id").ifEmpty { "0" },
            shapeId = shapeId,
            headsign = h.col(f, "trip_headsign"),
        )
    }

    // 5. Stop times for today's trips
    zip.forEachCsv("stop_times.txt") { h, f ->
        val tripId = h.col(f, "trip_id")
        val b = builders[tripId] ?: return@forEachCsv
        val stopId = h.col(f, "stop_id")
        if (stopId !in stopById) return@forEachCsv
        val seq = h.col(f, "stop_sequence").toIntOrNull() ?: (b.stops.size + 1)
        val arr = h.col(f, "arrival_time").ifEmpty { null }
        val dep = h.col(f, "departure_time").ifEmpty { null }
        if (arr == null && dep == null) return@forEachCsv
        b.stops.add(
            TripStop(
                id = stopId,
                timepoint = h.col(f, "timepoint") == "1",
                sequence = seq,
                departureTime = dep,
                arrivalTime = arr,
            )
        )
    }

    // 6. Shapes referenced by those trips
    class RawPt(val seq: Int, val lat: Double, val lon: Double)
    val rawShapes = HashMap<String, ArrayList<RawPt>>()
    zip.forEachCsv("shapes.txt") { h, f ->
        val sid = h.col(f, "shape_id")
        if (sid !in usedShapes) return@forEachCsv
        val lat = h.col(f, "shape_pt_lat").toDoubleOrNull() ?: return@forEachCsv
        val lon = h.col(f, "shape_pt_lon").toDoubleOrNull() ?: return@forEachCsv
        val seq = h.col(f, "shape_pt_sequence").toIntOrNull() ?: 0
        rawShapes.getOrPut(sid) { ArrayList() }.add(RawPt(seq, lat, lon))
    }
    val shapes = HashMap<String, Shape>(rawShapes.size)
    for ((sid, pts) in rawShapes) {
        pts.sortBy { it.seq }
        shapes[sid] = Shape(
            id = sid,
            points = pts.map { ShapePoint(lat = it.lat, lon = it.lon) },
        )
    }

    // 7. Final trips + routes with directions
    val trips = ArrayList<Trip>(builders.size)
    val tripsByRouteDir = HashMap<String, MutableList<Builder>>()
    for (b in builders.values) {
        b.stops.sortBy { it.sequence }
        trips.add(
            Trip(
                id = b.id,
                routeId = b.routeId,
                directionId = b.directionId,
                shapeVariation = b.shapeId,
                stops = b.stops,
            )
        )
        tripsByRouteDir.getOrPut(b.routeId) { ArrayList() }.add(b)
    }

    val routes = ArrayList<Route>()
    for ((routeId, rawRoute) in routesRaw) {
        val routeBuilders = tripsByRouteDir[routeId] ?: continue
        val byDir = LinkedHashMap<String, MutableList<Builder>>()
        for (b in routeBuilders) byDir.getOrPut(b.directionId) { ArrayList() }.add(b)
        val directions = ArrayList<Direction>()
        var minLat = Double.MAX_VALUE
        var maxLat = -Double.MAX_VALUE
        var minLon = Double.MAX_VALUE
        var maxLon = -Double.MAX_VALUE
        for ((dirId, list) in byDir) {
            val first = list.first()
            val title = list.firstNotNullOfOrNull { it.headsign.ifBlank { null } }?.let { "To $it" }.orEmpty()
                .ifBlank { rawRoute.longName.ifBlank { "To ${rawRoute.shortName}" } }
            val dirStopIds = first.stops.map { it.id }.distinct()
            for (sid in dirStopIds) {
                val s = stopById[sid] ?: continue
                if (s.lat < minLat) minLat = s.lat
                if (s.lat > maxLat) maxLat = s.lat
                if (s.lon < minLon) minLon = s.lon
                if (s.lon > maxLon) maxLon = s.lon
            }
            directions.add(
                Direction(
                    id = dirId,
                    title = title,
                    shapes = list.map { it.shapeId }.filter { it.isNotEmpty() }.distinct(),
                    stops = dirStopIds.map { DirectionStop(id = it) },
                )
            )
        }
        val extent = if (minLat <= maxLat) RouteExtent(minLat, minLon, maxLat, maxLon) else null
        routes.add(rawRoute.copy(directions = directions, extent = extent))
    }

    val fareList = ArrayList<FareInfo>()
    zip.forEachCsv("fare_attributes.txt") { h, f ->
        val fareId = h.col(f, "fare_id")
        val price = h.col(f, "price").toDoubleOrNull()
        if (fareId.isNotEmpty() && price != null) {
            fareList.add(
                FareInfo(
                    fareId = fareId,
                    price = price,
                    currency = h.col(f, "currency_type"),
                    paymentMethod = h.col(f, "payment_method").toIntOrNull() ?: 0,
                    transfers = h.col(f, "transfers").toIntOrNull(),
                    transferDurationSecs = h.col(f, "transfer_duration").toIntOrNull(),
                )
            )
        }
    }
    val fareRules = ArrayList<FareRule>()
    zip.forEachCsv("fare_rules.txt") { h, f ->
        val fareId = h.col(f, "fare_id")
        if (fareId.isNotEmpty()) {
            fareRules.add(FareRule(fareId = fareId, routeId = h.col(f, "route_id")))
        }
    }
    val routeFares = if (fareList.isEmpty()) emptyMap() else resolveRouteFares(
        fares = fareList,
        rules = fareRules,
        routeIds = routes.map { it.id },
    )

    return GtfsData(
        routes = routes.sortedBy { it.shortName.padStart(4, '0') },
        stops = stops,
        trips = trips,
        shapes = shapes,
        timezone = agencyTimezone.ifBlank { "UTC" },
        routeFares = routeFares,
    )
}

