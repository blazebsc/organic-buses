package eu.org.blake7.organicbuses.core

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val p1 = lat1 * PI / 180.0
    val p2 = lat2 * PI / 180.0
    val dp = p2 - p1
    val dl = (lon2 - lon1) * PI / 180.0
    val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
    return 6371000.0 * 2 * asin(min(1.0, sqrt(a)))
}

data class StopDist(val stop: Stop, val meters: Double)

/** Stops within [radiusMeters], nearest first; falls back to the [fallbackNearest] closest. */
fun stopsNear(
    stops: Collection<Stop>,
    lat: Double,
    lon: Double,
    radiusMeters: Double = 800.0,
    limit: Int = 12,
    fallbackNearest: Int = 3,
): List<StopDist> {
    val all = stops.map { StopDist(it, haversineMeters(lat, lon, it.lat, it.lon)) }
    val near = all.filter { it.meters <= radiusMeters }.sortedBy { it.meters }.take(limit)
    return if (near.isNotEmpty()) near else all.sortedBy { it.meters }.take(fallbackNearest)
}

data class DepartureOption(
    val route: Route,
    val trip: Trip,
    val stopId: String,
    val headsign: String,
    val directionId: String,
    val scheduledSecs: Int,
    val etaSecs: Int,
    val minsUntil: Int,
    val live: Boolean,
)

internal fun headsignFor(route: Route, trip: Trip, vehicle: Vehicle?): String {
    val v = vehicle?.headsign?.takeIf { it.isNotBlank() }
    if (v != null) return v
    val t = route.directions.firstOrNull { it.id == trip.directionId }?.title?.removePrefix("To ").orEmpty()
    return t.ifBlank { route.longName.ifBlank { route.shortName } }
}

/**
 * Next departures for every stop, computed from the schedule with live vehicle delay folded in.
 * A trip whose live vehicle has already passed a stop contributes nothing for that stop.
 */
fun departuresByStop(
    trips: List<Trip>,
    routesById: Map<String, Route>,
    vehicles: List<Vehicle>,
    nowSecs: Int,
    horizonSecs: Int = 3 * 3600,
    stopFilter: Set<String>? = null,
): Map<String, List<DepartureOption>> {
    val vehiclesByTrip = vehicles.associateBy { it.tripId }
    val out = HashMap<String, MutableList<DepartureOption>>()
    for (trip in trips) {
        val route = routesById[trip.routeId] ?: continue
        if (trip.stops.isEmpty()) continue
        val times = trip.stops.map { timeToSeconds(it.arrivalTime ?: it.departureTime) }
        val vehicle = vehiclesByTrip[trip.id]
        val nextIdx = vehicle?.let { v -> trip.stops.indexOfFirst { it.id == v.nextStopId } } ?: -1
        for ((idx, ts) in trip.stops.withIndex()) {
            if (stopFilter != null && ts.id !in stopFilter) continue
            val scheduled = times[idx] ?: continue
            val delay = vehicle?.scheduleAdherance ?: 0
            if (vehicle != null && nextIdx >= 0 && idx < nextIdx) continue
            val eta = scheduled + delay
            val rel = eta - nowSecs
            if (rel < -90 || rel > horizonSecs) continue
            val mins = if (rel <= 30) 0 else ((rel + 59) / 60).toInt()
            out.getOrPut(ts.id) { ArrayList() }.add(
                DepartureOption(
                    route = route, trip = trip, stopId = ts.id,
                    headsign = headsignFor(route, trip, vehicle),
                    directionId = trip.directionId,
                    scheduledSecs = scheduled, etaSecs = eta,
                    minsUntil = mins, live = vehicle != null,
                )
            )
        }
    }
    for (list in out.values) list.sortBy { it.etaSecs }
    return out
}

/**
 * Transit-style nearby rows: one per route, taken from the closest stop to the user that serves it.
 */
fun nearbyRouteRows(
    nearby: List<StopDist>,
    departuresByStop: Map<String, List<DepartureOption>>,
): List<DepartureOption> {
    val byRoute = LinkedHashMap<String, DepartureOption>()
    for (sd in nearby) {
        for (d in departuresByStop[sd.stop.id].orEmpty()) {
            if (!byRoute.containsKey(d.route.id)) byRoute[d.route.id] = d
        }
    }
    return byRoute.values.sortedBy { it.etaSecs }
}

data class JourneyLeg(
    val routeId: String,
    val tripId: String,
    val headsign: String,
    val boardStopId: String,
    val alightStopId: String,
    val departSecs: Int,
    val arriveSecs: Int,
    val live: Boolean,
)

data class Journey(
    val legs: List<JourneyLeg>,
    val departSecs: Int,
    val arriveSecs: Int,
    val live: Boolean,
)

/** Direct trips from any origin stop to [destStopId], plus one-transfer options. */
fun planJourneys(
    originStopIds: List<String>,
    destStopId: String,
    trips: List<Trip>,
    routesById: Map<String, Route>,
    vehicles: List<Vehicle>,
    nowSecs: Int,
    maxResults: Int = 6,
): List<Journey> {
    val vehiclesByTrip = vehicles.associateBy { it.tripId }
    if (destStopId in originStopIds) return emptyList()

    class Info(val trip: Trip, val route: Route, val times: List<Int?>, val destIdx: Int)

    val infos = trips.mapNotNull { trip ->
        val route = routesById[trip.routeId] ?: return@mapNotNull null
        val times = trip.stops.map { timeToSeconds(it.arrivalTime ?: it.departureTime) }
        val destIdx = trip.stops.indexOfFirst { it.id == destStopId }
        Info(trip, route, times, destIdx)
    }
    val boardsByStop = HashMap<String, ArrayList<Pair<Int, Int>>>()
    val toDestByStop = HashMap<String, ArrayList<Pair<Int, Int>>>()
    infos.forEachIndexed { i, info ->
        info.trip.stops.forEachIndexed { idx, ts ->
            if (info.times[idx] != null) {
                boardsByStop.getOrPut(ts.id) { ArrayList() }.add(i to idx)
                if (info.destIdx > idx) toDestByStop.getOrPut(ts.id) { ArrayList() }.add(i to idx)
            }
        }
    }

    fun legFor(infoIdx: Int, boardIdx: Int, alightIdx: Int): JourneyLeg? {
        val info = infos[infoIdx]
        val dep = info.times[boardIdx] ?: return null
        val arr = info.times[alightIdx] ?: return null
        val v = vehiclesByTrip[info.trip.id]
        if (v != null) {
            val nextIdx = info.trip.stops.indexOfFirst { it.id == v.nextStopId }
            if (nextIdx >= 0 && boardIdx < nextIdx) return null
        }
        val d = v?.scheduleAdherance ?: 0
        val depA = dep + d
        var arrA = arr + d
        if (arrA < depA) arrA += 86400
        return JourneyLeg(
            routeId = info.route.id, tripId = info.trip.id,
            headsign = headsignFor(info.route, info.trip, v),
            boardStopId = info.trip.stops[boardIdx].id,
            alightStopId = info.trip.stops[alightIdx].id,
            departSecs = depA, arriveSecs = arrA, live = v != null,
        )
    }

    val journeys = ArrayList<Journey>()
    val seenDirect = HashSet<String>()
    val seenTransfer = HashSet<String>()

    for (o in originStopIds) {
        for ((ii, boardIdx) in boardsByStop[o].orEmpty()) {
            val info = infos[ii]
            if (info.destIdx <= boardIdx) continue
            val leg = legFor(ii, boardIdx, info.destIdx) ?: continue
            if (leg.departSecs < nowSecs - 60) continue
            if (!seenDirect.add(leg.tripId)) continue
            journeys.add(Journey(listOf(leg), leg.departSecs, leg.arriveSecs, leg.live))
        }
    }

    for (o in originStopIds) {
        for ((ii, boardIdx) in boardsByStop[o].orEmpty()) {
            val info = infos[ii]
            if (info.destIdx in 1..boardIdx) continue
            for (x in (boardIdx + 1) until info.trip.stops.size) {
                val xStop = info.trip.stops[x].id
                val second = toDestByStop[xStop] ?: continue
                val leg1 = legFor(ii, boardIdx, x) ?: continue
                if (leg1.departSecs < nowSecs - 60) continue
                for ((ii2, boardIdx2) in second) {
                    val info2 = infos[ii2]
                    if (info2.trip.id == info.trip.id) continue
                    val leg2 = legFor(ii2, boardIdx2, info2.destIdx) ?: continue
                    if (leg2.departSecs < leg1.arriveSecs + 120) continue
                    if (!seenTransfer.add(leg1.tripId + ">" + leg2.tripId)) continue
                    journeys.add(Journey(listOf(leg1, leg2), leg1.departSecs, leg2.arriveSecs, leg1.live || leg2.live))
                }
            }
        }
    }

    return journeys
        .sortedWith(compareBy<Journey> { it.arriveSecs }.thenBy { it.legs.size })
        .take(maxResults)
}

fun formatTimeOfDay(secs: Int): String {
    val s = ((secs % 86400) + 86400) % 86400
    val h = s / 3600
    val m = (s % 3600) / 60
    return h.toString().padStart(2, '0') + ":" + m.toString().padStart(2, '0')
}
