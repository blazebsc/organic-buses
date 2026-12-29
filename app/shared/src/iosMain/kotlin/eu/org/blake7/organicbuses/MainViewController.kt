package eu.org.blake7.organicbuses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import eu.org.blake7.organicbuses.core.DEFAULT_LIVE_PROXY_URL
import eu.org.blake7.organicbuses.core.LatLon
import platform.Foundation.NSUserDefaults

private const val REGION_KEYS_KEY = "region_keys"
private const val KEY_SEPARATOR = "\u001F"

/** Holds persisted iOS preferences and the latest CoreLocation fix for the shared Compose UI. */
class IosHostState {
    private val defaults = NSUserDefaults.standardUserDefaults
    var location by mutableStateOf<LatLon?>(null)
    var heading by mutableStateOf<Float?>(null)
    var favorites by mutableStateOf(loadFavorites(defaults))
    var regionId by mutableStateOf(defaults.stringForKey("region"))
    var proxyEnabled by mutableStateOf(defaults.boolForKey("proxy_enabled"))
    var proxyUrl by mutableStateOf(loadProxyUrl(defaults))
    var regionKeys by mutableStateOf(loadRegionKeys(defaults))

    fun updateLocation(latitude: Double, longitude: Double) {
        location = LatLon(latitude, longitude)
    }

    fun updateHeading(degrees: Double) {
        if (degrees.isFinite() && degrees >= 0.0) heading = (degrees % 360.0).toFloat()
    }

    fun saveFavorites(value: Set<String>) {
        favorites = value
        defaults.setObject(value.joinToString("\n"), "favorites")
    }

    fun saveRegion(value: String?) {
        regionId = value
        if (value == null) defaults.removeObjectForKey("region") else defaults.setObject(value, "region")
    }

    fun saveProxy(enabled: Boolean, url: String) {
        proxyEnabled = enabled
        proxyUrl = url
        defaults.setBool(enabled, "proxy_enabled")
        defaults.setObject(url, "proxy_url")
    }

    fun saveRegionKey(id: String, key: String) {
        val updated = if (key.isBlank()) regionKeys - id else regionKeys + (id to key)
        regionKeys = updated
        val encoded = updated.entries.joinToString("\n") { it.key + KEY_SEPARATOR + it.value }
        defaults.setObject(encoded, REGION_KEYS_KEY)
    }
}

private fun loadFavorites(defaults: NSUserDefaults): Set<String> =
    defaults.stringForKey("favorites")
        ?.split("\n")
        ?.filter { it.isNotBlank() }
        ?.toSet()
        ?: emptySet()

private fun loadProxyUrl(defaults: NSUserDefaults): String {
    val stored = defaults.stringForKey("proxy_url")
    return if (stored.isNullOrBlank() || stored.contains("workers.dev")) DEFAULT_LIVE_PROXY_URL else stored
}

private fun loadRegionKeys(defaults: NSUserDefaults): Map<String, String> {
    val raw = defaults.stringForKey(REGION_KEYS_KEY) ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    for (line in raw.split("\n")) {
        val idx = line.indexOf(KEY_SEPARATOR)
        if (idx > 0 && idx < line.length - 1) {
            out[line.substring(0, idx)] = line.substring(idx + 1)
        }
    }
    return out
}

fun MainViewController(host: IosHostState) = ComposeUIViewController {
    App(
        userLocation = host.location,
        userHeading = host.heading,
        initialFavorites = host.favorites,
        onFavoritesChanged = { host.saveFavorites(it) },
        initialRegionId = host.regionId,
        onRegionChanged = { host.saveRegion(it) },
        initialProxyEnabled = host.proxyEnabled,
        initialProxyUrl = host.proxyUrl,
        onProxyChanged = { enabled, url -> host.saveProxy(enabled, url) },
        initialRegionKeys = host.regionKeys,
        onRegionKeyChanged = { id, key -> host.saveRegionKey(id, key) },
    )
}

fun MainViewController() = MainViewController(IosHostState())
