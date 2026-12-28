package eu.org.blake7.organicbuses

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** Ask the platform for trip-alert notification permission where needed. */
expect fun platformPrepareTripAlerts()

/** Show a local get-off / leave-now alert while GO mode is active. */
expect fun platformNotifyTripAlert(title: String, message: String)

/** True when a browser PWA install prompt is waiting; false on native. */
expect fun platformInstallAvailable(): Boolean

/** Show the browser PWA install prompt. Returns false when unavailable. */
expect fun platformPromptInstall(): Boolean

/** True only on builds that ship the optional Organic Maps map engine screen. */
expect fun platformHasOrganicMaps(): Boolean
