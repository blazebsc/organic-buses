package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.LatLon
import eu.org.blake7.organicbuses.core.haversineMeters
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal data class GoWalkTarget(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isBoardingStop: Boolean,
)

internal enum class WalkTurn { AHEAD, SLIGHT_RIGHT, RIGHT, BEHIND, LEFT, SLIGHT_LEFT }

internal data class GoWalkGuidance(
    val target: GoWalkTarget,
    val distanceMeters: Double,
    val bearingDegrees: Double,
    val relativeDegrees: Double?,
    val arrowRotationDegrees: Float,
)

/** The next stop to walk to during GO, using stop coordinates when the planner provided them. */
internal fun goWalkTarget(status: GoStatus): GoWalkTarget? {
    if (status.phase == GoPhase.RIDE || status.phase == GoPhase.ARRIVED) return null
    val leg = status.currentLeg ?: return null
    if (leg.mode == "WALK") {
        val next = status.windows.getOrNull(status.legIndex + 1)?.leg
        val lat = leg.toLat ?: next?.fromLat ?: return null
        val lon = leg.toLon ?: next?.fromLon ?: return null
        val laterTransit = status.windows.drop(status.legIndex + 1).any { it.leg.mode != "WALK" }
        return GoWalkTarget(
            name = leg.toName.ifBlank { next?.fromName.orEmpty() },
            latitude = lat,
            longitude = lon,
            isBoardingStop = laterTransit,
        )
    }
    if (status.phase == GoPhase.WAIT) {
        val lat = leg.fromLat ?: return null
        val lon = leg.fromLon ?: return null
        return GoWalkTarget(leg.fromName, lat, lon, isBoardingStop = true)
    }
    return null
}

internal fun normalizeBearing(degrees: Double): Double {
    val d = degrees % 360.0
    return if (d < 0.0) d + 360.0 else d
}

internal fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val phi1 = lat1 * PI / 180.0
    val phi2 = lat2 * PI / 180.0
    val dLambda = (lon2 - lon1) * PI / 180.0
    val y = sin(dLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
    return normalizeBearing(atan2(y, x) * 180.0 / PI)
}

internal fun walkTurn(relativeDegrees: Double): WalkTurn {
    val d = normalizeBearing(relativeDegrees)
    return when {
        d < 30.0 || d >= 330.0 -> WalkTurn.AHEAD
        d < 75.0 -> WalkTurn.SLIGHT_RIGHT
        d < 150.0 -> WalkTurn.RIGHT
        d < 210.0 -> WalkTurn.BEHIND
        d < 285.0 -> WalkTurn.LEFT
        else -> WalkTurn.SLIGHT_LEFT
    }
}

/** Index into the 8 compass points (N, NE, E, SE, S, SW, W, NW). */
internal fun compassPointIndex(bearingDegrees: Double): Int =
    (((normalizeBearing(bearingDegrees) + 22.5) / 45.0).toInt()) % 8

internal fun goWalkGuidance(user: LatLon, status: GoStatus, headingDegrees: Float?): GoWalkGuidance? {
    val target = goWalkTarget(status) ?: return null
    val distance = haversineMeters(user.lat, user.lon, target.latitude, target.longitude)
    val bearing = bearingDegrees(user.lat, user.lon, target.latitude, target.longitude)
    val heading = headingDegrees?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 }
    val relative = heading?.let { normalizeBearing(bearing - it) }
    return GoWalkGuidance(
        target = target,
        distanceMeters = distance,
        bearingDegrees = bearing,
        relativeDegrees = relative,
        arrowRotationDegrees = (relative ?: bearing).toFloat(),
    )
}
