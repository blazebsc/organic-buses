package eu.org.blake7.organicbuses

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView

class NotificationSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(ALERT_DELIVERY_PREFS, MODE_PRIVATE)
        val padding = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
            setPadding(padding, padding, padding, padding)
        }
        root.addView(TextView(this).apply {
            text = "Alert notifications"
            setTextColor(Color.WHITE)
            textSize = 20f
        })
        root.addView(TextView(this).apply {
            text = "Choose how Android delivers favourite-route/stop disruptions."
            setTextColor(Color.parseColor("#AAB4BE"))
            textSize = 13f
            setPadding(0, 8, 0, 16)
        })

        val modes = listOf(
            "off" to "Off (alerts while app is open)",
            "background" to "Run in background (poll alerts every 15 min)",
            "ntfy" to "ntfy topic (ntfy.sh or self-hosted)",
            "unifiedpush" to "UnifiedPush distributor (Sunup / ntfy app)",
        )
        val group = RadioGroup(this)
        val current = prefs.getString("mode", "off")
        modes.forEach { (key, label) ->
            group.addView(RadioButton(this).apply {
                id = key.hashCode()
                text = label
                setTextColor(Color.WHITE)
                isChecked = key == current
            })
        }
        root.addView(group)

        val topic = EditText(this).apply {
            hint = "ntfy topic or URL (e.g. organic-buses-alerts)"
            setHintTextColor(Color.parseColor("#8FA0AE"))
            setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString("ntfy_topic", ""))
        }
        root.addView(topic)

        val save = Button(this).apply {
            text = "Save"
            setOnClickListener {
                val checked = group.checkedRadioButtonId
                val mode = when (checked) {
                    "background".hashCode() -> "background"
                    "ntfy".hashCode() -> "ntfy"
                    "unifiedpush".hashCode() -> "unifiedpush"
                    else -> "off"
                }
                applyAndroidAlertDeliverySettings(this@NotificationSettingsActivity, mode, topic.text.toString())
                finish()
            }
        }
        root.addView(save, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = padding
        })
        setContentView(root)
    }
}
