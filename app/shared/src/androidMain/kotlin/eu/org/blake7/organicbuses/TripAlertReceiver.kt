package eu.org.blake7.organicbuses

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TripAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Trip reminder"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Your bus is coming"
        TripAlertNotifier.notifyFrom(context, title, message)
    }

    companion object {
        const val EXTRA_TITLE = "trip_alert_title"
        const val EXTRA_MESSAGE = "trip_alert_message"
    }
}
