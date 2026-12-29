package eu.org.blake7.organicbuses

import android.app.Application

class OrganicBusesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initAndroidWidget(this)
        initAndroidAlertDelivery(this)
    }
}
