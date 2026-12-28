package eu.org.blake7.organicbuses

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun platformPrepareTripAlerts() = Unit

actual fun platformNotifyTripAlert(title: String, message: String) = TripAlertNotifier.notify(title, message)

actual fun platformLoadNotifiedAlertKeys(): List<String> = TripAlertNotifier.loadNotifiedAlertKeys()

actual fun platformSaveNotifiedAlertKeys(keys: List<String>) = TripAlertNotifier.saveNotifiedAlertKeys(keys)

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) =
    TripAlertNotifier.schedule(delaySeconds, title, message)

actual fun platformInstallAvailable(): Boolean = false

actual fun platformPromptInstall(): Boolean = false

actual fun platformHasOrganicMaps(): Boolean = true

actual fun platformReadDeepLink(): InitialDeepLink? = null

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
) = Unit
