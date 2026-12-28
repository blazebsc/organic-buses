package eu.org.blake7.organicbuses.wear

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable

class WearMainActivity : Activity() {
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var linesView: LinearLayout
    private lateinit var emptyView: TextView

    private val dataListener = com.google.android.gms.wearable.DataClient.OnDataChangedListener { events ->
        runOnUiThread {
            readSnapshot(events)
            loadSnapshot()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadSnapshot()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        loadSnapshot()
    }

    override fun onResume() {
        super.onResume()
        loadSnapshot()
        runCatching {
            Wearable.getDataClient(this).addListener(dataListener, Uri.parse("wear://*/$WEAR_SNAPSHOT_PATH"), 0)
            Wearable.getDataClient(this).getDataItems(Uri.parse("wear://*/$WEAR_SNAPSHOT_PATH"))
                .addOnSuccessListener { buffer ->
                    try {
                        if (buffer.count > 0) {
                            readSnapshot(buffer)
                            loadSnapshot()
                        }
                    } finally {
                        buffer.release()
                    }
                }
        }
        val filter = IntentFilter(WEAR_SNAPSHOT_PATH)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { Wearable.getDataClient(this).removeListener(dataListener) }
        runCatching { unregisterReceiver(receiver) }
    }

    private fun readSnapshot(buffer: DataEventBuffer) {
        try {
            for (event in buffer) {
                if (event.type != com.google.android.gms.wearable.DataEvent.TYPE_CHANGED) continue
                val item = event.dataItem
                if (item.uri.path != WEAR_SNAPSHOT_PATH) continue
                val map = DataMapItem.fromDataItem(item).dataMap
                readSnapshot(map.getString("title") ?: "Organic Buses", map.getString("subtitle") ?: "", map.getStringArrayList("lines").orEmpty())
            }
        } finally {
            buffer.release()
        }
    }

    private fun readSnapshot(buffer: com.google.android.gms.wearable.DataItemBuffer) {
        for (i in 0 until buffer.count) {
            val item = buffer.get(i)
            if (item.uri.path != WEAR_SNAPSHOT_PATH) continue
            val map = DataMapItem.fromDataItem(item).dataMap
            readSnapshot(map.getString("title") ?: "Organic Buses", map.getString("subtitle") ?: "", map.getStringArrayList("lines").orEmpty())
        }
    }

    private fun readSnapshot(title: String, subtitle: String, lines: List<String>) {
        saveSnapshot(this, title, subtitle, lines)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0B0F14"))
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val header = TextView(this).apply {
            text = "Organic Buses"
            setTextColor(Color.parseColor("#35C46B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
        }
        titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        subtitleView = TextView(this).apply {
            setTextColor(Color.parseColor("#9AA8B6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(6))
        }
        linesView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        emptyView = TextView(this).apply {
            text = "Open Organic Buses on your phone to sync departures"
            setTextColor(Color.parseColor("#9AA8B6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
        }
        root.addView(header)
        root.addView(titleView)
        root.addView(subtitleView)
        root.addView(linesView)
        root.addView(emptyView)
        setContentView(root)
    }

    private fun loadSnapshot() {
        val prefs = getSharedPreferences(WEAR_PREFS, MODE_PRIVATE)
        val title = prefs.getString("title", null)
        val subtitle = prefs.getString("subtitle", null)
        val lines = prefs.getString("lines", null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
        if (title == null || lines.isEmpty()) {
            titleView.text = ""
            subtitleView.text = ""
            linesView.removeAllViews()
            emptyView.visibility = View.VISIBLE
            return
        }
        emptyView.visibility = View.GONE
        titleView.text = title
        subtitleView.text = subtitle.orEmpty()
        linesView.removeAllViews()
        lines.take(3).forEach { line ->
            val view = TextView(this).apply {
                text = line
                setTextColor(Color.parseColor("#E8EEF4"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, dp(3))
            }
            linesView.addView(view)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
