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

actual fun platformInstallAvailable(): Boolean = false

actual fun platformPromptInstall(): Boolean = false

actual fun platformHasOrganicMaps(): Boolean = false

actual fun platformReadDeepLink(): InitialDeepLink? = null

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
) = Unit

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) {
    val timer = java.util.Timer("trip-alert", true)
    timer.schedule(object : java.util.TimerTask() {
        override fun run() {
            platformNotifyTripAlert(title, message)
        }
    }, delaySeconds.coerceAtLeast(1) * 1000L)
}
