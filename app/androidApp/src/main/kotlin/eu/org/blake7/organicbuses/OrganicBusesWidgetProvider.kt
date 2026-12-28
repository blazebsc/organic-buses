package eu.org.blake7.organicbuses

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class OrganicBusesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WIDGET_UPDATE_ACTION) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, OrganicBusesWidgetProvider::class.java))
            for (widgetId in ids) {
                updateWidget(context, manager, widgetId)
            }
        }
    }

    companion object {
        internal fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            val title = prefs.getString("title", null) ?: context.getString(R.string.app_name)
            val subtitle = prefs.getString("subtitle", null) ?: context.getString(R.string.widget_empty_subtitle)
            val savedLines = prefs.getString("lines", null)
                ?.split('\n')
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val lines = savedLines.ifEmpty { listOf(context.getString(R.string.widget_empty_subtitle)) }

            val views = RemoteViews(context.packageName, R.layout.widget_organic_buses)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_subtitle, subtitle)
            val lineIds = intArrayOf(R.id.widget_line1, R.id.widget_line2, R.id.widget_line3)
            lineIds.forEachIndexed { index, viewId ->
                val line = lines.getOrNull(index).orEmpty()
                views.setTextViewText(viewId, line)
                views.setViewVisibility(viewId, if (line.isBlank()) View.GONE else View.VISIBLE)
            }
            val description = buildString {
                append(title)
                if (subtitle.isNotBlank()) append(", ").append(subtitle)
                lines.forEach { append(", ").append(it) }
            }
            views.setContentDescription(R.id.widget_root, description)

            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
