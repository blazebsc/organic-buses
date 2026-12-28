package eu.org.blake7.organicbuses

import androidx.compose.runtime.staticCompositionLocalOf

internal data class AppStrings(
    val languageTag: String,
    val whereTo: String,
    val searchStopsRoutes: String,
    val mapStyle: String,
    val recenterMap: String,
    val nearbyStopsFollow: String,
    val pinned: String,
    val showNearbyLines: String,
    val hidePanelForMap: String,
    val favourite: String,
    val stop: String,
    val startTripGo: String,
    val share: String,
    val endTrip: String,
    val searchStartStop: String,
    val pinnedDepartures: String,
    val nearbyDepartures: String,
    val nearbyLabel: String,
    val noUpcomingDepartures: String,
    val liveLabel: String,
    val nowLabel: String,
    val minLabel: String,
)

internal val EnglishStrings = AppStrings(
    languageTag = "en",
    whereTo = "Where to?",
    searchStopsRoutes = "Search stops and routes",
    mapStyle = "Map style",
    recenterMap = "Recenter map",
    nearbyStopsFollow = "Nearby stops and map follow your position",
    pinned = "Pinned",
    showNearbyLines = "Swipe up for nearby lines",
    hidePanelForMap = "Swipe down to hide the panel and enlarge the map",
    favourite = "Favourite",
    stop = "Stop",
    startTripGo = "Start trip · Go",
    share = "Share",
    endTrip = "End trip",
    searchStartStop = "Search start stop",
    pinnedDepartures = "Pinned departures",
    nearbyDepartures = "Nearby departures",
    nearbyLabel = "Nearby",
    noUpcomingDepartures = "No upcoming departures",
    liveLabel = "live",
    nowLabel = "now",
    minLabel = "min",
)

internal val SpanishStrings = AppStrings(
    languageTag = "es",
    whereTo = "¿A dónde?",
    searchStopsRoutes = "Buscar paradas y rutas",
    mapStyle = "Estilo del mapa",
    recenterMap = "Centrar mapa",
    nearbyStopsFollow = "Las paradas cercanas y el mapa siguen tu ubicación",
    pinned = "Fijados",
    showNearbyLines = "Desliza hacia arriba para ver líneas cercanas",
    hidePanelForMap = "Desliza hacia abajo para ocultar el panel y ampliar el mapa",
    favourite = "Favorito",
    stop = "Parada",
    startTripGo = "Iniciar viaje · Ir",
    share = "Compartir",
    endTrip = "Finalizar viaje",
    searchStartStop = "Buscar parada inicial",
    pinnedDepartures = "Salidas fijadas",
    nearbyDepartures = "Salidas cercanas",
    nearbyLabel = "Cerca",
    noUpcomingDepartures = "No hay salidas próximas",
    liveLabel = "en vivo",
    nowLabel = "ahora",
    minLabel = "min",
)

internal fun appStringsFor(languageTag: String?): AppStrings {
    val tag = languageTag?.lowercase().orEmpty()
    return if (tag.startsWith("es")) SpanishStrings else EnglishStrings
}

internal val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
