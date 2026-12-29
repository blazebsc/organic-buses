package eu.org.blake7.organicbuses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import eu.org.blake7.organicbuses.core.DEFAULT_LIVE_PROXY_URL
import eu.org.blake7.organicbuses.core.LatLon
import kotlinx.browser.document
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skiko.wasm.onWasmReady
import org.maplibre.compose.browser.installMaplibreCompose
import kotlin.coroutines.resume

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val webGlBlocked: Boolean = runCatching { js("Boolean(window.__obWebGLBlocked)") as Boolean }.getOrDefault(false)
    if (webGlBlocked) return
    // Keeps the side-effect import that registers IANA time zones with js-joda in production DCE.
    @Suppress("UNUSED_VARIABLE") val keepJsJodaTimeZone = jsJodaTz
    runCatching {
        val register: dynamic = js("(function() { if ('serviceWorker' in navigator) { window.addEventListener('load', function() { navigator.serviceWorker.register('sw.js').catch(function() {}); }); } })")
        register()
    }
    runCatching {
        val capture: dynamic = js("(function() { window.addEventListener('beforeinstallprompt', function(e) { e.preventDefault(); window.__obInstallPrompt = e; }); })")
        capture()
    }
    onWasmReady {
        document.getElementById("loading")?.remove()
        document.body?.style?.setProperty("touch-action", "none")
        installMaplibreCompose()
        ComposeViewport(document.body!!) {
            WebApp()
        }
    }
}

private val localStorage: dynamic = js("window.localStorage")

private fun prefsGet(key: String): String? =
    runCatching { localStorage.getItem(key) as? String }.getOrNull()

private fun prefsSet(key: String, value: String?) {
    runCatching {
        if (value == null) localStorage.removeItem(key) else localStorage.setItem(key, value)
    }
}

private fun loadRegionKeys(): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    runCatching {
        val count = localStorage.length as Int
        for (i in 0 until count) {
            val key = localStorage.key(i) as? String ?: continue
            if (key.startsWith("ob_key_")) {
                val value = localStorage.getItem(key) as? String
                if (!value.isNullOrBlank()) out[key.removePrefix("ob_key_")] = value
            }
        }
    }
    return out
}

private suspend fun browserLocation(): LatLon? = suspendCancellableCoroutine { cont ->
    try {
        val geo: dynamic = js("window.navigator.geolocation")
        if (geo == null) {
            if (cont.isActive) cont.resume(null)
            return@suspendCancellableCoroutine
        }
        val success: (dynamic) -> Unit = { pos ->
            if (cont.isActive) {
                val lat = (pos.coords.latitude as Number).toDouble()
                val lon = (pos.coords.longitude as Number).toDouble()
                cont.resume(LatLon(lat, lon))
            }
        }
        val failure: (dynamic) -> Unit = { _ ->
            if (cont.isActive) cont.resume(null)
        }
        val options: dynamic = js("({ enableHighAccuracy: false, timeout: 8000, maximumAge: 300000 })")
        geo.getCurrentPosition(success, failure, options)
    } catch (t: Throwable) {
        if (cont.isActive) cont.resume(null)
    }
}

private fun installBrowserHeading(onChange: (Float) -> Unit) {
    try {
        val install: dynamic = js("""(function(cb) {
            function handler(e) {
                var h = null;
                if (typeof e.webkitCompassHeading === 'number' && !isNaN(e.webkitCompassHeading)) h = e.webkitCompassHeading;
                else if (typeof e.alpha === 'number' && !isNaN(e.alpha)) h = (360 - e.alpha) % 360;
                if (h !== null) cb(h);
            }
            if (window.DeviceOrientationEvent) {
                window.addEventListener('deviceorientationabsolute', handler, true);
                window.addEventListener('deviceorientation', handler, true);
            }
        })""")
        val callback: (dynamic) -> Unit = { value -> onChange((value as Number).toFloat()) }
        install(callback)
    } catch (t: Throwable) {
    }
}

@Composable
private fun WebApp() {
    var location by remember { mutableStateOf<LatLon?>(null) }
    var heading by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        location = browserLocation()
        installBrowserHeading { heading = it }
    }
    val initialFavorites = remember {
        prefsGet("ob_favorites")?.split("\n")?.filter { it.isNotBlank() }?.toSet().orEmpty()
    }
    val initialRegionKeys = remember { loadRegionKeys() }
    val storedProxyUrl = remember { prefsGet("ob_proxy_url") }
    val initialProxyUrl = if (storedProxyUrl.isNullOrBlank() || storedProxyUrl.contains("workers.dev")) {
        DEFAULT_LIVE_PROXY_URL
    } else storedProxyUrl
    App(
        userLocation = location,
        userHeading = heading,
        initialFavorites = initialFavorites,
        onFavoritesChanged = { prefsSet("ob_favorites", it.joinToString("\n")) },
        initialRegionId = remember { prefsGet("ob_region") },
        onRegionChanged = { prefsSet("ob_region", it) },
        initialProxyEnabled = remember { prefsGet("ob_proxy_enabled") == "true" },
        initialProxyUrl = remember { initialProxyUrl },
        onProxyChanged = { enabled, url ->
            prefsSet("ob_proxy_enabled", if (enabled) "true" else "false")
            prefsSet("ob_proxy_url", url)
        },
        initialRegionKeys = initialRegionKeys,
        onRegionKeyChanged = { id, key ->
            if (key.isBlank()) prefsSet("ob_key_$id", null) else prefsSet("ob_key_$id", key)
        },
        cacheDir = "web",
    )
}
