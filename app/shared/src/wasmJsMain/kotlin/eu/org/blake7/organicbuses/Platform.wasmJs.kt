package eu.org.blake7.organicbuses

class WasmPlatform: Platform {
    override val name: String = "Web with Kotlin/Wasm"
}

actual fun getPlatform(): Platform = WasmPlatform()

actual fun platformPrepareTripAlerts() = Unit

actual fun platformNotifyTripAlert(title: String, message: String) = Unit

actual fun platformLoadNotifiedAlertKeys(): List<String> = emptyList()

actual fun platformSaveNotifiedAlertKeys(keys: List<String>) = Unit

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

actual fun platformShareTrip(title: String, text: String, url: String): Boolean = false

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) = Unit

actual fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>) = Unit

actual fun platformLanguageTag(): String? = null

actual fun platformUpdateTripLiveActivity(title: String, detail: String, destination: String, endsAtEpoch: Long, active: Boolean) = Unit

actual fun platformHasNotificationSettings(): Boolean = false

actual fun platformUpdateAlertDeliveryConfig(proxyBaseUrl: String, alertsUrl: String?, favoriteRouteIds: Set<String>, favoriteStopIds: Set<String>) = Unit
