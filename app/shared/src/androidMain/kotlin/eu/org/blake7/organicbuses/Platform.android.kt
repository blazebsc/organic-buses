package eu.org.blake7.organicbuses

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun platformPrepareTripAlerts() = Unit

actual fun platformNotifyTripAlert(title: String, message: String) = TripAlertNotifier.notify(title, message)
