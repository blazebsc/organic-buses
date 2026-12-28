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

actual fun platformReadDeepLink(): InitialDeepLink? = androidDeepLink

private var androidDeepLink: InitialDeepLink? = null

fun initAndroidDeepLink(url: String?) {
    androidDeepLink = parseDeepLinkUrl(url)
}

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
    tripToken: String?,
) = Unit

private var androidShareContext: android.content.Context? = null

fun initAndroidShare(context: android.content.Context) {
    androidShareContext = context.applicationContext
}

actual fun platformShareTrip(title: String, text: String, url: String): Boolean = runCatching {
    val ctx = androidShareContext ?: return false
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_SUBJECT, title)
        putExtra(android.content.Intent.EXTRA_TEXT, "$text\n$url")
    }
    val chooser = android.content.Intent.createChooser(send, title).apply {
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(chooser)
    true
}.getOrDefault(false)

actual fun platformLanguageTag(): String? = java.util.Locale.getDefault().toLanguageTag()

actual fun platformUpdateTripLiveActivity(title: String, detail: String, destination: String, endsAtEpoch: Long, active: Boolean) = Unit
