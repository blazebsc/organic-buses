package eu.org.blake7.organicbuses.core

import kotlinx.serialization.Serializable

@Serializable
data class Route(
    val id: String,
    val shortName: String = "",
    val longName: String = "",
    val color: String = "888888",
    val textColor: String = "ffffff",
    val operator: String = "",
    val routeType: Int = 3,
    val extent: RouteExtent? = null,
    val directions: List<Direction> = emptyList(),
)

/** Human-readable GTFS route_type label (basic and extended ranges). */
fun routeModeLabel(routeType: Int): String = when (routeType) {
    0 -> "Tram"
    1 -> "Metro"
    2 -> "Train"
    3 -> "Bus"
    4 -> "Ferry"
    5 -> "Cable tram"
    6 -> "Aerial lift"
    7 -> "Funicular"
    11 -> "Trolleybus"
    12 -> "Monorail"
    in 100..199 -> "Train"
    in 200..299 -> "Coach"
    in 300..399 -> "Rail"
    in 700..799 -> "Bus"
    in 800..899 -> "Trolleybus"
    in 900..999 -> "Tram"
    in 1000..1099 -> "Ferry"
    in 1200..1299 -> "Ferry"
    in 1300..1399 -> "Aerial lift"
    in 1400..1499 -> "Funicular"
    else -> "Transit"
}

@Serializable
data class RouteExtent(val minLat: Double, val minLon: Double, val maxLat: Double, val maxLon: Double)

@Serializable
data class Shape(val id: String, val points: List<ShapePoint> = emptyList())

@Serializable
data class ShapePoint(val lat: Double, val lon: Double)

@Serializable
data class Trip(
    val id: String,
    val routeId: String = "",
    val directionId: String = "",
    val shapeVariation: String = "",
    val stops: List<TripStop> = emptyList(),
)

@Serializable
data class TripStop(
    val id: String,
    val timepoint: Boolean = false,
    val sequence: Int = 0,
    val departureTime: String? = null,
    val arrivalTime: String? = null,
)

@Serializable
data class Direction(
    val id: String,
    val title: String = "",
    val shapes: List<String> = emptyList(),
    val stops: List<DirectionStop> = emptyList(),
)

@Serializable
data class DirectionStop(val id: String, val timepoint: Boolean = false)

@Serializable
data class Stop(val id: String, val name: String = "", val code: String = "", val lat: Double, val lon: Double)

@Serializable
data class Vehicle(
    val id: String,
    val routeId: String = "",
    val tripId: String = "",
    val headsign: String = "",
    val location: VehicleLocation,
    val speed: Double = 0.0,
    val heading: Double = 0.0,
    val nextStopId: String = "",
    val scheduleAdherance: Int = 0,
    val time: Long = 0,
)

@Serializable
data class VehicleLocation(val lat: Double, val lon: Double)

@Serializable
data class ServiceAlert(
    val id: String = "",
    val header: String = "",
    val description: String = "",
    val effect: String = "",
    val cause: String = "",
    val routeIds: List<String> = emptyList(),
    val stopIds: List<String> = emptyList(),
    val start: Long = 0,
    val end: Long = 0,
)

/** Stops served by a route (deduped, in first-appearance order across its directions). */
fun Route.stopIds(): List<String> = directions.flatMap { d -> d.stops.map { it.id } }.distinct()


@Serializable
data class FareInfo(
    val fareId: String = "",
    val price: Double = 0.0,
    val currency: String = "",
    val paymentMethod: Int = 0,
    val transfers: Int? = null,
    val transferDurationSecs: Int? = null,
)

internal data class FareRule(val fareId: String, val routeId: String)

/** Route-to-fare assignment from GTFS fare_attributes/fare_rules, including single-fare feeds. */
internal fun resolveRouteFares(
    fares: List<FareInfo>,
    rules: List<FareRule>,
    routeIds: List<String>,
): Map<String, FareInfo> {
    val byId = fares.associateBy { it.fareId }
    val byRoute = LinkedHashMap<String, String>()
    var defaultFareId: String? = null
    for (rule in rules) {
        if (rule.routeId.isEmpty()) {
            if (defaultFareId == null) defaultFareId = rule.fareId
        } else if (rule.routeId !in byRoute) {
            byRoute[rule.routeId] = rule.fareId
        }
    }
    val singleFare = if (rules.isEmpty() && fares.size == 1) fares.first() else null
    val out = LinkedHashMap<String, FareInfo>()
    for (routeId in routeIds) {
        val fareId = byRoute[routeId] ?: defaultFareId
        val fare = fareId?.let { byId[it] } ?: singleFare
        if (fare != null) out[routeId] = fare
    }
    return out
}

/** Human-readable fare summary for route details. */
fun fareSummary(fare: FareInfo): String {
    val whole = fare.price.toLong()
    val cents = ((fare.price - whole) * 100 + 0.5).toInt()
    val num = if (cents == 0) whole.toString() else "$whole.${cents.toString().padStart(2, '0')}"
    val currency = fare.currency.uppercase()
    val symbol = when (currency) {
        "USD", "CAD", "AUD", "NZD", "SGD", "HKD", "MXN" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY", "CNY" -> "¥"
        "INR" -> "₹"
        else -> ""
    }
    val priceText = if (symbol.isNotEmpty()) "$symbol$num $currency" else "$num $currency".trim()
    val parts = ArrayList<String>()
    parts.add(priceText)
    parts.add(if (fare.paymentMethod == 1) "Pay before boarding" else "Pay on board")
    val transfers = fare.transfers
    val durationMin = fare.transferDurationSecs?.let { (it / 60).coerceAtLeast(1) }
    when {
        transfers == 0 -> parts.add("No transfers")
        durationMin != null -> parts.add("Transfers within $durationMin min")
        transfers == null -> parts.add("Unlimited transfers")
        transfers == 1 -> parts.add("1 transfer")
        else -> parts.add("$transfers transfers")
    }
    return parts.joinToString(" · ")
}
