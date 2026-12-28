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
