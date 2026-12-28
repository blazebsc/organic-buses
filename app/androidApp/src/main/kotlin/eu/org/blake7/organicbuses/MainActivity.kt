package eu.org.blake7.organicbuses

import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import eu.org.blake7.organicbuses.core.DEFAULT_LIVE_PROXY_URL
import eu.org.blake7.organicbuses.core.LatLon
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TripAlertNotifier.init(applicationContext)
        initAndroidShare(applicationContext)
        initAndroidDeepLink(intent?.dataString)

        setContent {
            val context = LocalContext.current
            val prefs = remember { context.getSharedPreferences("organic_buses", Context.MODE_PRIVATE) }
            var favorites by remember {
                mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet())
            }
            val location = rememberCurrentLocation()
            var regionId by remember { mutableStateOf(prefs.getString("region", null)) }
            var proxyEnabled by remember { mutableStateOf(prefs.getBoolean("proxy_enabled", false)) }
            val storedProxy = prefs.getString("proxy_url", null)
            val initialProxyUrl = if (storedProxy.isNullOrBlank() || storedProxy.contains("workers.dev")) {
                prefs.edit().putString("proxy_url", DEFAULT_LIVE_PROXY_URL).apply()
                DEFAULT_LIVE_PROXY_URL
            } else storedProxy
            var proxyUrl by remember { mutableStateOf(initialProxyUrl) }
            val initialRegionKeys = remember {
                prefs.all.mapNotNull { (k, v) ->
                    if (k.startsWith("key_") && v is String && v.isNotBlank()) k.removePrefix("key_") to v else null
                }.toMap()
            }
            App(
                userLocation = location,
                initialFavorites = favorites,
                onFavoritesChanged = { newFav ->
                    favorites = newFav
                    prefs.edit().putStringSet("favorites", newFav).apply()
                },
                initialRegionId = regionId,
                onRegionChanged = { id ->
                    regionId = id
                    prefs.edit().putString("region", id).apply()
                },
                initialProxyEnabled = proxyEnabled,
                initialProxyUrl = proxyUrl,
                initialRegionKeys = initialRegionKeys,
                onRegionKeyChanged = { id, key ->
                    if (key.isBlank()) prefs.edit().remove("key_$id").apply()
                    else prefs.edit().putString("key_$id", key).apply()
                },
                onProxyChanged = { en, url ->
                    proxyEnabled = en
                    proxyUrl = url
                    prefs.edit().putBoolean("proxy_enabled", en).putString("proxy_url", url).apply()
                },
                cacheDir = cacheDir.absolutePath,
                onOpenOm = { routeId ->
                    startActivity(
                        android.content.Intent(this, OmMapActivity::class.java).putExtra("routeId", routeId),
                    )
                },
            )
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.dataString != null) {
            initAndroidDeepLink(intent.dataString)
            recreate()
        }
    }
}

@Composable
private fun rememberCurrentLocation(): LatLon? {
    val context = LocalContext.current
    var location by remember { mutableStateOf<LatLon?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        val permissions = ArrayList<String>()
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (permissions.isNotEmpty()) permissionLauncher.launch(permissions.toTypedArray())
    }

    LaunchedEffect(Unit) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        while (true) {
            val best = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            ).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (best != null) location = LatLon(best.latitude, best.longitude)
            delay(10_000)
        }
    }
    return location
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
