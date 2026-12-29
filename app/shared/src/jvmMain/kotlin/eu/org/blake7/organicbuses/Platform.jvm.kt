package eu.org.blake7.organicbuses

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual fun platformPrepareTripAlerts() = Unit

actual fun platformNotifyTripAlert(title: String, message: String) {
    println("TRIP ALERT: $title — $message")
    runCatching { java.awt.Toolkit.getDefaultToolkit().beep() }
}

private const val NOTIFIED_ALERT_KEYS = "notified_alert_keys"

private fun alertPrefs() = java.util.prefs.Preferences.userRoot().node("eu/org/blake7/organicbuses")

actual fun platformLoadNotifiedAlertKeys(): List<String> = runCatching {
    alertPrefs().get(NOTIFIED_ALERT_KEYS, "")
        .split('\n')
        .filter { it.isNotBlank() }
}.getOrDefault(emptyList())

actual fun platformSaveNotifiedAlertKeys(keys: List<String>) {
    runCatching { alertPrefs().put(NOTIFIED_ALERT_KEYS, keys.joinToString("\n")) }
}

actual fun platformInstallAvailable(): Boolean = false

actual fun platformPromptInstall(): Boolean = false

actual fun platformReadDeepLink(): InitialDeepLink? = null

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
    tripToken: String?,
) = Unit

actual fun platformShareTrip(title: String, text: String, url: String): Boolean = runCatching {
    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    clipboard.setContents(java.awt.datatransfer.StringSelection(url), null)
    println("SHARE TRIP: $title — $text — $url")
    true
}.getOrDefault(false)

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) {
    val timer = java.util.Timer("trip-alert", true)
    timer.schedule(object : java.util.TimerTask() {
        override fun run() {
            platformNotifyTripAlert(title, message)
        }
    }, delaySeconds.coerceAtLeast(1) * 1000L)
}

actual fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>) = Unit

actual fun platformLanguageTag(): String? = java.util.Locale.getDefault().toLanguageTag()

actual fun platformUpdateTripLiveActivity(title: String, detail: String, destination: String, endsAtEpoch: Long, active: Boolean) = Unit

actual fun platformHasNotificationSettings(): Boolean = false

actual fun platformUpdateAlertDeliveryConfig(proxyBaseUrl: String, alertsUrl: String?, favoriteRouteIds: Set<String>, favoriteStopIds: Set<String>) = Unit
