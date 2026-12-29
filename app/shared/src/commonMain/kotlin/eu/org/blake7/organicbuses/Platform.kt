package eu.org.blake7.organicbuses

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** Ask the platform for trip-alert notification permission where needed. */
expect fun platformPrepareTripAlerts()

/** Show a local get-off / leave-now alert while GO mode is active. */
expect fun platformNotifyTripAlert(title: String, message: String)

/** Persisted service-alert dedupe keys, oldest first. */
expect fun platformLoadNotifiedAlertKeys(): List<String>

/** Persist service-alert dedupe keys so restarts do not repeat notifications. */
expect fun platformSaveNotifiedAlertKeys(keys: List<String>)

/** True when a browser PWA install prompt is waiting; false on native. */
expect fun platformInstallAvailable(): Boolean

/** Show the browser PWA install prompt. Returns false when unavailable. */
expect fun platformPromptInstall(): Boolean

/** Web deep links: ?region=...&route=...&stop=...&dest=...&trip=... */
data class InitialDeepLink(
    val regionId: String? = null,
    val routeId: String? = null,
    val stopId: String? = null,
    val destinationId: String? = null,
    val tripToken: String? = null,
)

expect fun platformReadDeepLink(): InitialDeepLink?

expect fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
    tripToken: String?,
)

/** Share text and a link through the platform share sheet or clipboard. */
expect fun platformShareTrip(title: String, text: String, url: String): Boolean

/** Schedule a local reminder notification after [delaySeconds]. */
expect fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String)

/** Publish a compact home-screen widget snapshot; no-op on platforms without widgets. */
expect fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>)

/** Current device language tag (e.g. en-NZ, es-ES), if available. */
expect fun platformLanguageTag(): String?

/** True where notification delivery settings (background polling / UnifiedPush / ntfy) are available. */
expect fun platformHasNotificationSettings(): Boolean

/** Publish the proxy base, current alerts URL and favourites for Android alert delivery. */
expect fun platformUpdateAlertDeliveryConfig(
    proxyBaseUrl: String,
    alertsUrl: String?,
    favoriteRouteIds: Set<String>,
    favoriteStopIds: Set<String>,
)

/** Update or clear the OS live activity shown during GO guidance. */
expect fun platformUpdateTripLiveActivity(
    title: String,
    detail: String,
    destination: String,
    endsAtEpoch: Long,
    active: Boolean,
)
