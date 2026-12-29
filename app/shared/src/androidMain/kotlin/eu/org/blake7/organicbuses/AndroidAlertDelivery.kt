package eu.org.blake7.organicbuses

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import eu.org.blake7.organicbuses.core.DEFAULT_LIVE_PROXY_URL
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

const val ALERT_DELIVERY_PREFS = "organic_buses_alert_delivery"
private const val ALERT_JOB_ID = 9301

actual fun platformHasNotificationSettings(): Boolean = true

fun applyAndroidAlertDeliverySettings(context: Context, mode: String, ntfyTopic: String) {
    val prefs = context.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
    val previousEndpoint = prefs.getString("unifiedpush_endpoint", null)
    prefs.edit()
        .putString("mode", mode)
        .putString("ntfy_topic", ntfyTopic.trim())
        .apply()
    if (mode == "unifiedpush") {
        registerUnifiedPushWithDistributor(context)
        syncUnifiedPushRegistration(context)
    } else {
        runCatching { UnifiedPush.unregister(context) }
        if (!previousEndpoint.isNullOrBlank()) unregisterUnifiedPushFromServer(context, previousEndpoint)
        prefs.edit()
            .remove("unifiedpush_endpoint")
            .remove("unifiedpush_pubkey")
            .remove("unifiedpush_auth")
            .apply()
    }
    syncAndroidAlertJob(context)
}

actual fun platformUpdateAlertDeliveryConfig(
    proxyBaseUrl: String,
    alertsUrl: String?,
    favoriteRouteIds: Set<String>,
    favoriteStopIds: Set<String>,
) {
    val ctx = alertDeliveryContext ?: return
    ctx.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("push_server_url", proxyBaseUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL })
        .putString("alerts_url", alertsUrl.orEmpty())
        .putString("favorite_routes", favoriteRouteIds.joinToString("\n"))
        .putString("favorite_stops", favoriteStopIds.joinToString("\n"))
        .apply()
    syncAndroidAlertJob(ctx)
    syncUnifiedPushRegistration(ctx)
}

private var alertDeliveryContext: Context? = null

fun initAndroidAlertDelivery(context: Context) {
    alertDeliveryContext = context.applicationContext
    val prefs = context.applicationContext.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
    if (prefs.getString("mode", "off") == "unifiedpush") {
        registerUnifiedPushWithDistributor(context.applicationContext)
        syncUnifiedPushRegistration(context.applicationContext)
    }
    syncAndroidAlertJob(context.applicationContext)
}

private fun registerUnifiedPushWithDistributor(context: Context) {
    runCatching {
        UnifiedPush.tryUseCurrentOrDefaultDistributor(context) { success ->
            if (success) {
                UnifiedPush.register(context, messageForDistributor = "Organic Buses alerts")
            }
        }
    }
}

private fun syncUnifiedPushRegistration(context: Context) {
    val prefs = context.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
    if (prefs.getString("mode", "off") != "unifiedpush") return
    val endpoint = prefs.getString("unifiedpush_endpoint", null)?.takeIf { it.isNotBlank() } ?: return
    val pubKey = prefs.getString("unifiedpush_pubkey", null)?.takeIf { it.isNotBlank() } ?: return
    val auth = prefs.getString("unifiedpush_auth", null)?.takeIf { it.isNotBlank() } ?: return
    val server = prefs.getString("push_server_url", null)?.trim()?.ifBlank { null } ?: DEFAULT_LIVE_PROXY_URL
    val payload = JSONObject()
        .put("endpoint", endpoint)
        .put("pubKey", pubKey)
        .put("auth", auth)
        .put("alertsUrl", prefs.getString("alerts_url", "").orEmpty())
        .put("routeIds", JSONArray(prefs.getString("favorite_routes", "").orEmpty().split('\n').filter { it.isNotBlank() }))
        .put("stopIds", JSONArray(prefs.getString("favorite_stops", "").orEmpty().split('\n').filter { it.isNotBlank() }))
    Thread {
        runCatching { postJson("${server.trimEnd('/')}/push/register", payload.toString()) }
            .onFailure { android.util.Log.e("AlertDelivery", "unifiedpush register failed", it) }
    }.start()
}

private fun unregisterUnifiedPushFromServer(context: Context, endpoint: String) {
    val prefs = context.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
    val server = prefs.getString("push_server_url", null)?.trim()?.ifBlank { null } ?: DEFAULT_LIVE_PROXY_URL
    val payload = JSONObject().put("endpoint", endpoint).toString()
    Thread {
        runCatching { postJson("${server.trimEnd('/')}/push/unregister", payload) }
            .onFailure { android.util.Log.e("AlertDelivery", "unifiedpush unregister failed", it) }
    }.start()
}

private fun postJson(url: String, body: String): Int {
    val conn = (URL(url).openConnection() as HttpURLConnection)
    return try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toByteArray()) }
        conn.responseCode
    } finally {
        conn.disconnect()
    }
}

private fun syncAndroidAlertJob(context: Context) {
    val prefs = context.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
    val mode = prefs.getString("mode", "off") ?: "off"
    val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
    if (mode == "off" || mode == "unifiedpush") {
        scheduler.cancel(ALERT_JOB_ID)
        return
    }
    val job = JobInfo.Builder(ALERT_JOB_ID, ComponentName(context, AlertDeliveryJobService::class.java))
        .setPeriodic(15 * 60 * 1000L)
        .setPersisted(true)
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        .build()
    scheduler.schedule(job)
}

class AlertDeliveryJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val context = applicationContext
        TripAlertNotifier.init(context)
        Thread {
            try {
                val prefs = context.getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE)
                when (prefs.getString("mode", "off")) {
                    "background" -> pollAlerts(context, prefs)
                    "ntfy" -> pollNtfy(context, prefs)
                }
            } catch (t: Throwable) {
                android.util.Log.e("AlertDelivery", "poll failed", t)
            } finally {
                jobFinished(params, false)
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    private fun pollAlerts(context: Context, prefs: android.content.SharedPreferences) {
        val url = prefs.getString("alerts_url", null)?.takeIf { it.isNotBlank() } ?: return
        val routes = prefs.getString("favorite_routes", "").orEmpty().split('\n').filter { it.isNotBlank() }.toSet()
        val stops = prefs.getString("favorite_stops", "").orEmpty().split('\n').filter { it.isNotBlank() }.toSet()
        if (routes.isEmpty() && stops.isEmpty()) return
        val text = fetchText(url) ?: return
        val array = JSONArray(text)
        val seen = prefs.getStringSet("notified", emptySet())?.toMutableSet() ?: mutableSetOf()
        for (i in 0 until array.length()) {
            val alert = array.optJSONObject(i) ?: continue
            val id = alert.optString("id").ifBlank {
                alert.optString("header") + "|" + alert.optString("description")
            }
            if (id in seen) continue
            val alertRoutes = alert.optJSONArray("routeIds")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.toSet()
            }.orEmpty()
            val alertStops = alert.optJSONArray("stopIds")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.toSet()
            }.orEmpty()
            if (alertRoutes.none { it in routes } && alertStops.none { it in stops }) continue
            seen += id
            val header = alert.optString("header").ifBlank { "Service alert" }
            val description = alert.optString("description")
            TripAlertNotifier.notify(header, description.ifBlank { "A service alert affects your favourite route or stop." })
        }
        prefs.edit().putStringSet("notified", seen).apply()
    }

    private fun pollNtfy(context: Context, prefs: android.content.SharedPreferences) {
        val topic = prefs.getString("ntfy_topic", null)?.trim().orEmpty()
        if (topic.isEmpty()) return
        val since = prefs.getString("ntfy_since", "0") ?: "0"
        val base = if (topic.startsWith("http")) topic.trimEnd('/') else "https://ntfy.sh/$topic"
        val text = fetchText("$base/json?poll=1&since=$since") ?: return
        val seen = prefs.getStringSet("ntfy_seen", emptySet())?.toMutableSet() ?: mutableSetOf()
        var newest = since
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
            val time = obj.optString("time")
            if (time.isNotBlank()) newest = maxOf(newest, time)
            if (obj.optString("event") != "message") continue
            val id = obj.optString("id").ifBlank { time }
            if (id in seen) continue
            seen += id
            val title = obj.optString("title").ifBlank { "Organic Buses" }
            val message = obj.optString("message")
            if (message.isNotBlank()) TripAlertNotifier.notify(title, message)
        }
        prefs.edit().putStringSet("ntfy_seen", seen).putString("ntfy_since", newest).apply()
    }

    private fun fetchText(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection)
        return try {
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}


class UnifiedPushServiceImpl : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        val editor = getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE).edit()
            .putString("unifiedpush_endpoint", endpoint.url)
        endpoint.pubKeySet?.let {
            editor.putString("unifiedpush_pubkey", it.pubKey)
            editor.putString("unifiedpush_auth", it.auth)
        }
        editor.apply()
        syncUnifiedPushRegistration(applicationContext)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        val text = String(message.content).trim()
        if (text.isEmpty()) return
        val title = runCatching {
            val obj = JSONObject(text)
            obj.optString("title").ifBlank { "Organic Buses" }
        }.getOrDefault("Organic Buses")
        val body = runCatching {
            val obj = JSONObject(text)
            obj.optString("message").ifBlank { obj.optString("body") }
        }.getOrDefault(text)
        TripAlertNotifier.notify(title, body.ifBlank { text })
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE).edit()
            .putString("unifiedpush_error", reason.toString()).apply()
    }

    override fun onUnregistered(instance: String) {
        getSharedPreferences(ALERT_DELIVERY_PREFS, Context.MODE_PRIVATE).edit()
            .remove("unifiedpush_endpoint")
            .remove("unifiedpush_pubkey")
            .remove("unifiedpush_auth")
            .apply()
    }
}
