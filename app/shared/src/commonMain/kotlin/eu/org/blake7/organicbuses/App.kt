@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package eu.org.blake7.organicbuses

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subway
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.org.blake7.organicbuses.core.BikeShareApi
import eu.org.blake7.organicbuses.core.BikeStation
import eu.org.blake7.organicbuses.core.CrowdingApi
import eu.org.blake7.organicbuses.core.CrowdingSummary
import eu.org.blake7.organicbuses.core.DEFAULT_LIVE_PROXY_URL
import eu.org.blake7.organicbuses.core.FareInfo
import eu.org.blake7.organicbuses.core.HORIZONS_STATIC_GTFS_URL
import eu.org.blake7.organicbuses.core.DepartureOption
import eu.org.blake7.organicbuses.core.Direction
import eu.org.blake7.organicbuses.core.GtfsLoader
import eu.org.blake7.organicbuses.core.HorizonsApi
import eu.org.blake7.organicbuses.core.Journey
import eu.org.blake7.organicbuses.core.LatLon
import eu.org.blake7.organicbuses.core.LiveProxyApi
import eu.org.blake7.organicbuses.core.NzRegions
import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.ServiceAlert
import eu.org.blake7.organicbuses.core.Shape
import eu.org.blake7.organicbuses.core.Stop
import eu.org.blake7.organicbuses.core.TransitRegion
import eu.org.blake7.organicbuses.core.TrItinerary
import eu.org.blake7.organicbuses.core.TransitousApi
import eu.org.blake7.organicbuses.core.Trip
import eu.org.blake7.organicbuses.core.Vehicle
import eu.org.blake7.organicbuses.core.departuresByStop
import eu.org.blake7.organicbuses.core.fareSummary
import eu.org.blake7.organicbuses.core.filterToOtagoNetwork
import eu.org.blake7.organicbuses.core.formatTimeOfDay
import eu.org.blake7.organicbuses.core.haversineMeters
import eu.org.blake7.organicbuses.core.isOtagoCity
import eu.org.blake7.organicbuses.core.nearbyRouteRows
import eu.org.blake7.organicbuses.core.planJourneys
import eu.org.blake7.organicbuses.core.proxyRegionKey
import eu.org.blake7.organicbuses.core.publicLiveRegionKey
import eu.org.blake7.organicbuses.core.routeModeLabel
import eu.org.blake7.organicbuses.core.stopIds
import eu.org.blake7.organicbuses.core.stopsNear
import eu.org.blake7.organicbuses.core.timeToSeconds
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.convertToColor
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

private val DarkStyleUrl = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"
private val LightStyleUrl = "https://tiles.openfreemap.org/styles/liberty"
private val FallbackLocation = LatLon(-40.3554, 175.6113)
private val PanelBg = Color(0xF210141A)
internal val AppGreen = Color(0xFF1B8A4B)
internal val Muted = Color(0xFFAAB4BE)
private val DividerColor = Color(0xFF1D2630)
private const val NEARBY_ROUTE_RADIUS = 2600.0

private fun parseColor(hex: String): Color = Color(hex.removePrefix("#").toLong(16) or 0xFF000000L)

internal fun brightColor(hex: String): Color {
    val c = parseColor(hex)
    fun f(x: Float) = (x + (1f - x) * 0.45f).coerceIn(0f, 1f)
    return Color(f(c.red), f(c.green), f(c.blue), 1f)
}

private fun hexOf(c: Color): String {
    fun h(x: Float): String = (x * 255f).roundToInt().coerceIn(0, 255).toString(16).padStart(2, '0')
    return "#" + h(c.red) + h(c.green) + h(c.blue)
}

private fun crowdColor(level: Int): Color = when (level) {
    1 -> Color(0xFF35C46B)
    2 -> Color(0xFFFFC107)
    3 -> Color(0xFFEF5350)
    else -> Muted
}

internal fun readableText(bg: Color): Color {
    val lum = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
    return if (lum > 0.62f) Color(0xFF0B0F14) else Color.White
}

@Composable
private fun appSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Color(0xFF1B8A4B),
    uncheckedThumbColor = Color(0xFFAAB4BE),
    uncheckedTrackColor = Color(0xFF2A3540),
    uncheckedBorderColor = Color(0xFF2A3540),
)

private data class InactiveRoute(val route: Route, val nearestStop: Stop?, val meters: Double)
private data class NearbyBike(val station: BikeStation, val meters: Double)
private data class RouteNear(val stop: Stop?, val meters: Double)

private fun nearestRouteStop(
    route: Route,
    stopsById: Map<String, Stop>,
    stopIds: Collection<String>?,
    lat: Double,
    lon: Double,
): RouteNear? {
    var bestStop: Stop? = null
    var bestDist = Double.MAX_VALUE
    for (sid in stopIds ?: route.stopIds()) {
        val st = stopsById[sid] ?: continue
        val d = haversineMeters(lat, lon, st.lat, st.lon)
        if (d < bestDist) {
            bestDist = d
            bestStop = st
        }
    }
    if (bestStop != null) return RouteNear(bestStop, bestDist)
    val e = route.extent ?: return null
    val nearLat = lat.coerceIn(e.minLat, e.maxLat)
    val nearLon = lon.coerceIn(e.minLon, e.maxLon)
    return RouteNear(null, haversineMeters(lat, lon, nearLat, nearLon))
}

private fun insideBounds(lat: Double, lon: Double, bounds: DoubleArray): Boolean =
    lat in (bounds[0] - 0.03)..(bounds[1] + 0.03) && lon in (bounds[2] - 0.03)..(bounds[3] + 0.03)

private fun zoneOf(id: String): TimeZone = runCatching { TimeZone.of(id) }.getOrDefault(TimeZone.currentSystemDefault())

private fun nowSecondsOfDay(zone: TimeZone = TimeZone.currentSystemDefault()): Int {
    val t = Clock.System.now().toLocalDateTime(zone).time
    return t.hour * 3600 + t.minute * 60 + t.second
}

private fun normalizeProxyUrl(url: String): String {
    val trimmed = url.trim()
    return if (trimmed.isBlank() || trimmed.contains("workers.dev")) DEFAULT_LIVE_PROXY_URL else trimmed
}

private fun minsText(mins: Int): String = if (mins <= 0) "now" else "$mins"

private fun formatDistance(m: Double): String =
    if (m < 1000) "${(((m / 10).roundToInt()) * 10).coerceAtLeast(10)} m"
    else "${((m / 100).roundToInt() / 10.0)} km"

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> "${((bytes * 10 / 1_048_576L) / 10.0)} MB"
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun walkMinutes(m: Double): Int = (m / 78.0).toInt().coerceAtLeast(1)

@Composable
private fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(DividerColor))
}

private fun Modifier.swipeDownToCollapse(onCollapse: () -> Unit): Modifier = pointerInput(Unit) {
    var total = 0f
    detectVerticalDragGestures(
        onDragStart = { total = 0f },
        onVerticalDrag = { change, dragAmount ->
            total += dragAmount
            if (total > 60f) {
                change.consume()
                onCollapse()
                total = -1_000_000f
            }
        },
    )
}

@Composable
fun App(
    userLocation: LatLon? = null,
    userHeading: Float? = null,
    initialFavorites: Set<String> = emptySet(),
    onFavoritesChanged: (Set<String>) -> Unit = {},
    initialRegionId: String? = null,
    onRegionChanged: (String) -> Unit = {},
    initialProxyEnabled: Boolean = false,
    initialProxyUrl: String = DEFAULT_LIVE_PROXY_URL,
    onProxyChanged: (Boolean, String) -> Unit = { _, _ -> },
    initialRegionKeys: Map<String, String> = emptyMap(),
    onRegionKeyChanged: (String, String) -> Unit = { _, _ -> },
    cacheDir: String? = null,
    onOpenNotificationSettings: () -> Unit = {},
) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF35C46B),
            background = Color(0xFF0B0F14),
            surface = Color(0xFF10141A),
            onBackground = Color.White,
            onSurface = Color.White,
        ),
    ) {
        CompositionLocalProvider(LocalAppStrings provides remember { appStringsFor(platformLanguageTag()) }) {
        val strings = LocalAppStrings.current
        val horizons = remember { HorizonsApi() }
        val gtfsLoader = remember { GtfsLoader() }
        val transitous = remember { TransitousApi() }
        val bikeShare = remember { BikeShareApi() }
        val offlineMapCache = remember { OfflineMapCache() }
        val uiScope = rememberCoroutineScope()
        val deepLink = remember { platformReadDeepLink() }
        val linkedRegion = deepLink?.regionId?.takeIf { it.isNotBlank() }
        val deepLinkJourney = remember { deepLink?.tripToken?.let { decodeSharedTrip(it) } }
        val sharedLinkDestinationId = remember {
            if (deepLinkJourney != null) deepLink?.destinationId?.takeIf { it.isNotBlank() } else null
        }
        val migratedInitialRegion = when {
            linkedRegion != null -> linkedRegion
            initialRegionId == "newzealand-otago" -> null
            else -> initialRegionId
        }
        var regions by remember { mutableStateOf(NzRegions.builtin) }
        var worldCatalogLoaded by remember { mutableStateOf(false) }
        var regionId by remember { mutableStateOf(migratedInitialRegion ?: NzRegions.HORIZONS_ID) }
        var regionAutoPicked by remember { mutableStateOf(migratedInitialRegion != null) }
        var regionPickerOpen by remember { mutableStateOf(false) }
        var useLocation by remember { mutableStateOf(true) }
        var trItineraries by remember { mutableStateOf<List<TrItinerary>>(emptyList()) }
        var trLoading by remember { mutableStateOf(false) }
        var journeyTimeOffsetMin by remember { mutableStateOf(0) }
        var journeyArriveBy by remember { mutableStateOf(false) }
        var bikeNetworkName by remember { mutableStateOf<String?>(null) }
        var bikeStations by remember { mutableStateOf<List<BikeStation>>(emptyList()) }
        var crowdingByRoute by remember { mutableStateOf<Map<String, CrowdingSummary>>(emptyMap()) }
        var crowdingRefresh by remember { mutableStateOf(0) }
        var offlineMapStatus by remember { mutableStateOf<OfflineMapStatus?>(null) }
        var proxyEnabled by remember { mutableStateOf(initialProxyEnabled) }
        var recenterKey by remember { mutableStateOf(0) }
        var sheetCollapsed by remember { mutableStateOf(false) }
        var proxyUrl by remember { mutableStateOf(normalizeProxyUrl(initialProxyUrl)) }
        var regionKeys by remember { mutableStateOf(initialRegionKeys) }
        var regionCentre by remember { mutableStateOf<LatLon?>(null) }
        var regionBounds by remember { mutableStateOf<DoubleArray?>(null) }
        var horizonsRouteStops by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
        var regionFitZoom by remember { mutableStateOf(12.0) }
        var routes by remember { mutableStateOf<List<Route>>(emptyList()) }
        var routeFares by remember { mutableStateOf<Map<String, FareInfo>>(emptyMap()) }
        var stops by remember { mutableStateOf<List<Stop>>(emptyList()) }
        var trips by remember { mutableStateOf<List<Trip>>(emptyList()) }
        var vehicles by remember { mutableStateOf<List<Vehicle>>(emptyList()) }
        var alerts by remember { mutableStateOf<List<ServiceAlert>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }
        var regionTimezone by remember { mutableStateOf("Pacific/Auckland") }
        var nowSecs by remember { mutableStateOf(nowSecondsOfDay()) }
        var dark by remember { mutableStateOf(true) }
        var favorites by remember { mutableStateOf(initialFavorites) }
        var activeGoSession by remember { mutableStateOf<GoSession?>(null) }
        var loadedRegionId by remember { mutableStateOf<String?>(null) }
        val shapeCache = remember { mutableStateMapOf<String, Shape>() }

        var selectedRouteId by remember { mutableStateOf<String?>(null) }
        var selectedDirectionIdx by remember { mutableStateOf(0) }
        var selectedStopId by remember { mutableStateOf<String?>(null) }
        var destinationStopId by remember { mutableStateOf<String?>(null) }
        var originStopId by remember { mutableStateOf<String?>(null) }
        var pendingRouteId by remember { mutableStateOf(deepLink?.routeId) }
        var pendingStopId by remember { mutableStateOf(deepLink?.stopId) }
        var pendingDestinationId by remember { mutableStateOf(deepLink?.destinationId) }
        var sharedTrip by remember { mutableStateOf(deepLinkJourney) }
        var sharedTripToken by remember { mutableStateOf(if (deepLinkJourney != null) deepLink?.tripToken else null) }
        var searchOpen by remember { mutableStateOf(false) }
        var showAlerts by remember { mutableStateOf(false) }
        var webInstallAvailable by remember { mutableStateOf(false) }
        var panelHeightPx by remember { mutableStateOf(0) }

        LaunchedEffect(Unit) {
            while (true) {
                val available = platformInstallAvailable()
                if (available != webInstallAvailable) webInstallAvailable = available
                delay(1500)
            }
        }

        LaunchedEffect(selectedRouteId, selectedStopId, destinationStopId) {
            sheetCollapsed = false
        }

        LaunchedEffect(destinationStopId) {
            if (destinationStopId == null) {
                journeyTimeOffsetMin = 0
                journeyArriveBy = false
            }
        }

        val user = userLocation ?: FallbackLocation
        val currentRegion = regions.firstOrNull { it.id == regionId } ?: NzRegions.builtin.first()
        val currentLiveVehicleUrl = currentRegion.liveVehicleUrl
        val currentLiveTripUrl = currentRegion.liveTripUrl
        val currentLiveAlertsUrl = currentRegion.liveAlertsUrl
        val currentKeyVehicleUrl = currentRegion.keyLiveVehicleUrl
        val currentKeyTripUrl = currentRegion.keyLiveTripUrl
        val currentApiKey = regionKeys[regionId].orEmpty()
        val regionTimeZone = remember(regionTimezone) { zoneOf(regionTimezone) }

        BackHandler(
            enabled = activeGoSession != null || showAlerts || searchOpen || regionPickerOpen ||
                selectedStopId != null || destinationStopId != null || selectedRouteId != null,
        ) {
            when {
                activeGoSession != null -> activeGoSession = null
                showAlerts -> showAlerts = false
                searchOpen -> searchOpen = false
                regionPickerOpen -> regionPickerOpen = false
                selectedStopId != null -> selectedStopId = null
                destinationStopId != null -> destinationStopId = null
                selectedRouteId != null -> selectedRouteId = null
            }
        }

        LaunchedEffect(Unit) {
            val nz = NzRegions.load()
            regions = nz
            val world = NzRegions.loadWorld(cacheDir = cacheDir)
            regions = nz + world
            worldCatalogLoaded = true
        }

        LaunchedEffect(user.lat, user.lon, regions, regionAutoPicked, worldCatalogLoaded) {
            if (!regionAutoPicked && worldCatalogLoaded) {
                regionAutoPicked = true
                val nearest = NzRegions.nearest(user.lat, user.lon, regions)
                if (nearest != null && nearest.id != regionId) {
                    regionId = nearest.id
                    onRegionChanged(nearest.id)
                }
            }
        }

        LaunchedEffect(regionId, regions.size) {
            val foundRegion = regions.firstOrNull { it.id == regionId }
            if (foundRegion == null && regionId.startsWith("mdb-") && !worldCatalogLoaded) return@LaunchedEffect
            if (loadedRegionId == regionId) return@LaunchedEffect
            loadedRegionId = regionId
            val region = foundRegion ?: NzRegions.builtin.first()
            routes = emptyList()
            routeFares = emptyMap()
            offlineMapStatus = null
            stops = emptyList()
            trips = emptyList()
            vehicles = emptyList()
            alerts = emptyList()
            shapeCache.clear()
            selectedRouteId = null
            selectedStopId = null
            destinationStopId = null
            originStopId = null
            activeGoSession = null
            showAlerts = false
            journeyTimeOffsetMin = 0
            journeyArriveBy = false
            selectedDirectionIdx = 0
            loading = true
            error = null
            regionCentre = null
            regionBounds = null
            regionTimezone = "Pacific/Auckland"
            if (region.id == NzRegions.HORIZONS_ID) {
                runCatching {
                    val s = horizons.stops()
                    val t = horizons.trips()
                    val r = horizons.routes().sortedBy { it.shortName.padStart(4, '0') }
                    stops = s
                    trips = t
                    routes = r
                }.onFailure { error = it.message ?: strings.couldNotReachHorizons }
            } else {
                runCatching {
                    val cacheKey = if (isOtagoCity(region.id)) "newzealand-otago-feed" else region.id
                    val loaded = gtfsLoader.load(region.source, cacheDir = cacheDir, cacheKey = cacheKey)
                    val data = if (region.id == NzRegions.DUNEDIN_ID) loaded.filterToOtagoNetwork(queenstown = false)
                        else if (region.id == NzRegions.QUEENSTOWN_ID) loaded.filterToOtagoNetwork(queenstown = true)
                        else loaded
                    regionTimezone = data.timezone.ifBlank { if (region.country == "New Zealand") "Pacific/Auckland" else "UTC" }
                    shapeCache.putAll(data.shapes)
                    stops = data.stops
                    trips = data.trips
                    routes = data.routes
                    routeFares = data.routeFares
                    if (data.stops.isNotEmpty()) {
                        var minLat = Double.MAX_VALUE
                        var maxLat = -Double.MAX_VALUE
                        var minLon = Double.MAX_VALUE
                        var maxLon = -Double.MAX_VALUE
                        for (s in data.stops) {
                            if (s.lat < minLat) minLat = s.lat
                            if (s.lat > maxLat) maxLat = s.lat
                            if (s.lon < minLon) minLon = s.lon
                            if (s.lon > maxLon) maxLon = s.lon
                        }
                        regionBounds = doubleArrayOf(minLat, maxLat, minLon, maxLon)
                        regionCentre = LatLon((minLat + maxLat) / 2, (minLon + maxLon) / 2)
                        val span = max(maxLon - minLon, (maxLat - minLat) * 1.6).coerceAtLeast(0.002)
                        regionFitZoom = (ln(360.0 / span) / ln(2.0) - 0.6).coerceIn(7.5, 14.0)
                    }
                    if (data.trips.isEmpty()) error = strings.noServicesToday(region.shortName)
                }.onFailure { error = it.message ?: strings.couldNotLoad(region.name) }
            }
            loading = false
        }

        LaunchedEffect(routes, stops, loading, pendingRouteId, pendingStopId, pendingDestinationId) {
            if (loading) return@LaunchedEffect
            pendingRouteId?.let { id ->
                val route = routes.firstOrNull { it.id == id || it.shortName.equals(id, true) }
                if (route != null) {
                    selectedRouteId = route.id
                    selectedDirectionIdx = 0
                    selectedStopId = null
                    destinationStopId = null
                }
                pendingRouteId = null
            }
            pendingStopId?.let { id ->
                if (stops.any { it.id == id }) {
                    selectedStopId = id
                    selectedRouteId = null
                    destinationStopId = null
                }
                pendingStopId = null
            }
            pendingDestinationId?.let { id ->
                val stop = stops.firstOrNull { it.id == id || it.name.equals(id, true) }
                if (stop != null) {
                    destinationStopId = stop.id
                    selectedRouteId = null
                    selectedStopId = null
                }
                pendingDestinationId = null
            }
        }

        val alertPushServerUrl = proxyUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL }
        LaunchedEffect(currentLiveAlertsUrl, favorites, alertPushServerUrl) {
            platformUpdateAlertDeliveryConfig(
                alertPushServerUrl,
                currentLiveAlertsUrl,
                routeFavoriteIds(favorites),
                stopFavoriteIds(favorites),
            )
        }

        LaunchedEffect(regionId, selectedRouteId, selectedStopId, destinationStopId, sharedTripToken) {
            platformUpdateUrlState(regionId, selectedRouteId, selectedStopId, destinationStopId, sharedTripToken)
        }

        LaunchedEffect(regionId) {
            horizonsRouteStops = emptyMap()
            if (regionId != NzRegions.HORIZONS_ID) return@LaunchedEffect
            runCatching {
                gtfsLoader.loadRouteStops(HORIZONS_STATIC_GTFS_URL, cacheDir = cacheDir, cacheKey = "horizons-route-stops")
            }.onSuccess { horizonsRouteStops = it }
        }

        LaunchedEffect(
            regionId, routes.size, proxyEnabled, proxyUrl, currentLiveVehicleUrl, currentLiveTripUrl,
            currentKeyVehicleUrl, currentKeyTripUrl, currentApiKey, regionTimezone,
        ) {
            if (routes.isEmpty()) return@LaunchedEffect
            val publicKey = publicLiveRegionKey(regionId)
            val proxyKey = proxyRegionKey(regionId)
            val useProxy = regionId != NzRegions.HORIZONS_ID && proxyEnabled && proxyKey != null && proxyUrl.isNotBlank()
            val hasWorldLive = !currentLiveVehicleUrl.isNullOrBlank()
            val hasKeyLive = !currentKeyVehicleUrl.isNullOrBlank() && currentApiKey.isNotBlank()
            if (regionId != NzRegions.HORIZONS_ID && publicKey == null && !useProxy && !hasWorldLive && !hasKeyLive) {
                vehicles = emptyList()
                return@LaunchedEffect
            }
            val proxyApi = if (useProxy) LiveProxyApi(proxyUrl.trim()) else null
            val publicApi = if (publicKey != null || hasWorldLive || hasKeyLive) {
                LiveProxyApi(proxyUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL })
            } else null
            while (true) {
                runCatching {
                    when {
                        regionId == NzRegions.HORIZONS_ID -> coroutineScope {
                            routes.map { r ->
                                async { runCatching { horizons.vehicles(r.id) }.getOrDefault(emptyList()) }
                            }.awaitAll().flatten()
                        }
                        hasWorldLive -> publicApi!!.gtfsrt(currentLiveVehicleUrl!!, currentLiveTripUrl, regionTimezone)
                        hasKeyLive -> publicApi!!.gtfsrt(
                            currentKeyVehicleUrl!!, currentKeyTripUrl, regionTimezone,
                            currentApiKey, currentRegion.keyParam, currentRegion.keyIn,
                        )
                        publicKey != null -> publicApi!!.vehicles(publicKey)
                        else -> proxyApi!!.vehicles(proxyKey!!)
                    }
                }.onSuccess { vehicles = it }
                delay(15_000)
            }
        }

        LaunchedEffect(regionTimezone) {
            while (true) {
                nowSecs = nowSecondsOfDay(regionTimeZone)
                delay(15_000)
            }
        }

        LaunchedEffect(regionId, currentLiveAlertsUrl) {
            alerts = emptyList()
            val url = currentLiveAlertsUrl ?: return@LaunchedEffect
            val api = LiveProxyApi(proxyUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL })
            while (true) {
                runCatching { api.alerts(url) }.onSuccess { alerts = it }
                delay(60_000)
            }
        }

        LaunchedEffect(regionId, routes.size, crowdingRefresh, proxyUrl) {
            crowdingByRoute = emptyMap()
            if (routes.isEmpty()) return@LaunchedEffect
            val api = CrowdingApi(proxyUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL })
            val ids = routes.take(40).map { it.id }
            while (true) {
                runCatching { api.routes(ids) }.onSuccess { crowdingByRoute = it }
                delay(60_000)
            }
        }

        LaunchedEffect(selectedRouteId, regionId) {
            if (regionId != NzRegions.HORIZONS_ID) return@LaunchedEffect
            val route = routes.firstOrNull { it.id == selectedRouteId } ?: return@LaunchedEffect
            val ids = route.directions.flatMap { it.shapes }.distinct().filter { it !in shapeCache }
            for (id in ids) {
                runCatching { horizons.shape(id) }.getOrNull()?.let { shapeCache[id] = it }
            }
        }

        val routesById = remember(routes) { routes.associateBy { it.id } }
        val stopsById = remember(stops) { stops.associateBy { it.id } }
        val favoriteRouteIds = remember(favorites) { routeFavoriteIds(favorites) }
        val favoriteStopIds = remember(favorites) { stopFavoriteIds(favorites) }
        val pinnedRoutes = remember(routes, favoriteRouteIds) { routes.filter { it.id in favoriteRouteIds } }
        val pinnedStops = remember(stops, favoriteStopIds) { stops.filter { it.id in favoriteStopIds } }
        val tripsById = remember(trips) { trips.associateBy { it.id } }
        val rLat = currentRegion.centerLat
        val rLon = currentRegion.centerLon
        val remoteCenter: LatLon? = if (rLat != null && rLon != null) LatLon(rLat, rLon) else regionCentre
        val remoteZoom = if (rLat != null) 11.5 else regionFitZoom

        val deviceLoc = userLocation
        val insideRegion = deviceLoc != null && regionBounds?.let { rb ->
            deviceLoc.lat in rb[0]..rb[1] && deviceLoc.lon in rb[2]..rb[3]
        } ?: false
        val useUser = useLocation && deviceLoc != null && (regionId == NzRegions.HORIZONS_ID || insideRegion)
        val reference: LatLon = when {
            useUser -> deviceLoc!!
            regionId == NzRegions.HORIZONS_ID -> FallbackLocation
            remoteCenter != null -> remoteCenter
            else -> FallbackLocation
        }
        val referenceLabel = when {
            useUser -> LocalAppStrings.current.nearYou
            regionId == NzRegions.HORIZONS_ID -> strings.nearCityCentre
            else -> LocalAppStrings.current.near(currentRegion.shortName)
        }
        LaunchedEffect(regionId, reference.lat, reference.lon) {
            bikeNetworkName = null
            bikeStations = emptyList()
            val network = runCatching {
                withTimeoutOrNull(10_000) { bikeShare.networkNear(reference.lat, reference.lon) }
            }.getOrNull() ?: return@LaunchedEffect
            bikeNetworkName = network.name
            while (true) {
                val stations = runCatching {
                    withTimeoutOrNull(10_000) { bikeShare.stations(network.id) }
                }.getOrNull()
                if (!stations.isNullOrEmpty()) bikeStations = stations
                delay(60_000)
            }
        }
        val nearby = remember(stops, reference.lat, reference.lon, regionId) {
            stopsNear(stops, reference.lat, reference.lon, NEARBY_ROUTE_RADIUS, 300, 3)
        }
        val nearbyDists = remember(nearby) { nearby.associate { it.stop.id to it.meters } }
        val nearbyBikes = remember(bikeStations, reference.lat, reference.lon) {
            bikeStations.mapNotNull { st ->
                val d = haversineMeters(reference.lat, reference.lon, st.latitude, st.longitude)
                if (d <= 4_500.0) NearbyBike(st, d) else null
            }.sortedBy { it.meters }.take(40)
        }
        val selectedRoute = selectedRouteId?.let { routesById[it] }
        val selectedDirection: Direction? = selectedRoute?.let { r ->
            r.directions.getOrNull(selectedDirectionIdx) ?: r.directions.firstOrNull()
        }
        val selectedStop = selectedStopId?.let { stopsById[it] }
        val destinationStop = destinationStopId?.let { stopsById[it] }
        val originStop = originStopId?.let { stopsById[it] }
        val shareTrip: (UiJourney) -> Unit = { journey ->
            val destinationName = destinationStop?.name.orEmpty()
                .ifBlank { journey.legs.lastOrNull()?.toName.orEmpty() }
            val url = buildTripShareUrl(
                regionId = regionId,
                destinationId = destinationStopId
                    ?: destinationStop?.id
                    ?: destinationStop?.name?.takeIf { it.isNotBlank() }
                    ?: journey.legs.lastOrNull()?.toName?.takeIf { it.isNotBlank() },
                journey = journey,
            )
            val title = strings.tripTitle(destinationName)
            platformShareTrip(title, tripShareSummary(journey, destinationName, strings), url)
        }

        val watchedStopIds: Set<String> = remember(nearby, selectedRoute?.id, selectedDirection?.id, selectedStopId, destinationStopId) {
            val ids = HashSet<String>()
            nearby.forEach { ids.add(it.stop.id) }
            selectedStopId?.let { ids.add(it) }
            val r = selectedRoute
            if (r != null) {
                val dir = selectedDirection
                (dir?.stops?.map { it.id } ?: r.stopIds()).forEach { ids.add(it) }
            }
            ids
        }
        val routesByShortName = remember(routes) { routes.groupBy { it.shortName }.mapValues { it.value.first() } }
        val otagoCity = isOtagoCity(regionId)
        val vehiclesInRegion = remember(vehicles, regionBounds, otagoCity) {
            val bounds = regionBounds
            if (otagoCity && bounds != null) {
                vehicles.filter { insideBounds(it.location.lat, it.location.lon, bounds) }
            } else vehicles
        }
        val normalizedVehicles = remember(vehiclesInRegion, routesById, tripsById, routesByShortName) {
            vehiclesInRegion.map { v ->
                if (v.routeId in routesById) v
                else {
                    val resolved = tripsById[v.tripId]?.routeId?.takeIf { it in routesById }
                        ?: v.routeId.takeIf { it.isNotBlank() }?.let { routesByShortName[it]?.id }
                    if (resolved != null && resolved != v.routeId) v.copy(routeId = resolved) else v
                }
            }
        }
        val activeVehicles = remember(normalizedVehicles, nowSecs) { normalizedVehicles.filter { isActiveVehicle(it) } }
        val departures = remember(trips, routesById, activeVehicles, nowSecs, watchedStopIds) {
            departuresByStop(trips, routesById, activeVehicles, nowSecs, stopFilter = watchedStopIds)
        }
        val nearbyRows = remember(nearby, departures) { nearbyRouteRows(nearby, departures) }
        val widgetSnapshot = remember(
            currentRegion.shortName, currentRegion.name, referenceLabel, nearbyRows, favoriteRouteIds,
        ) {
            buildWidgetSnapshot(
                regionName = currentRegion.shortName.ifBlank { currentRegion.name },
                referenceLabel = referenceLabel,
                rows = nearbyRows,
                favoriteRouteIds = favoriteRouteIds,
                strings = strings,
            )
        }
        LaunchedEffect(widgetSnapshot, loading) {
            if (!loading) {
                platformUpdateWidgetSnapshot(widgetSnapshot.title, widgetSnapshot.subtitle, widgetSnapshot.lines)
            }
        }
        val stopDeps: List<DepartureOption> = selectedStopId?.let { departures[it] }.orEmpty()

        val journeys: List<Journey> = remember(
            destinationStopId, originStopId, trips, routes, normalizedVehicles, nowSecs, nearby,
        ) {
            val dest = destinationStopId
            if (dest == null) emptyList()
            else {
                val origins = originStopId?.let { listOf(it) } ?: nearby.take(4).map { it.stop.id }
                planJourneys(origins, dest, trips, routesById, normalizedVehicles, nowSecs)
            }
        }

        LaunchedEffect(
            destinationStopId, originStopId, regionId, reference.lat, reference.lon, originStop?.lat, originStop?.lon,
            journeyTimeOffsetMin, journeyArriveBy,
        ) {
            val dest = destinationStop
            trItineraries = emptyList()
            trLoading = false
            if (dest == null || regionId == NzRegions.HORIZONS_ID) return@LaunchedEffect
            trLoading = true
            val timeIso = nowIsoUtc(journeyTimeOffsetMin)
            val fromLat = originStop?.lat ?: reference.lat
            val fromLon = originStop?.lon ?: reference.lon
            runCatching {
                transitous.plan(
                    fromLat, fromLon, dest.lat, dest.lon, timeIso,
                    arriveBy = journeyArriveBy,
                )
            }.onSuccess { trItineraries = it }
            trLoading = false
        }
        val customJourneyTime = journeyTimeOffsetMin != 0 || journeyArriveBy
        val uiJourneys: List<UiJourney> = remember(
            trItineraries, journeys, routesById, stopsById, regionTimeZone, customJourneyTime,
        ) {
            when {
                trItineraries.isNotEmpty() -> trItineraries.map { trToUi(it, regionTimeZone) }
                customJourneyTime -> emptyList()
                else -> journeys.map { localToUi(it, routesById, stopsById) }
            }
        }

        val markerVehicles: List<Pair<Vehicle, Route?>> = remember(activeVehicles, routesById, selectedRouteId, regionBounds) {
            val r = selectedRoute
            if (r != null) {
                activeVehicles.filter { v -> v.routeId == r.id }
                    .mapNotNull { v -> routesById[v.routeId]?.let { v to it } }
            } else {
                val bounds = regionBounds
                activeVehicles.mapNotNull { v ->
                    val route = routesById[v.routeId]
                    when {
                        route != null -> v to route
                        bounds == null || insideBounds(v.location.lat, v.location.lon, bounds) -> v to null
                        else -> null
                    }
                }
            }
        }

        val activeAlerts = remember(alerts, nowSecs) {
            val now = epochSecondsNow()
            alerts.filter { a -> (a.start == 0L || a.start <= now) && (a.end == 0L || a.end >= now) }
        }
        val notifiedFavoriteAlerts = remember {
            LinkedHashSet<String>().apply { addAll(platformLoadNotifiedAlertKeys()) }
        }
        LaunchedEffect(activeAlerts, favoriteRouteIds, favoriteStopIds, routes, stops) {
            if (activeAlerts.isEmpty()) return@LaunchedEffect
            if (favoriteRouteIds.isEmpty() && favoriteStopIds.isEmpty()) return@LaunchedEffect
            if (routes.isEmpty() && stops.isEmpty()) return@LaunchedEffect
            val notifications = favoriteAlertNotifications(
                alerts = activeAlerts,
                routes = routes,
                favoriteRouteIds = favoriteRouteIds,
                alreadyNotified = notifiedFavoriteAlerts,
                stops = stops,
                favoriteStopIds = favoriteStopIds,
                strings = strings,
            )
            if (notifications.isEmpty()) return@LaunchedEffect
            for (notification in notifications) {
                platformNotifyTripAlert(notification.title, notification.message)
            }
            val merged = mergeNotifiedAlertKeys(
                existing = notifiedFavoriteAlerts.toList(),
                newKeys = notifications.map { it.key },
            )
            notifiedFavoriteAlerts.clear()
            notifiedFavoriteAlerts.addAll(merged)
            platformSaveNotifiedAlertKeys(merged)
        }

        val liveAvailable = currentRegion.live ||
            (currentRegion.keyLiveVehicleUrl != null && currentApiKey.isNotBlank()) ||
            publicLiveRegionKey(regionId) != null ||
            (proxyRegionKey(regionId) != null && proxyEnabled)

        val activeRouteIds = remember(nearbyRows) { nearbyRows.map { it.route.id }.toSet() }
        val liveRouteIds = remember(activeVehicles) { activeVehicles.map { it.routeId }.toSet() }
        val useStaticHorizonsStops = regionId == NzRegions.HORIZONS_ID && horizonsRouteStops.isNotEmpty()
        val inactiveLines: List<InactiveRoute> = remember(
            routes, activeRouteIds, liveRouteIds, reference.lat, reference.lon, stopsById,
            horizonsRouteStops, useStaticHorizonsStops,
        ) {
            routes.mapNotNull { r ->
                if (r.id in activeRouteIds || r.id in liveRouteIds) return@mapNotNull null
                val ids: Collection<String>? = if (useStaticHorizonsStops) {
                    horizonsRouteStops[r.id] ?: return@mapNotNull null
                } else null
                val near = nearestRouteStop(r, stopsById, ids, reference.lat, reference.lon) ?: return@mapNotNull null
                if (near.meters > NEARBY_ROUTE_RADIUS) return@mapNotNull null
                InactiveRoute(r, near.stop, near.meters)
            }.sortedWith(compareBy({ it.meters }, { it.route.shortName.lowercase() }, { it.route.id }))
        }

        val stopColorHex: Map<String, String> = remember(routes, horizonsRouteStops, regionId) {
            val m = HashMap<String, String>()
            for (r in routes) {
                val hex = hexOf(brightColor(r.color))
                val ids: Collection<String> = if (regionId == NzRegions.HORIZONS_ID) {
                    horizonsRouteStops[r.id] ?: r.stopIds()
                } else r.stopIds()
                for (sid in ids) if (sid !in m) m[sid] = hex
            }
            m
        }

        val styleUrl = if (dark) DarkStyleUrl else LightStyleUrl

        val mapState = rememberMapState(
            baseStyle = BaseStyle.Uri(styleUrl),
            initialCameraPosition = CameraPosition(
                center = Position(longitude = user.lon, latitude = user.lat),
                zoom = 13.5,
            ),
        ) {
            // user location dot (only when device location is really being used)
            if (useUser && deviceLoc != null) {
                key("user-dot") {
                    val src = rememberGeoJsonSource(
                        GeoJsonData.Features(
                            Feature(geometry = Point(Position(longitude = deviceLoc.lon, latitude = deviceLoc.lat)), properties = null),
                        ),
                    )
                    CircleLayer(
                        id = "user-dot",
                        source = src,
                        color = const(Color(0xFF2E7DFF)),
                        radius = const(7.dp),
                        strokeWidth = const(3.dp),
                        strokeColor = const(Color.White),
                    )
                }
            }

            key("all-stops") {
                val featureList = remember(stops, stopColorHex) {
                    stops.map { st ->
                        val hex = stopColorHex[st.id] ?: "#9E9E9E"
                        Feature(
                            geometry = Point(Position(longitude = st.lon, latitude = st.lat)),
                            properties = buildJsonObject { put("color", JsonPrimitive(hex)) },
                        )
                    }
                }
                val allSource = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(featureList)))
                CircleLayer(
                    id = "all-stops",
                    source = allSource,
                    color = feature["color"].convertToColor(),
                    radius = const(4.dp),
                    opacity = const(0.95f),
                    strokeWidth = const(1.dp),
                    strokeColor = const(Color(0xCC000000)),
                )
            }

            if (selectedRoute != null) {
                val color = brightColor(selectedRoute.color)
                val shapeIds = (selectedDirection?.shapes ?: selectedRoute.directions.flatMap { it.shapes }).distinct()
                shapeIds.forEach { sid ->
                    val shape = shapeCache[sid] ?: return@forEach
                    key("line-$sid") {
                        if (shape.points.size >= 2) {
                            val lineSource = rememberGeoJsonSource(
                                GeoJsonData.Features(
                                    Feature(
                                        geometry = LineString(shape.points.map { Position(longitude = it.lon, latitude = it.lat) }),
                                        properties = null,
                                    ),
                                ),
                            )
                            LineLayer(
                                id = "route-line-$sid",
                                source = lineSource,
                                color = const(color),
                                width = const(6.dp),
                                opacity = const(0.95f),
                                cap = const(LineCap.Round),
                                join = const(LineJoin.Round),
                            )
                        }
                    }
                }
                key("route-stops") {
                    val stopIds = selectedDirection?.stops?.map { it.id } ?: selectedRoute.stopIds()
                    val pts = stopIds.mapNotNull { stopsById[it] }
                    val stopSource = rememberGeoJsonSource(
                        GeoJsonData.Features(
                            FeatureCollection(pts.map {
                                Feature(geometry = Point(Position(longitude = it.lon, latitude = it.lat)), properties = null)
                            }),
                        ),
                    )
                    CircleLayer(
                        id = "route-stops",
                        source = stopSource,
                        color = const(color),
                        radius = const(6.dp),
                        strokeWidth = const(2.dp),
                        strokeColor = const(Color.White),
                    )
                }
            }

            selectedStop?.let { s ->
                key("selected-stop") {
                    val src = rememberGeoJsonSource(
                        GeoJsonData.Features(
                            Feature(geometry = Point(Position(longitude = s.lon, latitude = s.lat)), properties = null),
                        ),
                    )
                    CircleLayer(
                        id = "selected-stop",
                        source = src,
                        color = const(Color(0x00000000)),
                        radius = const(12.dp),
                        strokeWidth = const(3.dp),
                        strokeColor = const(Color(0xFFFFC107)),
                    )
                }
            }
        }

        // camera behaviour
        LaunchedEffect(selectedRouteId, selectedStopId, styleUrl, regionId, regionCentre, regionBounds, useLocation, userLocation, recenterKey) {
            val stop = selectedStop
            val route = selectedRoute
            when {
                stop != null -> mapState.setCameraPosition(
                    CameraPosition(center = Position(longitude = stop.lon, latitude = stop.lat), zoom = 15.5),
                )
                route != null -> {
                    val e = route.extent
                    if (e != null) {
                        val span = max(e.maxLon - e.minLon, (e.maxLat - e.minLat) * 1.6).coerceAtLeast(0.002)
                        val zoom = (ln(360.0 / span) / ln(2.0) - 0.6).coerceIn(9.0, 14.5)
                        mapState.setCameraPosition(
                            CameraPosition(
                                center = Position(longitude = (e.minLon + e.maxLon) / 2, latitude = (e.minLat + e.maxLat) / 2),
                                zoom = zoom,
                            ),
                        )
                    }
                }
                else -> {
                    val zoom = if (useUser || regionId == NzRegions.HORIZONS_ID) 13.8 else remoteZoom
                    mapState.setCameraPosition(
                        CameraPosition(center = Position(longitude = reference.lon, latitude = reference.lat), zoom = zoom),
                    )
                }
            }
        }

        val interactions = MapInteractions {
            callbacks {
                click {
                    onEvent { event ->
                        val pos = event.position ?: return@onEvent ClickResult.Pass
                        val candidates: List<Stop> = if (selectedRoute != null) {
                            val dir = selectedDirection
                            (dir?.stops?.map { it.id } ?: selectedRoute.stopIds()).mapNotNull { stopsById[it] }
                        } else stops
                        val hit = candidates
                            .map { s -> haversineMeters(pos.latitude, pos.longitude, s.lat, s.lon) to s }
                            .filter { it.first <= 45.0 }
                            .minByOrNull { it.first }
                        if (hit != null) {
                            selectedStopId = hit.second.id
                            ClickResult.Consume
                        } else ClickResult.Pass
                    }
                }
            }
        }

        val density = LocalDensity.current
        val bottomInset = if (sheetCollapsed) 0.dp else with(density) { panelHeightPx.toDp() }

        LaunchedEffect(regionId, regionBounds, regionFitZoom, styleUrl) {
            val bounds = regionBounds ?: return@LaunchedEffect
            offlineMapStatus = null
            val maxZoom = minOf(14.0, maxOf(11.0, regionFitZoom + 1.0))
            val minZoom = maxOf(7.0, maxZoom - 3.0)
            offlineMapCache.prepareRegion(
                regionId = regionId,
                styleUrl = styleUrl,
                bounds = OfflineMapBounds(
                    south = bounds[0],
                    north = bounds[1],
                    west = bounds[2],
                    east = bounds[3],
                ),
                pixelRatio = density.density,
                minZoom = minZoom,
                maxZoom = maxZoom,
                onStatus = { offlineMapStatus = it },
            )
        }

        Box(Modifier.fillMaxSize().background(Color(0xFF0B0F14))) {
            MaplibreMap(
                state = mapState,
                modifier = Modifier.fillMaxSize(),
                viewportInsets = PaddingValues(bottom = bottomInset),
                interactions = interactions,
            ) {
            }

            // soft top scrim so the map chrome stays readable
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(150.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xB30B0F14), Color(0x000B0F14)))),
            )

            // live bus symbols projected onto the map
            val viewport = mapState.viewport
            if (viewport != null) {
                val mapWidthDp = viewport.size.width.value
                val mapHeightDp = viewport.size.height.value
                markerVehicles.forEach { (v, route) ->
                    key(v.id) {
                        val pos = mapState.screenLocationFromPosition(
                            Position(longitude = v.location.lon, latitude = v.location.lat),
                        )
                        if (pos != null && pos.x.value in -30f..(mapWidthDp + 30f) && pos.y.value in -30f..(mapHeightDp + 30f)) {
                            Box(
                                Modifier.offset {
                                    val half = with(density) { 14.dp.toPx() }
                                    IntOffset(
                                        (with(density) { pos.x.toPx() } - half).roundToInt(),
                                        (with(density) { pos.y.toPx() } - half).roundToInt(),
                                    )
                                },
                            ) {
                                BusMarker(
                                    route = route,
                                    timeSecs = v.time,
                                    onClick = if (route != null) {
                                        {
                                            selectedRouteId = route.id
                                            selectedDirectionIdx = route.directions
                                                .indexOfFirst { it.id == tripsById[v.tripId]?.directionId }
                                                .coerceAtLeast(0)
                                            selectedStopId = null
                                            destinationStopId = null
                                        }
                                    } else null,
                                )
                            }
                        }
                    }
                }
                nearbyBikes.take(24).forEach { bike ->
                    key("bike-" + bike.station.id) {
                        val pos = mapState.screenLocationFromPosition(
                            Position(longitude = bike.station.longitude, latitude = bike.station.latitude),
                        )
                        if (pos != null && pos.x.value in -30f..(mapWidthDp + 30f) && pos.y.value in -30f..(mapHeightDp + 30f)) {
                            val free = bike.station.freeBikes
                            Box(
                                Modifier.offset {
                                    val half = with(density) { 12.dp.toPx() }
                                    IntOffset(
                                        (with(density) { pos.x.toPx() } - half).roundToInt(),
                                        (with(density) { pos.y.toPx() } - half).roundToInt(),
                                    )
                                },
                            ) {
                                Box(
                                    Modifier.size(24.dp).background(Color(0xE60D2230), CircleShape)
                                        .border(1.5.dp, if (free > 0) Color(0xFF7FD4FF) else Color(0xFF667788), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        free.toString(),
                                        color = if (free > 0) Color(0xFF9CD8FF) else Color(0xFF9FB0BF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // top chrome over the map
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(color = Color(0xCC0B0F14), shape = RoundedCornerShape(50)) {
                    val cr = regions.firstOrNull { it.id == regionId }
                    Row(
                        Modifier.clickable { regionPickerOpen = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.DirectionsBus, contentDescription = null, tint = Color(0xFF35C46B), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Organic Buses", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text((cr?.shortName ?: LocalAppStrings.current.region) + " ▾", color = Color(0xFF9FB0BF), fontSize = 10.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xCC0B0F14), shape = RoundedCornerShape(50)) {
                        IconButton(onClick = { dark = !dark }) {
                            Icon(Icons.Filled.Layers, contentDescription = LocalAppStrings.current.mapStyle, tint = Color.White)
                        }
                    }
                    if (platformHasNotificationSettings()) {
                        Surface(color = Color(0xCC0B0F14), shape = RoundedCornerShape(50)) {
                            Box(
                                Modifier.clickable { onOpenNotificationSettings() }.padding(horizontal = 11.dp, vertical = 10.dp),
                            ) {
                                Text(LocalAppStrings.current.alertsButton, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                    if (webInstallAvailable) {
                        Surface(color = Color(0xFF1B8A4B), shape = RoundedCornerShape(50)) {
                            Box(
                                Modifier.clickable {
                                    platformPromptInstall()
                                    webInstallAvailable = false
                                }.padding(horizontal = 11.dp, vertical = 10.dp),
                            ) {
                                Text(LocalAppStrings.current.install, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // map controls
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottomInset + 12.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(shape = RoundedCornerShape(22.dp), color = Color(0xCC0B0F14)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(44.dp).clickable {
                                val cam = mapState.cameraPosition
                                mapState.setCameraPosition(cam.copy(zoom = (cam.zoom + 1.0).coerceAtMost(19.0)))
                            },
                            contentAlignment = Alignment.Center,
                        ) { Text("+", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                        Box(Modifier.width(22.dp).height(1.dp).background(Color(0x2EFFFFFF)))
                        Box(
                            Modifier.size(44.dp).clickable {
                                val cam = mapState.cameraPosition
                                mapState.setCameraPosition(cam.copy(zoom = (cam.zoom - 1.0).coerceAtLeast(3.0)))
                            },
                            contentAlignment = Alignment.Center,
                        ) { Text("−", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                MapControlButton(onClick = { recenterKey++ }) {
                    Icon(Icons.Filled.MyLocation, contentDescription = LocalAppStrings.current.recenterMap, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            // bottom panel, docked to the bottom of the map
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { panelHeightPx = it.height }) {
            when {
                selectedStop != null -> StopDetailPanel(
                    stop = selectedStop,
                    departures = stopDeps,
                    favorite = stopFavoriteKey(selectedStop.id) in favorites,
                    onToggleFavorite = {
                        val key = stopFavoriteKey(selectedStop.id)
                        val adding = key !in favorites
                        favorites = toggleFavorite(favorites, key)
                        onFavoritesChanged(favorites)
                        if (adding) platformPrepareTripAlerts()
                    },
                    collapsed = sheetCollapsed,
                    onCollapsedChange = { sheetCollapsed = it },
                    onBack = { selectedStopId = null },
                    onRoute = { r ->
                        selectedRouteId = r.id
                        selectedDirectionIdx = 0
                        selectedStopId = null
                        destinationStopId = null
                    },
                )
                selectedRoute != null -> {
                    val route = selectedRoute
                    val dirId = selectedDirection?.id
                    val liveCount = activeVehicles.count { v -> v.routeId == route.id }
                    RouteDetailPanel(
                        route = route,
                        directionIdx = selectedDirectionIdx.coerceIn(0, max(0, route.directions.size - 1)),
                        collapsed = sheetCollapsed,
                        onCollapsedChange = { sheetCollapsed = it },
                        liveCount = liveCount,
                        departures = departures.values.flatten().filter { it.route.id == route.id },
                        stopsById = stopsById,
                        alerts = activeAlerts.filter { alert -> route.id in alert.routeIds || route.shortName in alert.routeIds },
                        onOpenAlerts = { showAlerts = true },
                        fare = routeFares[route.id],
                        crowding = crowdingByRoute[route.id],
                        onReportCrowding = { level ->
                            uiScope.launch {
                                runCatching {
                                    CrowdingApi(proxyUrl.trim().ifBlank { DEFAULT_LIVE_PROXY_URL }).report(route.id, level)
                                }
                                crowdingRefresh++
                            }
                        },
                        favorite = route.id in favorites,
                        onToggleFavorite = {
                            val adding = route.id !in favorites
                            favorites = toggleFavorite(favorites, route.id)
                            onFavoritesChanged(favorites)
                            if (adding) platformPrepareTripAlerts()
                        },
                        onDirection = { selectedDirectionIdx = it },
                        onStop = { selectedStopId = it },
                        onBack = {
                            selectedRouteId = null
                            selectedStopId = null
                        },
                    )
                }
                destinationStop != null -> JourneyPanel(
                    destination = destinationStop,
                    originName = originStop?.name,
                    journeys = uiJourneys,
                    nowSecs = nowSecs,
                    collapsed = sheetCollapsed,
                    onCollapsedChange = { sheetCollapsed = it },
                    loading = trLoading,
                    onBack = {
                        destinationStopId = null
                        sharedTrip = null
                        sharedTripToken = null
                    },
                    initialJourney = sharedTrip.takeIf {
                        destinationStopId == sharedLinkDestinationId ||
                            (sharedLinkDestinationId != null && destinationStop.name == sharedLinkDestinationId)
                    },
                    onShare = { journey -> shareTrip(journey) },
                    customTime = customJourneyTime,
                    timeOptionsEnabled = regionId != NzRegions.HORIZONS_ID,
                    timeOffsetMin = journeyTimeOffsetMin,
                    arriveBy = journeyArriveBy,
                    onTimeChange = { offset, arrive ->
                        journeyTimeOffsetMin = offset
                        journeyArriveBy = arrive
                    },
                    onStart = { j ->
                        val nowEpoch = epochSecondsNow()
                        val nowDay = nowSecondsOfDay(regionTimeZone)
                        platformPrepareTripAlerts()
                        activeGoSession = startGoSession(j, nowEpoch, nowDay)
                    },
                    onOpen = { j ->
                        val match = j.localRouteId?.let { routesById[it] } ?: run {
                            val rs = j.legs.firstOrNull { it.mode != "WALK" }?.routeShortName
                            if (rs.isNullOrBlank()) null else routes.firstOrNull { it.shortName.equals(rs, true) }
                        }
                        destinationStopId = null
                        if (match != null) {
                            selectedRouteId = match.id
                            selectedDirectionIdx = 0
                        }
                    },
                )
                else -> HomePanel(
                    rows = nearbyRows,
                    inactiveRoutes = inactiveLines,
                    alerts = activeAlerts,
                    onOpenAlerts = { showAlerts = true },
                    keyedLiveUrl = currentKeyVehicleUrl,
                    hasApiKey = currentApiKey.isNotBlank(),
                    keyInfo = currentRegion.keyInfo.orEmpty(),
                    onSaveApiKey = { key ->
                        val trimmed = key.trim()
                        regionKeys = regionKeys + (regionId to trimmed)
                        onRegionKeyChanged(regionId, trimmed)
                    },
                    stopsById = stopsById,
                    collapsed = sheetCollapsed,
                    onCollapsedChange = { sheetCollapsed = it },
                    favorites = favorites,
                    pinnedRoutes = pinnedRoutes,
                    pinnedStops = pinnedStops,
                    onOpenStop = { stop ->
                        selectedStopId = stop.id
                        selectedRouteId = null
                        destinationStopId = null
                    },
                    bikeNetworkName = bikeNetworkName,
                    nearbyBikes = nearbyBikes,
                    crowdingByRoute = crowdingByRoute,
                    offlineMapStatus = offlineMapStatus,
                    loading = loading,
                    error = error,
                    referenceLabel = referenceLabel,
                    nearbyDists = nearbyDists,
                    scheduledOnly = !liveAvailable,
                    onToggleFavorite = { id ->
                        val adding = id !in favorites
                        favorites = toggleFavorite(favorites, id)
                        onFavoritesChanged(favorites)
                        if (adding) platformPrepareTripAlerts()
                    },
                    onSelect = { dep ->
                        selectedRouteId = dep.route.id
                        selectedDirectionIdx = dep.route.directions.indexOfFirst { it.id == dep.directionId }.coerceAtLeast(0)
                        selectedStopId = null
                        destinationStopId = null
                    },
                    onSelectRoute = { r ->
                        selectedRouteId = r.id
                        selectedDirectionIdx = 0
                        selectedStopId = null
                        destinationStopId = null
                    },
                    onSearch = { searchOpen = true },
                )
            }
            }

            if (searchOpen) {
                SearchOverlay(
                    routes = routes,
                    stops = stops,
                    nearbyIds = nearby.map { it.stop.id },
                    nearbyDists = nearbyDists,
                    originName = originStop?.name,
                    onOrigin = { stop -> originStopId = stop?.id },
                    onClose = { searchOpen = false },
                    onRoute = { r ->
                        selectedRouteId = r.id
                        selectedDirectionIdx = 0
                        selectedStopId = null
                        destinationStopId = null
                        searchOpen = false
                    },
                    onDestination = { s ->
                        destinationStopId = s.id
                        selectedRouteId = null
                        selectedStopId = null
                        searchOpen = false
                    },
                )
            }

            if (regionPickerOpen) {
                RegionPickerOverlay(
                    regions = regions,
                    currentId = regionId,
                    useLocation = useLocation,
                    hasLocation = userLocation != null,
                    onUseLocationChange = { useLocation = it },
                    proxyEnabled = proxyEnabled,
                    proxyUrl = proxyUrl,
                    onProxyEnabledChange = { en ->
                        proxyEnabled = en
                        onProxyChanged(en, proxyUrl)
                    },
                    onProxyUrlChange = { u ->
                        proxyUrl = u
                        onProxyChanged(proxyEnabled, u)
                    },
                    onClose = { regionPickerOpen = false },
                    onPick = { r ->
                        regionPickerOpen = false
                        if (r.id != regionId) {
                            pendingRouteId = null
                            pendingStopId = null
                            pendingDestinationId = null
                            regionId = r.id
                            regionAutoPicked = true
                            onRegionChanged(r.id)
                        }
                    },
                )
            }

            if (showAlerts) {
                AlertsOverlay(alerts = activeAlerts, routes = routes, onClose = { showAlerts = false })
            }

            activeGoSession?.let { session ->
                val nowEpoch = remember(nowSecs, session) { epochSecondsNow() }
                GoModeOverlay(
                    session = session,
                    destinationName = destinationStop?.name
                        ?: session.trip.legs.lastOrNull()?.toName.orEmpty(),
                    nowEpoch = nowEpoch,
                    userLocation = userLocation,
                    userHeading = userHeading,
                    onClose = { activeGoSession = null },
                    onShare = { shareTrip(session.trip) },
                )
            }
        }
        }
    }
}

private data class CityGroup(val label: String, val regions: List<TransitRegion>)

@Composable
private fun RegionPickerOverlay(
    regions: List<TransitRegion>,
    currentId: String,
    useLocation: Boolean,
    hasLocation: Boolean,
    onUseLocationChange: (Boolean) -> Unit,
    proxyEnabled: Boolean,
    proxyUrl: String,
    onProxyEnabledChange: (Boolean) -> Unit,
    onProxyUrlChange: (String) -> Unit,
    onClose: () -> Unit,
    onPick: (TransitRegion) -> Unit,
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var selectedPlace by remember { mutableStateOf<String?>(null) }
    val q = query.trim().lowercase()
    val searching = q.isNotEmpty()
    val tokens = remember(q) { q.split(" ").filter { it.isNotEmpty() } }
    val listState = rememberLazyListState()
    LaunchedEffect(searching, selectedCountry, selectedPlace) {
        listState.scrollToItem(0)
    }

    val countryRows = remember(regions, proxyEnabled) {
        regions.groupBy { it.country.ifBlank { "Other" } }
            .map { (country, list) ->
                Triple(
                    country,
                    list.size,
                    list.count { it.live || (proxyRegionKey(it.id) != null && proxyEnabled) },
                )
            }
            .sortedWith(compareBy({ it.first != "New Zealand" }, { it.first.lowercase() }))
    }
    val rankedRegions = remember(regions, tokens, q, proxyEnabled) {
        if (q.isEmpty()) emptyList()
        else regions.mapNotNull { r ->
            val name = r.name.lowercase()
            val place = r.shortName.lowercase()
            val provider = r.provider.lowercase()
            val country = r.country.lowercase()
            val hay = "$name $place $provider $country"
            if (!tokens.all { hay.contains(it) }) return@mapNotNull null
            val score = when {
                place == q || name == q -> 0
                place.startsWith(q) -> 1
                name.startsWith(q) -> 2
                place.contains(q) -> 3
                name.contains(q) -> 4
                provider.startsWith(q) -> 5
                provider.contains(q) -> 6
                country == q -> 7
                country.contains(q) -> 8
                else -> 9
            }
            val live = r.live || (proxyRegionKey(r.id) != null && proxyEnabled)
            r to (score * 2 + if (live) 0 else 1)
        }.sortedWith(
            compareBy({ it.second }, { it.first.country.lowercase() }, { it.first.name.lowercase() }),
        ).map { it.first }
    }
    val cityRows = remember(regions, selectedCountry, proxyEnabled) {
        if (selectedCountry == null) emptyList()
        else regions.filter { it.country.ifBlank { "Other" } == selectedCountry }
            .groupBy { it.shortName.ifBlank { it.name }.lowercase() }
            .map { (_, list) ->
                val sorted = list.sortedWith(
                    compareBy({ !(it.live || (proxyRegionKey(it.id) != null && proxyEnabled)) }, { it.name.lowercase() }),
                )
                CityGroup(sorted.first().shortName.ifBlank { sorted.first().name }, sorted)
            }
            .sortedBy { it.label.lowercase() }
    }
    val placeRegions = remember(cityRows, selectedPlace) {
        selectedPlace?.let { place -> cityRows.firstOrNull { it.label == place }?.regions }.orEmpty()
    }

    BackHandler(enabled = query.isNotEmpty() || selectedPlace != null || selectedCountry != null) {
        when {
            query.isNotEmpty() -> query = ""
            selectedPlace != null -> selectedPlace = null
            else -> {
                selectedCountry = null
                selectedPlace = null
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF0E1218)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    when {
                        query.isNotEmpty() -> query = ""
                        selectedPlace != null -> selectedPlace = null
                        selectedCountry != null -> {
                            selectedCountry = null
                            selectedPlace = null
                        }
                        else -> onClose()
                    }
                }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                }
                Text(
                    when {
                        searching -> LocalAppStrings.current.searchRegions
                        selectedPlace != null -> selectedPlace ?: LocalAppStrings.current.chooseRegion
                        selectedCountry != null -> selectedCountry ?: LocalAppStrings.current.chooseRegion
                        else -> LocalAppStrings.current.chooseRegion
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            }
            if (!searching && selectedCountry == null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(LocalAppStrings.current.useMyLocation, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            if (hasLocation) LocalAppStrings.current.nearbyStopsFollow
                            else LocalAppStrings.current.locationUnavailable,
                            color = Color(0xFF7A8A99),
                            fontSize = 12.sp,
                        )
                    }
                    Switch(
                        checked = useLocation,
                        onCheckedChange = onUseLocationChange,
                        colors = appSwitchColors(),
                    )
                }
                Rule()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(LocalAppStrings.current.liveProxy, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            LocalAppStrings.current.liveProxyDescription,
                            color = Color(0xFF7A8A99),
                            fontSize = 12.sp,
                        )
                    }
                    Switch(
                        checked = proxyEnabled,
                        onCheckedChange = onProxyEnabledChange,
                        colors = appSwitchColors(),
                    )
                }
                if (proxyEnabled) {
                    OutlinedTextField(
                        value = proxyUrl,
                        onValueChange = onProxyUrlChange,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        singleLine = true,
                        placeholder = { Text("https://your-worker.workers.dev", color = Color(0xFF8FA0AE)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AppGreen,
                            unfocusedBorderColor = Color(0xFF2A3540),
                            cursorColor = AppGreen,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                    )
                }
                Rule()
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { contentDescription = strings.searchRegions },
                singleLine = true,
                placeholder = { Text(LocalAppStrings.current.searchCityRegionCountry, color = Color(0xFF8FA0AE)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF8FA0AE)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.semantics {
                                contentDescription = strings.clearSearch
                            },
                        ) {
                            Text("✕", color = Color(0xFF8FA0AE), fontSize = 16.sp)
                        }
                    }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = AppGreen,
                    unfocusedBorderColor = Color(0xFF2A3540),
                    cursorColor = AppGreen,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
            )
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    searching -> {
                        if (rankedRegions.isEmpty()) {
                            item {
                                Text(
                                    LocalAppStrings.current.noRegionsMatch(query),
                                    color = Muted,
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                )
                            }
                        }
                        items(rankedRegions, key = { it.id }) { r ->
                            RegionPickerRow(r, currentId, proxyEnabled) { onPick(r) }
                        }
                    }
                    selectedCountry == null -> {
                        items(countryRows, key = { it.first }) { row ->
                            val country = row.first
                            val count = row.second
                            val liveCount = row.third
                            Row(
                                Modifier.fillMaxWidth().clickable { selectedCountry = country; selectedPlace = null }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(country, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(
                                        "$count region${if (count == 1) "" else "s"}" +
                                            (if (liveCount > 0) " · $liveCount live" else ""),
                                        color = if (liveCount > 0) Color(0xFF35C46B) else Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                                Text("›", color = Muted, fontSize = 22.sp)
                            }
                            Rule()
                        }
                    }
                    selectedPlace == null -> {
                        if (cityRows.isEmpty()) {
                            item {
                                Text(LocalAppStrings.current.noRegionsCountry, color = Muted, modifier = Modifier.fillMaxWidth().padding(20.dp))
                            }
                        }
                        items(cityRows, key = { it.label.lowercase() }) { group ->
                            if (group.regions.size == 1) {
                                val r = group.regions.first()
                                RegionPickerRow(r, currentId, proxyEnabled) { onPick(r) }
                            } else {
                                val liveCount = group.regions.count {
                                    it.live || (proxyRegionKey(it.id) != null && proxyEnabled)
                                }
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedPlace = group.label }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${group.label}, $selectedCountry",
                                            color = Color.White,
                                            fontWeight = if (group.regions.any { it.id == currentId }) FontWeight.Bold else FontWeight.Normal,
                                        )
                                        Text(
                                            "${group.regions.size} operators" + (if (liveCount > 0) " · $liveCount live" else ""),
                                            color = if (liveCount > 0) Color(0xFF35C46B) else Muted,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    Text("›", color = Muted, fontSize = 22.sp)
                                }
                                Rule()
                            }
                        }
                    }
                    else -> {
                        if (placeRegions.isEmpty()) {
                            item {
                                Text(LocalAppStrings.current.noOperatorsCity, color = Muted, modifier = Modifier.fillMaxWidth().padding(20.dp))
                            }
                        }
                        items(placeRegions, key = { it.id }) { r ->
                            RegionPickerRow(r, currentId, proxyEnabled) { onPick(r) }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun RegionPickerRow(
    r: TransitRegion,
    currentId: String,
    proxyEnabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                r.name,
                color = Color.White,
                fontWeight = if (r.id == currentId) FontWeight.Bold else FontWeight.Normal,
            )
            val proxyCapable = proxyRegionKey(r.id) != null
            val keyedCapable = r.keyLiveVehicleUrl != null
            val liveNow = r.live || (proxyCapable && proxyEnabled)
            val status = when {
                r.live -> LocalAppStrings.current.liveBuses
                keyedCapable -> LocalAppStrings.current.liveBusesKey
                proxyCapable && proxyEnabled -> LocalAppStrings.current.liveBusesProxy
                proxyCapable -> LocalAppStrings.current.liveProxyAvailable
                else -> LocalAppStrings.current.timetablesOnly
            }
            Text(
                status,
                color = when {
                    liveNow -> Color(0xFF35C46B)
                    proxyCapable || keyedCapable -> Color(0xFFE0A85C)
                    else -> Color(0xFF7A8A99)
                },
                fontSize = 12.sp,
            )
        }
        if (r.id == currentId) Text("✓", color = Color(0xFF35C46B), fontSize = 18.sp)
    }
    Rule()
}

@Composable
private fun BottomPanel(
    maxHeight: Int = 600,
    collapsed: Boolean = false,
    onCollapsedChange: (Boolean) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { mutableStateOf(0f) }
    val settleJob = remember { mutableStateOf<Job?>(null) }
    val sheetHeightPx = remember { mutableStateOf(0f) }
    val headerHeightPx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxOffset = (sheetHeightPx.value - headerHeightPx).coerceAtLeast(0f)
    val settle = { target: Float ->
        settleJob.value?.cancel()
        val start = dragOffset.value
        settleJob.value = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) { value, _ -> dragOffset.value = value }
        }
        Unit
    }
    LaunchedEffect(collapsed, sheetHeightPx.value) {
        settle(if (collapsed) (sheetHeightPx.value - headerHeightPx).coerceAtLeast(0f) else 0f)
    }
    Surface(
        modifier = Modifier.fillMaxWidth()
            .heightIn(max = maxHeight.dp)
            .onSizeChanged { sheetHeightPx.value = it.height.toFloat() }
            .graphicsLayer { translationY = dragOffset.value },
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        color = PanelBg,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            val sheetDrag = Modifier.pointerInput(collapsed, maxOffset) {
                val threshold = 56.dp.toPx()
                var dragTotal = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        settleJob.value?.cancel()
                        dragTotal = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragTotal += dragAmount
                        val delta = if (!collapsed) dragAmount.coerceAtLeast(0f) else dragAmount.coerceAtMost(0f)
                        dragOffset.value = (dragOffset.value + delta).coerceIn(0f, maxOffset)
                    },
                    onDragEnd = {
                        if (!collapsed) {
                            if (dragOffset.value > maxOffset * 0.35f || dragTotal > threshold) {
                                onCollapsedChange(true)
                                settle(maxOffset)
                            } else {
                                settle(0f)
                            }
                        } else {
                            if (dragOffset.value < maxOffset * 0.65f || dragTotal < -threshold) {
                                onCollapsedChange(false)
                                settle(0f)
                            } else {
                                settle(maxOffset)
                            }
                        }
                    },
                    onDragCancel = { settle(if (collapsed) maxOffset else 0f) },
                )
            }
            Box(
                Modifier.fillMaxWidth().then(sheetDrag)
                    .clickable(
                        onClickLabel = if (collapsed) strings.showNearbyLines else strings.hidePanelForMap,
                    ) { onCollapsedChange(!collapsed) }
                    .then(
                        if (collapsed) Modifier else Modifier.semantics {
                            contentDescription = strings.hidePanelForMap
                        },
                    )
                    .padding(top = 8.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(44.dp).height(5.dp).background(Color(0x73FFFFFF), RoundedCornerShape(3.dp)))
                    if (collapsed) {
                        Spacer(Modifier.height(8.dp))
                        Text(strings.showNearbyLines, color = Muted, fontSize = 12.sp)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 14.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun HomePanel(
    rows: List<DepartureOption>,
    inactiveRoutes: List<InactiveRoute>,
    alerts: List<ServiceAlert>,
    onOpenAlerts: () -> Unit,
    keyedLiveUrl: String?,
    hasApiKey: Boolean,
    keyInfo: String,
    onSaveApiKey: (String) -> Unit,
    stopsById: Map<String, Stop>,
    favorites: Set<String>,
    pinnedRoutes: List<Route>,
    pinnedStops: List<Stop>,
    onOpenStop: (Stop) -> Unit,
    bikeNetworkName: String?,
    nearbyBikes: List<NearbyBike>,
    crowdingByRoute: Map<String, CrowdingSummary>,
    offlineMapStatus: OfflineMapStatus?,
    loading: Boolean,
    error: String?,
    referenceLabel: String,
    nearbyDists: Map<String, Double>,
    scheduledOnly: Boolean,
    onToggleFavorite: (String) -> Unit,
    onSelect: (DepartureOption) -> Unit,
    onSelectRoute: (Route) -> Unit,
    onSearch: () -> Unit,
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    var showInactive by remember { mutableStateOf(false) }
    var showBikes by remember(bikeNetworkName) { mutableStateOf(false) }
    var keyInput by remember(keyedLiveUrl) { mutableStateOf("") }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        BottomPanel(maxHeight = 430, collapsed = collapsed, onCollapsedChange = onCollapsedChange) {
            Surface(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth()
                    .swipeDownToCollapse { onCollapsedChange(true) }
                    .clickable { onSearch() },
                shape = RoundedCornerShape(16.dp),
                color = AppGreen,
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Text(LocalAppStrings.current.whereTo, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
                }
            }
            if (!loading && error == null) {
                Text(
                    "$referenceLabel · walking distance shown",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                if (scheduledOnly) {
                    Text(
                        LocalAppStrings.current.liveMapUnpublished,
                        color = Color(0xFFE0A85C),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }
            }
            if (!loading && error == null && offlineMapStatus?.available == true) {
                val status = offlineMapStatus
                Text(
                    when {
                        status.error != null -> LocalAppStrings.current.offlineMapError + status.error
                        status.complete -> LocalAppStrings.current.mapSavedOffline(formatBytes(status.downloadedBytes))
                        status.percent != null -> LocalAppStrings.current.savingOfflineProgress(status.percent!!)
                        else -> LocalAppStrings.current.savingOfflineDots
                    },
                    color = when {
                        status.error != null -> Color(0xFFEF9A9A)
                        status.complete -> Color(0xFF7FE3A5)
                        else -> Muted
                    },
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            if (!loading && error == null && (pinnedRoutes.isNotEmpty() || pinnedStops.isNotEmpty())) {
                Text(
                    LocalAppStrings.current.pinned,
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp),
                )
                LazyRow(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(pinnedRoutes, key = { "pin-route-${it.id}" }) { route ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF16212B),
                            modifier = Modifier.clickable { onSelectRoute(route) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RouteBadge(route)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    route.longName.ifBlank { LocalAppStrings.current.modeLabel(routeModeLabel(route.routeType)) },
                                    color = Color(0xFFD7DEE5),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 170.dp),
                                )
                            }
                        }
                    }
                    items(pinnedStops, key = { "pin-stop-${it.id}" }) { stop ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF16212B),
                            modifier = Modifier.clickable { onOpenStop(stop) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Place,
                                    contentDescription = LocalAppStrings.current.stop,
                                    tint = Color(0xFF35C46B),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stop.name,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 170.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (!loading && error == null && !keyedLiveUrl.isNullOrBlank() && !hasApiKey) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF152536))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(LocalAppStrings.current.liveKeyNeeded, color = Color(0xFF9CD8FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (keyInfo.isNotBlank()) {
                        Text(keyInfo, color = Muted, fontSize = 10.sp, maxLines = 2)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            modifier = Modifier.weight(1f)
                                .semantics { contentDescription = strings.pasteApiKey },
                            singleLine = true,
                            placeholder = { Text(LocalAppStrings.current.pasteApiKey, color = Color(0xFF8FA0AE), fontSize = 13.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = AppGreen,
                                unfocusedBorderColor = Color(0xFF2A3540),
                                cursorColor = AppGreen,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .clickable { if (keyInput.isNotBlank()) onSaveApiKey(keyInput) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (keyInput.isNotBlank()) AppGreen else Color(0xFF24303B),
                        ) {
                            Text(
                                LocalAppStrings.current.save,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            if (!loading && error == null && alerts.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF3A2A12))
                        .clickable { onOpenAlerts() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    alerts.take(1).forEach { alert ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(18.dp).padding(top = 1.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    alert.header.ifBlank { alert.effect.ifBlank { LocalAppStrings.current.serviceAlert } },
                                    color = Color(0xFFFFE0B2),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                                if (alert.description.isNotBlank()) {
                                    Text(
                                        alert.description,
                                        color = Color(0xFFD7C7B0),
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        if (alerts.size > 1) LocalAppStrings.current.viewAllAlerts(alerts.size)
                        else LocalAppStrings.current.tapToViewAlert,
                        color = Color(0xFFFFC107),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (!loading && error == null && !bikeNetworkName.isNullOrBlank() && nearbyBikes.isNotEmpty()) {
                val totalBikes = nearbyBikes.sumOf { it.station.freeBikes }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF10202B))
                        .clickable { showBikes = !showBikes }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.DirectionsBike,
                            contentDescription = null,
                            tint = Color(0xFF7FD4FF),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${LocalAppStrings.current.bikeShare} · $bikeNetworkName",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                            Text(
                                "${nearbyBikes.size} station${if (nearbyBikes.size == 1) "" else "s"} within 4.5 km · " +
                                    "$totalBikes bike${if (totalBikes == 1) "" else "s"}",
                                color = Muted,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            if (showBikes) LocalAppStrings.current.hide else LocalAppStrings.current.show,
                            color = Color(0xFF7FD4FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (showBikes) {
                        Spacer(Modifier.height(6.dp))
                        nearbyBikes.take(8).forEach { bike ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(bike.station.name, color = Color.White, fontSize = 13.sp)
                                    Text(
                                        "${formatDistance(bike.meters)} · ${walkMinutes(bike.meters)} min walk",
                                        color = Muted,
                                        fontSize = 11.sp,
                                    )
                                }
                                Text(
                                    "${bike.station.freeBikes} bikes",
                                    color = if (bike.station.freeBikes > 0) Color(0xFF7FE3A5) else Muted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("${bike.station.emptySlots} docks", color = Muted, fontSize = 11.sp)
                            }
                        }
                        if (nearbyBikes.size > 8) {
                            Text("+${nearbyBikes.size - 8} more stations", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
            when {
                error != null -> Text(
                    error,
                    color = Color(0xFFEF9A9A),
                    modifier = Modifier.padding(16.dp),
                )
                loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF35C46B))
                }
                else -> {
                    if (rows.isEmpty()) {
                        Text(
                            LocalAppStrings.current.noUpcomingNearby,
                            color = Muted,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        val sorted = rows.sortedWith(compareBy({ it.route.id !in favorites }, { it.etaSecs }))
                        sorted.forEach { dep ->
                            key(dep.route.id + dep.stopId) {
                                NearbyRow(
                                    dep = dep,
                                    stop = stopsById[dep.stopId],
                                    meters = nearbyDists[dep.stopId],
                                    favorite = dep.route.id in favorites,
                                    crowding = crowdingByRoute[dep.route.id],
                                    onToggleFavorite = { onToggleFavorite(dep.route.id) },
                                    onClick = { onSelect(dep) },
                                )
                            }
                        }
                    }
                }
            }
            if (!loading && error == null && inactiveRoutes.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF16212B))
                        .clickable { showInactive = !showInactive }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (showInactive) LocalAppStrings.current.hideInactive else LocalAppStrings.current.showInactive,
                        color = Color(0xFF7FD4FF),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (showInactive) {
                    inactiveRoutes.forEach { line ->
                        key("inactive-" + line.route.id) {
                            InactiveRouteRow(line) { onSelectRoute(line.route) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InactiveRouteRow(line: InactiveRoute, onClick: () -> Unit) {
    val route = line.route
    val base = parseColor(route.color)
    val bright = brightColor(route.color)
    val dest = route.directions.firstOrNull()?.title?.removePrefix("To ").orEmpty()
    val stopText = line.nearestStop?.let {
        "${it.name} · ${formatDistance(line.meters)} · ${walkMinutes(line.meters)} min walk"
    } ?: route.longName.ifBlank { LocalAppStrings.current.noServiceNow }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(base.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(route.shortName.ifBlank { route.id }, color = bright, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (dest.isNotBlank()) {
                Text("→ $dest", color = bright.copy(alpha = 0.85f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(stopText, color = Color(0xFFA7B2BD), fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("–", color = bright.copy(alpha = 0.6f), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("inactive", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun NearbyRow(
    dep: DepartureOption,
    stop: Stop?,
    meters: Double?,
    favorite: Boolean,
    crowding: CrowdingSummary?,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    val base = parseColor(dep.route.color)
    val bright = brightColor(dep.route.color)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(base.copy(alpha = 0.20f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dep.route.shortName, color = bright, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                if (routeModeLabel(dep.route.routeType) != "Bus") {
                    Spacer(Modifier.width(8.dp))
                    ModeIcon(dep.route.routeType, bright, Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(LocalAppStrings.current.modeLabel(routeModeLabel(dep.route.routeType)), color = bright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("→ ${dep.headsign}", color = bright, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (crowding != null && crowding.reports > 0) {
                Text(
                    "${crowding.label} · ${crowding.reports} report${if (crowding.reports == 1) "" else "s"}",
                    color = crowdColor(crowding.level),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                (stop?.name ?: "") + (if (meters != null) " · ${formatDistance(meters)} · ${walkMinutes(meters)} min walk" else ""),
                color = Color(0xFFD7DEE5),
                fontSize = 13.sp,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                Icon(
                    if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (favorite) LocalAppStrings.current.removeFavourite else LocalAppStrings.current.addFavourite,
                    tint = if (favorite) bright else Color(0x66FFFFFF),
                    modifier = Modifier.size(20.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dep.live) {
                    Icon(
                        Icons.Filled.Sensors,
                        contentDescription = LocalAppStrings.current.live,
                        tint = bright,
                        modifier = Modifier.size(16.dp).padding(end = 2.dp),
                    )
                }
                Text(minsText(dep.minsUntil), color = bright, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                when {
                    dep.minsUntil <= 0 && dep.live -> LocalAppStrings.current.dueLive
                    dep.minsUntil <= 0 -> "due"
                    dep.live -> LocalAppStrings.current.minutesLive
                    else -> "minutes"
                },
                color = Muted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
internal fun RouteBadge(route: Route, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = brightColor(route.color)) {
        Text(
            route.shortName.ifBlank { route.id },
            color = readableText(brightColor(route.color)),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RouteDetailPanel(
    route: Route,
    directionIdx: Int,
    liveCount: Int,
    departures: List<DepartureOption>,
    stopsById: Map<String, Stop>,
    alerts: List<ServiceAlert>,
    onOpenAlerts: () -> Unit,
    fare: FareInfo?,
    crowding: CrowdingSummary?,
    onReportCrowding: (Int) -> Unit,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onDirection: (Int) -> Unit,
    onStop: (String) -> Unit,
    onBack: () -> Unit,
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
) {
    var reportSent by remember(route.id) { mutableStateOf<Int?>(null) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        BottomPanel(maxHeight = 430, collapsed = collapsed, onCollapsedChange = onCollapsedChange) {
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                }
                Text(route.shortName, color = brightColor(route.color), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(route.longName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    val mode = LocalAppStrings.current.modeLabel(routeModeLabel(route.routeType))
                    Text(
                        (if (mode != "Bus") "$mode · " else "") +
                            (if (liveCount > 0) "$liveCount vehicle${if (liveCount == 1) "" else "s"} live" else LocalAppStrings.current.noLiveVehicles),
                        color = if (liveCount > 0) Color(0xFF6FE39A) else Muted,
                        fontSize = 12.sp,
                        fontWeight = if (liveCount > 0) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (favorite) LocalAppStrings.current.removeFavourite else LocalAppStrings.current.addFavourite,
                        tint = if (favorite) brightColor(route.color) else Color(0x88FFFFFF),
                    )
                }
            }
            if (route.directions.size > 1) {
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(route.directions.size) { i ->
                        val selected = i == directionIdx
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) brightColor(route.color).copy(alpha = 0.22f) else Color(0xFF1B222B),
                            modifier = Modifier.clickable { onDirection(i) },
                        ) {
                            Text(
                                route.directions[i].title.ifBlank { LocalAppStrings.current.directionNumber(i + 1) },
                                color = if (selected) brightColor(route.color) else Color(0xFFC9D3DC),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            if (alerts.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2A2012))
                        .clickable { onOpenAlerts() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    alerts.take(2).forEach { alert ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(16.dp).padding(top = 1.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                alert.header.ifBlank { alert.effect.ifBlank { LocalAppStrings.current.serviceAlert } },
                                color = Color(0xFFFFE0B2),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 2,
                            )
                        }
                    }
                    if (alerts.size > 2) {
                        Text("+${alerts.size - 2} more · tap to view", color = Color(0xFFFFC107), fontSize = 11.sp)
                    }
                }
            }
            if (fare != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(LocalAppStrings.current.fare, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(fareSummary(fare), color = Color(0xFFD7DEE5), fontSize = 12.sp)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                    Text(
                        when {
                            crowding != null && crowding.reports > 0 ->
                                LocalAppStrings.current.crowdingLine(crowding.label, crowding.reports)
                            reportSent != null -> LocalAppStrings.current.thanksReporting
                            else -> LocalAppStrings.current.howBusy
                        },
                        color = when {
                            crowding != null && crowding.reports > 0 -> crowdColor(crowding.level)
                            reportSent != null -> Color(0xFF7FE3A5)
                            else -> Muted
                        },
                        fontSize = 12.sp,
                        fontWeight = if ((crowding?.reports ?: 0) > 0 || reportSent != null) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to LocalAppStrings.current.seats, 2 to LocalAppStrings.current.standing, 3 to LocalAppStrings.current.packed).forEach { (level, label) ->
                            val selected = reportSent == level
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) AppGreen else Color(0xFF1B222B),
                                modifier = Modifier.clickable(enabled = reportSent == null) {
                                    if (reportSent == null) {
                                        reportSent = level
                                        onReportCrowding(level)
                                    }
                                },
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color.White else Color(0xFFC9D3DC),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            Spacer(Modifier.height(6.dp))
            val dir = route.directions.getOrNull(directionIdx)
            val stopIds = dir?.stops?.map { it.id }.orEmpty()
            stopIds.forEachIndexed { i, sid ->
                val stop = stopsById[sid] ?: return@forEachIndexed
                val next = departures.firstOrNull { it.stopId == sid && it.directionId == dir?.id }
                Row(
                    Modifier.fillMaxWidth().clickable { onStop(sid) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text((i + 1).toString(), color = Color(0xFF7A8A99), fontSize = 12.sp, modifier = Modifier.width(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stop.name, color = Color.White, fontSize = 15.sp)
                        if (stop.code.isNotBlank()) Text(stop.code, color = Color(0xFF7A8A99), fontSize = 11.sp)
                    }
                    if (next != null) {
                        Text(
                            if (next.minsUntil <= 0) "now" else "${next.minsUntil} min",
                            color = brightColor(route.color),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                Rule()
            }
        }
    }
}

@Composable
private fun StopDetailPanel(
    stop: Stop,
    departures: List<DepartureOption>,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onRoute: (Route) -> Unit,
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        BottomPanel(maxHeight = 390, collapsed = collapsed, onCollapsedChange = onCollapsedChange) {
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(stop.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    if (stop.code.isNotBlank()) Text(LocalAppStrings.current.stopCode(stop.code), color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (favorite) LocalAppStrings.current.removePinnedStop else LocalAppStrings.current.pinStop,
                        tint = if (favorite) Color(0xFF35C46B) else Color(0x88FFFFFF),
                    )
                }
            }
            Rule()
            if (departures.isEmpty()) {
                Text(LocalAppStrings.current.noDepartures3h, color = Muted, modifier = Modifier.padding(16.dp))
            } else {
                departures.take(14).forEach { dep ->
                    val bright = brightColor(dep.route.color)
                    Row(
                        Modifier.fillMaxWidth().clickable { onRoute(dep.route) }.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RouteBadge(dep.route)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("→ ${dep.headsign}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(formatTimeOfDay(dep.etaSecs), color = Muted, fontSize = 12.sp)
                        }
                        if (dep.live) {
                            Icon(
                                Icons.Filled.Sensors,
                                contentDescription = LocalAppStrings.current.live,
                                tint = bright,
                                modifier = Modifier.size(16.dp).padding(end = 4.dp),
                            )
                        }
                        Text(minsText(dep.minsUntil), color = bright, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    }
                    Rule()
                }
            }
        }
    }
}

private fun localToUi(j: Journey, routesById: Map<String, Route>, stopsById: Map<String, Stop>): UiJourney {
    val legs = j.legs.map { leg ->
        val r = routesById[leg.routeId]
        UiLeg(
            mode = "BUS",
            routeShortName = r?.shortName?.ifBlank { r.id } ?: leg.routeId,
            headsign = leg.headsign,
            colorHex = r?.color ?: "1E88E5",
            textColorHex = r?.textColor ?: "FFFFFF",
            fromName = stopsById[leg.boardStopId]?.name ?: leg.boardStopId,
            toName = stopsById[leg.alightStopId]?.name ?: leg.alightStopId,
            startHm = formatTimeOfDay(leg.departSecs),
            endHm = formatTimeOfDay(leg.arriveSecs),
            durationMin = ((leg.arriveSecs - leg.departSecs) / 60).coerceAtLeast(1),
            realTime = leg.live,
            fromLat = stopsById[leg.boardStopId]?.lat,
            fromLon = stopsById[leg.boardStopId]?.lon,
            toLat = stopsById[leg.alightStopId]?.lat,
            toLon = stopsById[leg.alightStopId]?.lon,
        )
    }
    return UiJourney(
        startHm = formatTimeOfDay(j.departSecs),
        arriveHm = formatTimeOfDay(j.arriveSecs),
        durationMin = ((j.arriveSecs - j.departSecs) / 60).coerceAtLeast(1),
        live = j.live,
        legs = legs,
        localRouteId = j.legs.firstOrNull()?.routeId,
    )
}

private fun trToUi(it: TrItinerary, zone: TimeZone): UiJourney {
    val legs = it.legs.map { l ->
        val walk = l.mode.equals("WALK", true)
        UiLeg(
            mode = l.mode.uppercase(),
            routeShortName = if (walk) "Walk" else (l.routeShortName ?: l.displayName ?: l.mode),
            headsign = l.headsign ?: l.routeLongName.orEmpty(),
            colorHex = if (walk) "455A64" else (l.routeColor ?: "1E88E5"),
            textColorHex = if (walk) "FFFFFF" else (l.routeTextColor ?: "FFFFFF"),
            fromName = l.from?.name.orEmpty(),
            toName = l.to?.name.orEmpty(),
            startHm = localHm(l.startTime, zone),
            endHm = localHm(l.endTime, zone),
            durationMin = (l.duration / 60).coerceAtLeast(1),
            realTime = l.realTime,
            fromLat = l.from?.lat,
            fromLon = l.from?.lon,
            toLat = l.to?.lat,
            toLon = l.to?.lon,
        )
    }
    return UiJourney(
        startHm = localHm(it.startTime, zone),
        arriveHm = localHm(it.endTime, zone),
        durationMin = (it.duration / 60).coerceAtLeast(1),
        live = it.legs.any { l -> l.realTime },
        legs = legs,
    )
}

private fun localHm(iso: String, zone: TimeZone): String {
    if (iso.isBlank()) return ""
    return try {
        val t = kotlin.time.Instant.parse(iso).toLocalDateTime(zone).time
        t.hour.toString().padStart(2, '0') + ":" + t.minute.toString().padStart(2, '0')
    } catch (t: Throwable) {
        val i = iso.indexOf('T')
        if (i >= 0 && iso.length >= i + 6) iso.substring(i + 1, i + 6) else iso
    }
}

private fun nowIsoUtc(offsetMinutes: Int = 0): String {
    val instant = if (offsetMinutes == 0) Clock.System.now() else Clock.System.now() + offsetMinutes.minutes
    val base = instant.toString().substringBefore('.')
    return if (base.endsWith("Z")) base else base + "Z"
}

@Composable
private fun JourneyTimeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFF1B8A4B) else Color(0xFF1B222B),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            color = if (selected) Color.White else Color(0xFFC9D3DC),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun JourneyPanel(
    destination: Stop,
    originName: String?,
    journeys: List<UiJourney>,
    nowSecs: Int,
    loading: Boolean,
    customTime: Boolean,
    timeOptionsEnabled: Boolean,
    timeOffsetMin: Int,
    arriveBy: Boolean,
    onTimeChange: (Int, Boolean) -> Unit,
    onBack: () -> Unit,
    onStart: (UiJourney) -> Unit,
    onOpen: (UiJourney) -> Unit,
    initialJourney: UiJourney? = null,
    onShare: (UiJourney) -> Unit = {},
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    var selectedJourney by remember(destination.id, initialJourney) { mutableStateOf(initialJourney) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        BottomPanel(maxHeight = 430, collapsed = collapsed, onCollapsedChange = onCollapsedChange) {
            val detail = selectedJourney
            var reminderScheduled by remember(detail) { mutableStateOf(false) }
            if (detail != null) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selectedJourney = null }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.backToTrips, tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(LocalAppStrings.current.tripSteps, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(LocalAppStrings.current.toDestination(destination.name), color = Muted, fontSize = 12.sp)
                    }
                }
                Rule()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${detail.startHm} → ${detail.arriveHm}",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    if (detail.live) {
                        Icon(
                            Icons.Filled.Sensors,
                            contentDescription = LocalAppStrings.current.live,
                            tint = Color(0xFF35C46B),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        "${detail.durationMin} min",
                        color = Color(0xFF35C46B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
                Rule()
                detail.legs.forEachIndexed { idx, leg ->
                    if (leg.mode == "WALK") {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                Modifier.size(30.dp).background(Color(0xFF455A64), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.DirectionsWalk,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(LocalAppStrings.current.walkMinutes(leg.durationMin), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("${leg.fromName} → ${leg.toName}", color = Muted, fontSize = 12.sp)
                                if (leg.startHm.isNotBlank() || leg.endHm.isNotBlank()) {
                                    Text("${leg.startHm} → ${leg.endHm}", color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    } else {
                        val legBg = brightColor(leg.colorHex)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                Modifier.width(42.dp).height(30.dp).clip(RoundedCornerShape(8.dp)).background(legBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    leg.routeShortName,
                                    color = readableText(legBg),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    LocalAppStrings.current.boardToward(leg.routeShortName, leg.headsign),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                Text(leg.fromName, color = Color(0xFFD7DEE5), fontSize = 12.sp)
                                Text(
                                    "${leg.startHm} → ${leg.endHm} · ${leg.durationMin} min",
                                    color = Muted,
                                    fontSize = 12.sp,
                                )
                                Text(LocalAppStrings.current.getOffAt(leg.toName), color = Color(0xFFD7DEE5), fontSize = 12.sp)
                                if (leg.realTime) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Sensors,
                                            contentDescription = null,
                                            tint = Color(0xFF35C46B),
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(LocalAppStrings.current.liveTrip, color = Color(0xFF35C46B), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (idx < detail.legs.lastIndex) Rule()
                }
                val reminderDelay = reminderDelaySeconds(detail.startHm, nowSecs)
                if (reminderDelay != null) {
                    Surface(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()
                            .clickable(enabled = !reminderScheduled) {
                                reminderScheduled = true
                                platformPrepareTripAlerts()
                                platformScheduleTripAlert(
                                    reminderDelay,
                                    strings.timeToLeaveFor(destination.name),
                                    strings.tripDepartsAt(detail.startHm),
                                )
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (reminderScheduled) Color(0xFF16241D) else Color(0xFF1B222B),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text(
                                when {
                                    reminderScheduled -> LocalAppStrings.current.reminderSet(detail.startHm)
                                    reminderDelay <= 5 -> LocalAppStrings.current.remindNow(detail.startHm)
                                    else -> LocalAppStrings.current.remindBefore(detail.startHm)
                                },
                                color = if (reminderScheduled) Color(0xFF7FE3A5) else Color(0xFFCFE8D9),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                        .clickable { onStart(detail) },
                    shape = RoundedCornerShape(12.dp),
                    color = AppGreen,
                ) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                        Text(LocalAppStrings.current.startTripGo, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
                Surface(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()
                        .clickable { onShare(detail) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF16212B),
                ) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(LocalAppStrings.current.shareTripLink, color = Color(0xFF7FD4FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                if (detail.legs.any { it.mode != "WALK" }) {
                    Surface(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()
                            .clickable { onOpen(detail) },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF16212B),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(LocalAppStrings.current.openRoute, color = Color(0xFF7FD4FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            } else {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(LocalAppStrings.current.toDestination(destination.name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            if (destination.code.isNotBlank()) LocalAppStrings.current.stopCode(destination.code) else LocalAppStrings.current.destination,
                            color = Muted,
                            fontSize = 12.sp,
                        )
                        if (originName != null) {
                            Text(LocalAppStrings.current.fromOrigin(originName), color = Color(0xFF7FD4FF), fontSize = 11.sp)
                        }
                    }
                }
                Rule()
                if (timeOptionsEnabled) {
                    LazyRow(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            JourneyTimeChip(LocalAppStrings.current.leaveNow, !arriveBy && timeOffsetMin == 0) {
                                onTimeChange(0, false)
                            }
                        }
                        item {
                            JourneyTimeChip("+30 min", !arriveBy && timeOffsetMin == 30) {
                                onTimeChange(30, false)
                            }
                        }
                        item {
                            JourneyTimeChip("+1 hr", !arriveBy && timeOffsetMin == 60) {
                                onTimeChange(60, false)
                            }
                        }
                        item {
                            JourneyTimeChip(LocalAppStrings.current.arriveBy1h, arriveBy && timeOffsetMin == 60) {
                                onTimeChange(60, true)
                            }
                        }
                    }
                    Rule()
                }
                when {
                    loading && journeys.isEmpty() -> Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = Color(0xFF35C46B), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(LocalAppStrings.current.findingRoutes, color = Muted)
                    }
                    journeys.isEmpty() -> Text(
                        if (customTime) LocalAppStrings.current.noRoutesTime else LocalAppStrings.current.noRoutesNow,
                        color = Muted,
                        modifier = Modifier.padding(16.dp),
                    )
                    else -> journeys.forEach { j ->
                        Column(
                            Modifier.fillMaxWidth().clickable { selectedJourney = j }.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                j.legs.filter { it.mode != "WALK" }.forEachIndexed { idx, leg ->
                                    if (idx > 0) Text("  →  ", color = Color.White, fontWeight = FontWeight.Bold)
                                    val legBg = brightColor(leg.colorHex)
                                    Surface(shape = RoundedCornerShape(6.dp), color = legBg) {
                                        Text(
                                            leg.routeShortName,
                                            color = readableText(legBg),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                if (j.legs.none { it.mode != "WALK" }) {
                                    Text("Walk", color = Color(0xFFB0BEC5), fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.weight(1f))
                                if (j.live) {
                                    Icon(
                                        Icons.Filled.Sensors,
                                        contentDescription = LocalAppStrings.current.live,
                                        tint = Color(0xFF35C46B),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${j.startHm} → ${j.arriveHm}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "${j.durationMin} min",
                                    color = Color(0xFF35C46B),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                            }
                            j.legs.forEach { leg ->
                                val label = if (leg.mode == "WALK")
                                    LocalAppStrings.current.walkLeg(leg.durationMin, leg.fromName, leg.toName)
                                else
                                    "${leg.routeShortName} → ${leg.headsign} · ${leg.fromName} → ${leg.toName}"
                                Text(label, color = Muted, fontSize = 12.sp)
                            }
                            Text(LocalAppStrings.current.tapForTripDetails, color = Color(0xFF7A8A99), fontSize = 10.sp)
                        }
                        Rule()
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchOverlay(
    routes: List<Route>,
    stops: List<Stop>,
    nearbyIds: List<String>,
    nearbyDists: Map<String, Double>,
    originName: String?,
    onOrigin: (Stop?) -> Unit,
    onClose: () -> Unit,
    onRoute: (Route) -> Unit,
    onDestination: (Stop) -> Unit,
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var pickingOrigin by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF0E1218)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (pickingOrigin) Color(0xFF1B8A4B) else Color(0xFF16212B))
                        .clickable {
                            pickingOrigin = !pickingOrigin
                            query = ""
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (pickingOrigin) LocalAppStrings.current.pickStartStop else LocalAppStrings.current.fromLabel(originName ?: LocalAppStrings.current.nearYou),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
                if (pickingOrigin || originName != null) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF16212B),
                        modifier = Modifier.clickable {
                            if (pickingOrigin) {
                                pickingOrigin = false
                            } else {
                                onOrigin(null)
                            }
                            query = ""
                        },
                    ) {
                        Text(
                            if (pickingOrigin) LocalAppStrings.current.cancel else LocalAppStrings.current.resetNearYou,
                            color = Color(0xFF7FD4FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f).focusRequester(focusRequester)
                        .semantics {
                            contentDescription = if (pickingOrigin) {
                                strings.searchStartStop
                            } else {
                                strings.whereTo
                            }
                        },
                    placeholder = {
                        Text(
                            if (pickingOrigin) LocalAppStrings.current.searchStartStop else LocalAppStrings.current.whereTo,
                            color = Color(0xFF8FA0AE),
                        )
                    },
                    singleLine = true,
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Text("✕", color = Color(0xFF8FA0AE), fontSize = 16.sp)
                            }
                        }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AppGreen,
                        unfocusedBorderColor = Color(0xFF2A3540),
                        cursorColor = AppGreen,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
            }
            val q = query.trim().lowercase()
            val stopHits = remember(stops, q, nearbyIds) {
                if (q.isEmpty()) {
                    val byId = stops.associateBy { it.id }
                    nearbyIds.mapNotNull { byId[it] }
                } else {
                    stops.mapNotNull { st ->
                        val name = st.name.lowercase()
                        val code = st.code.lowercase()
                        if (!name.contains(q) && !code.contains(q)) null
                        else {
                            val score = when {
                                code == q -> 0
                                name.startsWith(q) -> 1
                                name.contains(q) -> 2
                                code.startsWith(q) -> 3
                                else -> 4
                            }
                            st to score
                        }
                    }.sortedWith(compareBy({ it.second }, { it.first.name.lowercase() })).take(60).map { it.first }
                }
            }
            val routeHits = remember(routes, q) {
                if (q.isEmpty()) emptyList()
                else routes.mapNotNull { r ->
                    val sn = r.shortName.lowercase()
                    val ln = r.longName.lowercase()
                    if (!sn.contains(q) && !ln.contains(q)) null
                    else {
                        val score = when {
                            sn == q -> 0
                            sn.startsWith(q) -> 1
                            sn.contains(q) -> 2
                            ln.startsWith(q) -> 3
                            else -> 4
                        }
                        r to score
                    }
                }.sortedWith(compareBy({ it.second }, { it.first.shortName.lowercase() })).take(12).map { it.first }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                if (pickingOrigin && (originName != null || nearbyIds.isNotEmpty())) {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            onOrigin(null)
                            pickingOrigin = false
                            query = ""
                            runCatching { focusRequester.requestFocus() }
                        }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, tint = Color(0xFF7FD4FF), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(LocalAppStrings.current.useNearLocation, color = Color(0xFF7FD4FF), fontWeight = FontWeight.Bold)
                    }
                }
                if (routeHits.isNotEmpty()) {
                    Text(LocalAppStrings.current.routes, color = Color(0xFF8FA0AE), fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
                    routeHits.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onRoute(r) }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RouteBadge(r)
                            Spacer(Modifier.width(10.dp))
                            Text(r.longName, color = Color.White)
                        }
                    }
                }
                Text(
                    if (q.isEmpty()) LocalAppStrings.current.nearbyStops else LocalAppStrings.current.stops,
                    color = Color(0xFF8FA0AE),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                )
                stopHits.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (pickingOrigin) {
                                onOrigin(s)
                                pickingOrigin = false
                                query = ""
                                runCatching { focusRequester.requestFocus() }
                            } else {
                                onDestination(s)
                            }
                        }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Place, contentDescription = null, tint = Color(0xFF8FA0AE), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(s.name, color = Color.White)
                            val meta = listOfNotNull(
                                s.code.takeIf { it.isNotBlank() },
                                nearbyDists[s.id]?.let { "${formatDistance(it)} · ${walkMinutes(it)} min walk" },
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) Text(meta, color = Color(0xFF7A8A99), fontSize = 11.sp)
                        }
                    }
                }
                if (q.isNotEmpty() && routeHits.isEmpty() && stopHits.isEmpty()) {
                    Text(
                        LocalAppStrings.current.noRoutesStops,
                        color = Muted,
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MapControlButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onClick() },
        shape = CircleShape,
        color = Color(0xCC0B0F14),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

private fun epochSecondsNow(): Long = Clock.System.now().toEpochMilliseconds() / 1000

private fun isActiveVehicle(v: Vehicle): Boolean {
    if (v.time <= 0L) return true
    return epochSecondsNow() - v.time <= 300L
}

@Composable
private fun ModeIcon(routeType: Int, tint: Color, modifier: Modifier = Modifier) {
    val icon = when (routeModeLabel(routeType)) {
        "Ferry" -> Icons.Filled.DirectionsBoat
        "Train", "Rail" -> Icons.Filled.Train
        "Tram", "Cable tram", "Funicular" -> Icons.Filled.Tram
        "Metro" -> Icons.Filled.Subway
        else -> Icons.Filled.DirectionsBus
    }
    Icon(icon, contentDescription = LocalAppStrings.current.modeLabel(routeModeLabel(routeType)), tint = tint, modifier = modifier)
}

@Composable
private fun BusMarker(route: Route?, timeSecs: Long, onClick: (() -> Unit)? = null) {
    val bg = if (route != null) brightColor(route.color) else Color(0xFF5B6672)
    val fg = if (route != null) readableText(bg) else Color.White
    var age by remember(timeSecs) {
        mutableStateOf(if (timeSecs > 0) (epochSecondsNow() - timeSecs).coerceAtLeast(0) else -1L)
    }
    if (timeSecs > 0) {
        LaunchedEffect(timeSecs) {
            while (true) {
                age = (epochSecondsNow() - timeSecs).coerceAtLeast(0)
                delay(1000)
            }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(28.dp)
                .then(if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier)
                .background(bg, CircleShape)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ModeIcon(route?.routeType ?: 3, fg, Modifier.size(15.dp))
        }
        if (age >= 0) {
            Text(
                "${age}s",
                color = if (age <= 30) Color(0xFFC8F7D4) else Color(0xFFFFD59E),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 1.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 3.dp),
            )
        }
    }
}
