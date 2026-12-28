package eu.org.blake7.organicbuses

class WasmPlatform: Platform {
    override val name: String = "Web with Kotlin/Wasm"
}

actual fun getPlatform(): Platform = WasmPlatform()

actual fun platformPrepareTripAlerts() = Unit

actual fun platformNotifyTripAlert(title: String, message: String) = Unit

actual fun platformInstallAvailable(): Boolean = false

actual fun platformPromptInstall(): Boolean = false

actual fun platformHasOrganicMaps(): Boolean = false
