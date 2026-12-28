package eu.org.blake7.organicbuses.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

internal const val WEAR_SNAPSHOT_PATH = "/organic_buses_snapshot"
internal const val WEAR_PREFS = "wear_snapshot"

internal fun saveSnapshot(context: Context, title: String, subtitle: String, lines: List<String>) {
    context.getSharedPreferences(WEAR_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("title", title)
        .putString("subtitle", subtitle)
        .putString("lines", lines.joinToString("\n"))
        .apply()
}

class SnapshotListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        try {
            for (event in dataEvents) {
                if (event.type != com.google.android.gms.wearable.DataEvent.TYPE_CHANGED) continue
                val item = event.dataItem
                if (item.uri.path != WEAR_SNAPSHOT_PATH) continue
                val map = DataMapItem.fromDataItem(item).dataMap
                saveSnapshot(
                    this,
                    map.getString("title") ?: "Organic Buses",
                    map.getString("subtitle") ?: "",
                    map.getStringArrayList("lines").orEmpty(),
                )
                sendBroadcast(android.content.Intent(WEAR_SNAPSHOT_PATH).setPackage(packageName))
            }
        } finally {
            dataEvents.release()
        }
    }
}
