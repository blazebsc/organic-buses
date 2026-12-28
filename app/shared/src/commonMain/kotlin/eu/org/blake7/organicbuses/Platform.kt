package eu.org.blake7.organicbuses

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** Ask the platform for trip-alert notification permission where needed. */
expect fun platformPrepareTripAlerts()

/** Show a local get-off / leave-now alert while GO mode is active. */
expect fun platformNotifyTripAlert(title: String, message: String)
