package eu.org.blake7.organicbuses

import android.app.Application

class OrganicBusesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TripAlertNotifier.init(this)
        initAndroidWidget(this)
        initAndroidAlertDelivery(this)
    }
}
