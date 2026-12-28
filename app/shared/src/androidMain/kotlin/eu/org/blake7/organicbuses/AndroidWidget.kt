package eu.org.blake7.organicbuses

import android.content.Context
import android.content.Intent

const val WIDGET_PREFS = "organic_buses_widget"
const val WIDGET_UPDATE_ACTION = "eu.org.blake7.organicbuses.action.UPDATE_WIDGET"

private var widgetContext: Context? = null

fun initAndroidWidget(context: Context) {
    widgetContext = context.applicationContext
}

actual fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>) {
    val ctx = widgetContext ?: return
    ctx.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("title", title)
        .putString("subtitle", subtitle)
        .putString("lines", lines.joinToString("\n"))
        .apply()
    runCatching {
        ctx.sendBroadcast(Intent(WIDGET_UPDATE_ACTION).setPackage(ctx.packageName))
    }
}
