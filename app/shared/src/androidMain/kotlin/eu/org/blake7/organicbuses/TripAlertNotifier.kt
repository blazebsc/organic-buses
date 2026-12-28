package eu.org.blake7.organicbuses

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object TripAlertNotifier {
    private const val CHANNEL_ID = "trip_alerts"
    private const val REQUEST_CODE = 4201
    private const val PREFS_NAME = "organic_buses"
    private const val NOTIFIED_ALERTS_KEY = "notified_alert_keys"
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        ensureChannel()
    }

    private fun ensureChannel() {
        val ctx = appContext ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, "Trip alerts", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Leave-now, departure and get-off alerts for your trips"
        channel.enableVibration(true)
        nm.createNotificationChannel(channel)
    }

    fun loadNotifiedAlertKeys(): List<String> {
        val ctx = appContext ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(NOTIFIED_ALERTS_KEY, null)
            ?: return emptyList()
        return raw.split('\n').filter { it.isNotBlank() }
    }

    fun saveNotifiedAlertKeys(keys: List<String>) {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(NOTIFIED_ALERTS_KEY, keys.joinToString("\n"))
            .apply()
    }

    fun notify(title: String, message: String) {
        val ctx = appContext ?: return
        notifyFrom(ctx, title, message)
    }

    fun notifyFrom(context: Context, title: String, message: String) {
        appContext = context.applicationContext
        ensureChannel()
        val ctx = appContext ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(ctx).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
        }
    }

    fun schedule(delaySeconds: Int, title: String, message: String) {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, TripAlertReceiver::class.java)
            .putExtra(TripAlertReceiver.EXTRA_TITLE, title)
            .putExtra(TripAlertReceiver.EXTRA_MESSAGE, message)
        val pending = PendingIntent.getBroadcast(
            ctx,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = System.currentTimeMillis() + delaySeconds.coerceAtLeast(1) * 1000L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }.onFailure {
            runCatching { am.set(AlarmManager.RTC_WAKEUP, triggerAt, pending) }
        }
    }
}
