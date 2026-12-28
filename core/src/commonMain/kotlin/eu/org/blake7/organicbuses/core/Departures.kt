package eu.org.blake7.organicbuses.core

/** Upcoming departures at a stop for one route. */
data class Departure(val tripId: String, val directionTitle: String?, val timeText: String, val secondsFromNow: Int)

fun timeToSeconds(time: String?): Int? {
    if (time.isNullOrBlank()) return null
    val parts = time.split(":").map { it.toIntOrNull() ?: return null }
    if (parts.size < 2) return null
    return parts[0] * 3600 + parts[1] * 60 + (parts.getOrElse(2) { 0 })
}

/** Scheduled departures at [stopId] on [routeId], soonest first (includes the last 2 min). */
fun departuresFor(trips: List<Trip>, routeId: String, stopId: String, nowSecs: Int): List<Departure> {
    return trips.asSequence()
        .filter { it.routeId == routeId }
        .mapNotNull { trip ->
            val ts = trip.stops.firstOrNull { it.id == stopId } ?: return@mapNotNull null
            val secs = timeToSeconds(ts.arrivalTime ?: ts.departureTime) ?: return@mapNotNull null
            Departure(trip.id, null, ts.arrivalTime ?: ts.departureTime.orEmpty(), secs)
        }
        .filter { it.secondsFromNow >= nowSecs - 120 }
        .sortedBy { it.secondsFromNow }
        .take(8)
        .toList()
}
