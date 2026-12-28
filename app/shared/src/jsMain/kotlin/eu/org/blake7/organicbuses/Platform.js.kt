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

actual fun platformHasOrganicMaps(): Boolean = false
