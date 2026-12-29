package eu.org.blake7.organicbuses

import web.navigator.navigator

class JsPlatform: Platform {
    private val userAgent = navigator.userAgent
    private val browserList = listOf("Chrome", "Firefox", "Safari", "Edge")

    override val name: String = userAgent.findAnyOf(browserList, ignoreCase = true)
            ?.let { (startIndex) -> userAgent.substring(startIndex).substringBefore(" ") }
            ?: "Unknown"
}

actual fun getPlatform(): Platform = JsPlatform()

actual fun platformPrepareTripAlerts() {
    runCatching {
        val request: dynamic = js("(function() { if (window.Notification && Notification.permission === 'default') Notification.requestPermission(); })")
        request()
    }
}

actual fun platformNotifyTripAlert(title: String, message: String) {
    runCatching {
        val make: dynamic = js("(function(t, m) { if (window.Notification && Notification.permission === 'granted') return new Notification(t, { body: m }); })")
        make(title, message)
    }
}

actual fun platformLoadNotifiedAlertKeys(): List<String> = runCatching {
    val store: dynamic = js("window.localStorage")
    (store.getItem("ob_notified_alert_keys") as? String)
        ?.split("\n")
        ?.filter { it.isNotBlank() }
        .orEmpty()
}.getOrDefault(emptyList())

actual fun platformSaveNotifiedAlertKeys(keys: List<String>) {
    runCatching {
        val store: dynamic = js("window.localStorage")
        store.setItem("ob_notified_alert_keys", keys.joinToString("\n"))
    }
}

actual fun platformInstallAvailable(): Boolean =
    runCatching {
        val prompt: dynamic = js("window.__obInstallPrompt")
        prompt != null
    }.getOrDefault(false)

actual fun platformPromptInstall(): Boolean {
    if (!platformInstallAvailable()) return false
    return runCatching {
        val prompt: dynamic = js("window.__obInstallPrompt")
        prompt.prompt()
        js("delete window.__obInstallPrompt")
        true
    }.getOrDefault(false)
}

actual fun platformReadDeepLink(): InitialDeepLink? = runCatching {
    parseDeepLinkUrl(js("window.location.href") as? String)
}.getOrNull()

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
    tripToken: String?,
) {
    runCatching {
        val params: dynamic = js("new URLSearchParams()")
        if (regionId != null) params.set("region", regionId)
        if (routeId != null) params.set("route", routeId)
        if (stopId != null) params.set("stop", stopId)
        if (destinationId != null) params.set("dest", destinationId)
        if (tripToken != null) params.set("trip", tripToken)
        val query = params.toString() as String
        val path = js("window.location.pathname") as String
        val hash = js("window.location.hash") as String
        val next = path + (if (query.isNotEmpty()) "?" + query else "") + hash
        val history: dynamic = js("window.history")
        history.replaceState(null, "", next)
    }
}

actual fun platformShareTrip(title: String, text: String, url: String): Boolean = runCatching {
    val share: dynamic = js("(function(t, x, u) { if (navigator.share) { navigator.share({ title: t, text: x, url: u }).catch(function() {}); return true; } if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(u).catch(function() {}); return true; } try { var a = document.createElement('textarea'); a.value = u; a.style.position = 'fixed'; a.style.opacity = '0'; document.body.appendChild(a); a.select(); var ok = document.execCommand('copy'); document.body.removeChild(a); return ok; } catch (e) { return false; } })")
    (share(title, text, url) as? Boolean) ?: false
}.getOrDefault(false)

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) {
    runCatching {
        platformPrepareTripAlerts()
        val schedule: dynamic = js("(function(ms, t, m) { if (window.__obAlertTimer) clearTimeout(window.__obAlertTimer); window.__obAlertTimer = setTimeout(function() { if (window.Notification && Notification.permission === 'granted') new Notification(t, { body: m }); }, ms); })")
        schedule(delaySeconds.coerceAtLeast(1) * 1000, title, message)
    }
}

actual fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>) = Unit

actual fun platformLanguageTag(): String? = runCatching { js("window.navigator.language") as? String }.getOrNull()

actual fun platformUpdateTripLiveActivity(title: String, detail: String, destination: String, endsAtEpoch: Long, active: Boolean) = Unit

actual fun platformHasNotificationSettings(): Boolean = false

actual fun platformUpdateAlertDeliveryConfig(proxyBaseUrl: String, alertsUrl: String?, favoriteRouteIds: Set<String>, favoriteStopIds: Set<String>) = Unit
