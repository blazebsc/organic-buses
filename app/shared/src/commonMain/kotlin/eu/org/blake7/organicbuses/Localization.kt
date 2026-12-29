package eu.org.blake7.organicbuses

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt

internal data class AppStrings(
    val languageTag: String,
    val whereTo: String,
    val searchStopsRoutes: String,
    val clearSearch: String,
    val alertsButton: String,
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
    val back: String,
    val goYourTrip: String,
    val goKeepOpen: String,
    val goTransfer: String,
    val goWalking: String,
    val goOnBoard: String,
    val goDone: String,
    val goNextUp: String,
    val howBusy: String,
    val seats: String,
    val standing: String,
    val packed: String,
    val thanksReporting: String,
    val fare: String,
    val serviceAlerts: String,
    val noActiveAlerts: String,
    val noLiveVehicles: String,
    val openRoute: String,
    val backToTrips: String,
    val cancel: String,
    val chooseRegion: String,
    val destination: String,
    val leaveNow: String,
    val arriveBy1h: String,
    val findingRoutes: String,
    val hide: String,
    val show: String,
    val hideInactive: String,
    val showInactive: String,
    val install: String,
    val live: String,
    val liveTrip: String,
    val liveProxy: String,
    val nearbyStops: String,
    val nearYou: String,
    val pickStartStop: String,
    val pinStop: String,
    val removePinnedStop: String,
    val resetNearYou: String,
    val routes: String,
    val save: String,
    val searchCityRegionCountry: String,
    val searchRegions: String,
    val stops: String,
    val tapForTripDetails: String,
    val tapToViewAlert: String,
    val timetablesOnly: String,
    val tripSteps: String,
    val useMyLocation: String,
    val useNearLocation: String,
    val pasteApiKey: String,
    val region: String,
    val locationUnavailable: String,
    val noDepartures3h: String,
    val noOperatorsCity: String,
    val noRegionsCountry: String,
    val noRoutesTime: String,
    val noRoutesNow: String,
    val noRoutesStops: String,
    val noServiceNow: String,
    val noUpcomingNearby: String,
    val serviceAlert: String,
    val unknownEffect: String,
    val bikeShare: String,
    val goTripGuidance: String,
    val goGetOffSoon: String,
    val goTimeToLeave: String,
    val goAlmostThere: String,
    val liveBuses: String,
    val liveBusesProxy: String,
    val liveBusesKey: String,
    val liveProxyAvailable: String,
    val liveKeyNeeded: String,
    val liveProxyDescription: String,
    val liveMapUnpublished: String,
    val offlineMapError: String,
    val savingOfflineDots: String,
    val couldNotReachHorizons: String,
    val nearCityCentre: String,
    val shareTripLink: String,
    val dueLive: String,
    val minutesLive: String,
    val addFavourite: String,
    val removeFavourite: String,
) {
    private val isSpanish: Boolean get() = languageTag.startsWith("es")

    fun toDestination(name: String): String = if (isSpanish) "A $name" else "To $name"
    fun fromOrigin(name: String): String = if (isSpanish) "Desde $name" else "From $name"
    fun stopCode(code: String): String = if (isSpanish) "Parada $code" else "Stop $code"
    fun directionNumber(n: Int): String = if (isSpanish) "Dirección $n" else "Direction $n"
    fun walkMinutes(min: Int): String = if (isSpanish) "Caminar $min min" else "Walk $min min"
    fun walkLeg(min: Int, from: String, to: String): String = "${walkMinutes(min)} · $from → $to"
    fun boardToward(route: String, headsign: String): String =
        if (isSpanish) "Tomar $route hacia $headsign" else "Board $route toward $headsign"
    fun boardAt(stop: String): String = if (isSpanish) "Subir en $stop" else "Board at $stop"
    fun getOffAt(stop: String): String = if (isSpanish) "Bajarse en $stop" else "Get off at $stop"
    fun boardGetOff(from: String, to: String): String =
        if (isSpanish) "Sube en $from · baja en $to" else "Board at $from · get off at $to"
    fun near(place: String): String = if (isSpanish) "Cerca de $place" else "Near $place"
    fun toward(headsign: String): String = if (isSpanish) "hacia $headsign" else "toward $headsign"
    fun goNoStepsTitle(): String = if (isSpanish) "Sin pasos de viaje" else "No trip steps"
    fun goNoStepsDetail(): String = if (isSpanish) "Elige un viaje con indicaciones" else "Choose a trip with directions"
    fun goArrivedTitle(): String = if (isSpanish) "Llegaste" else "Arrived"
    fun goReached(name: String): String = if (isSpanish) "Has llegado a $name" else "You have reached $name"
    fun goYourDestination(): String = if (isSpanish) "tu destino" else "your destination"
    fun goLeaveNow(): String = if (isSpanish) "Salir ahora" else "Leave now"
    fun goBoardNow(): String = if (isSpanish) "Sube ahora" else "Board now"
    fun goLeaveAt(hm: String): String = if (isSpanish) "Salir a las $hm" else "Leave at $hm"
    fun goBoardAt(hm: String): String = if (isSpanish) "Sube a las $hm" else "Board at $hm"
    fun goLeaveIn(mins: Int): String = if (isSpanish) "Salir en $mins min" else "Leave in $mins min"
    fun goWait(mins: Int): String = if (isSpanish) "Espera $mins min" else "Wait $mins min"
    fun goWalkToMin(dur: Int, to: String): String =
        if (isSpanish) "Camina $dur min hasta $to" else "Walk $dur min to $to"
    fun goBoardRouteAt(route: String, stop: String): String =
        if (isSpanish) "Toma $route en $stop" else "Board $route at $stop"
    fun goThenBoard(route: String, stop: String): String =
        if (isSpanish) "Luego toma $route en $stop" else "Then board $route at $stop"
    fun goStopWord(): String = if (isSpanish) "parada" else "stop"
    fun goYourStop(): String = if (isSpanish) "tu parada" else "your stop"
    fun goTheStop(): String = if (isSpanish) "la parada" else "the stop"
    fun goBusWord(): String = if (isSpanish) "autobús" else "bus"
    fun goWalkTitle(): String = if (isSpanish) "Caminar" else "Walk"
    fun goWalkTo(name: String): String = if (isSpanish) "Caminar hasta $name" else "Walk to $name"
    fun goWalkDetail(dur: Int, arrive: String): String =
        if (isSpanish) "Caminar $dur min · llega $arrive" else "$dur min walk · arrive $arrive"
    fun goShortly(): String = if (isSpanish) "pronto" else "shortly"
    fun goRide(route: String): String = if (isSpanish) "Viaja en $route" else "Ride $route"
    fun goStayOn(): String = if (isSpanish) "Quédate hasta tu parada" else "Stay on until your stop"
    fun goGetOffAt(to: String): String = if (isSpanish) "Bájate en $to" else "Get off at $to"
    fun goGetReadyGetOff(stop: String): String =
        if (isSpanish) "Prepárate para bajarte en $stop" else "Get ready to get off at $stop"
    fun goArriving(name: String): String = if (isSpanish) "Estás llegando a $name" else "You are arriving at $name"
    fun goArrivedAt(name: String): String = if (isSpanish) "Has llegado a $name" else "You have arrived at $name"
    fun arriveAt(hm: String): String = if (isSpanish) "Llegar $hm" else "Arrive $hm"
    fun noServicesToday(name: String): String = if (isSpanish) "No hay servicios hoy en $name" else "No services running today in $name"
    fun couldNotLoad(name: String): String = if (isSpanish) "No se pudo cargar $name" else "Could not load $name"
    fun mapSavedOffline(size: String): String = if (isSpanish) "Mapa guardado sin conexión · $size" else "Map saved offline · $size"
    fun savingOfflineProgress(percent: Int): String =
        if (isSpanish) "Guardando mapa sin conexión · $percent%" else "Saving map for offline use · $percent%"
    fun goDoneWord(): String = if (isSpanish) "Listo" else "Done"
    fun goDeparts(): String = if (isSpanish) "sale" else "departs"
    fun goNowUpper(): String = if (isSpanish) "AHORA" else "NOW"
    fun goStartWord(): String = if (isSpanish) "Inicio" else "Start"
    fun goToPlace(name: String): String = if (isSpanish) "a $name" else "to $name"
    fun walkDistance(meters: Double): String {
        if (meters < 1000.0) {
            val m = if (meters < 50.0) meters.roundToInt().coerceAtLeast(1)
            else ((meters / 10.0).roundToInt() * 10).coerceAtLeast(1)
            return "$m m"
        }
        val tenths = (meters / 100.0).roundToInt()
        val whole = tenths / 10
        val frac = tenths % 10
        return if (isSpanish) "$whole,$frac km" else "$whole.$frac km"
    }
    fun goWalkDistanceTarget(distance: String, stop: String): String =
        if (isSpanish) "Camina $distance hasta $stop" else "Walk $distance to $stop"
    fun goRelativeDirection(relativeDegrees: Double): String = when (walkTurn(relativeDegrees)) {
        WalkTurn.AHEAD -> if (isSpanish) "Todo recto" else "Straight ahead"
        WalkTurn.SLIGHT_RIGHT -> if (isSpanish) "Ligeramente a la derecha" else "Bear right"
        WalkTurn.RIGHT -> if (isSpanish) "Gira a la derecha" else "Turn right"
        WalkTurn.BEHIND -> if (isSpanish) "A tu espalda" else "Behind you"
        WalkTurn.LEFT -> if (isSpanish) "Gira a la izquierda" else "Turn left"
        WalkTurn.SLIGHT_LEFT -> if (isSpanish) "Ligeramente a la izquierda" else "Bear left"
    }
    fun goHeadCompass(bearingDegrees: Double): String {
        val idx = compassPointIndex(bearingDegrees)
        val dirsEn = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
        val dirsEs = listOf("el norte", "el noreste", "el este", "el sureste", "el sur", "el suroeste", "el oeste", "el noroeste")
        return if (isSpanish) "Avanza hacia ${dirsEs[idx]}" else "Head ${dirsEn[idx]}"
    }
    fun goAtStop(name: String): String = if (isSpanish) "Estás en $name" else "You're at $name"
    fun goAtStopTitle(): String = if (isSpanish) "En la parada" else "At the stop"
    fun goArrowToStop(stop: String): String =
        if (isSpanish) "Dirección a $stop" else "Direction to $stop"
    fun tripTitle(destination: String): String = when {
        destination.isBlank() -> if (isSpanish) "Viaje en Organic Buses" else "Organic Buses trip"
        isSpanish -> "Viaje en Organic Buses a $destination"
        else -> "Organic Buses trip to $destination"
    }
    fun fromLabel(name: String): String = if (isSpanish) "Desde: $name" else "From: $name"
    fun noRegionsMatch(query: String): String = if (isSpanish) "No hay regiones para \"$query\"" else "No regions match \"$query\""
    fun crowdingLine(label: String, reports: Int): String =
        if (isSpanish) "Ocupación: $label · $reports recientes" else "Crowding: $label · $reports recent"
    fun reminderSet(hm: String): String = if (isSpanish) "Recordatorio activado · sale $hm" else "Reminder set · departs $hm"
    fun remindNow(hm: String): String = if (isSpanish) "Recordar ahora · sale $hm" else "Remind me now · departs $hm"
    fun remindBefore(hm: String): String = if (isSpanish) "Recordarme 5 min antes · sale $hm" else "Remind me 5 min before · departs $hm"
    fun timeToLeaveFor(destination: String): String = if (isSpanish) "Hora de salir para $destination" else "Time to leave for $destination"
    fun tripDepartsAt(hm: String): String =
        if (isSpanish) "Tu viaje sale a las $hm. Abre Organic Buses para iniciar GO." else "Your trip departs at $hm. Open Organic Buses to start GO."
    fun viewAllAlerts(count: Int): String = if (isSpanish) "Ver las $count alertas" else "View all $count alerts"
    fun serviceAlertRoute(label: String): String = if (isSpanish) "Alerta de servicio: Ruta $label" else "Service alert: Route $label"
    fun serviceAlertRoutes(labels: String): String = if (isSpanish) "Alerta de servicio: Rutas $labels" else "Service alert: Routes $labels"
    fun serviceAlertStop(label: String): String = if (isSpanish) "Alerta de servicio: Parada $label" else "Service alert: Stop $label"
    fun serviceAlertStops(labels: String): String = if (isSpanish) "Alerta de servicio: Paradas $labels" else "Service alert: Stops $labels"
    fun favouriteRouteAlertFallback(): String =
        if (isSpanish) "Una alerta de servicio afecta a tu ruta favorita." else "A service alert affects your favourite route."
    fun favouriteStopAlertFallback(): String =
        if (isSpanish) "Una alerta de servicio afecta a tu parada favorita." else "A service alert affects your favourite stop."
    fun modeLabel(label: String): String {
        if (!isSpanish) return label
        return when (label) {
            "Bus" -> "Autobús"
            "Tram" -> "Tranvía"
            "Metro" -> "Metro"
            "Train" -> "Tren"
            "Rail" -> "Ferrocarril"
            "Ferry" -> "Ferri"
            "Cable tram" -> "Tranvía aéreo"
            "Funicular" -> "Funicular"
            "Other" -> "Otro"
            else -> label
        }
    }
}

internal val EnglishStrings = AppStrings(
    languageTag = "en",
    whereTo = "Where to?",
    searchStopsRoutes = "Search stops and routes",
    clearSearch = "Clear search",
    alertsButton = "Alerts",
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
    back = "Back",
    goYourTrip = "Your trip",
    goKeepOpen = "Keep this screen open for live countdowns. Get-off alerts also appear as notifications where allowed.",
    goTransfer = "TRANSFER",
    goWalking = "WALKING",
    goOnBoard = "ON BOARD",
    goDone = "DONE",
    goNextUp = "NEXT UP",
    howBusy = "How busy is this route?",
    seats = "Seats",
    standing = "Standing",
    packed = "Packed",
    thanksReporting = "Thanks for reporting!",
    fare = "Fare",
    serviceAlerts = "Service alerts",
    noActiveAlerts = "No active service alerts for this region",
    noLiveVehicles = "No live vehicles right now",
    openRoute = "Open route",
    backToTrips = "Back to trips",
    cancel = "Cancel",
    chooseRegion = "Choose region",
    destination = "Destination",
    leaveNow = "Leave now",
    arriveBy1h = "Arrive by +1 hr",
    findingRoutes = "Finding routes...",
    hide = "Hide",
    show = "Show",
    hideInactive = "Hide inactive lines",
    showInactive = "Show inactive lines",
    install = "Install",
    live = "Live",
    liveTrip = "Live trip",
    liveProxy = "Live vehicle proxy (optional)",
    nearbyStops = "Nearby stops",
    nearYou = "Near you",
    pickStartStop = "Pick start stop",
    pinStop = "Pin stop",
    removePinnedStop = "Remove pinned stop",
    resetNearYou = "Reset to near you",
    routes = "Routes",
    save = "Save",
    searchCityRegionCountry = "Search city, region or country",
    searchRegions = "Search regions",
    stops = "Stops",
    tapForTripDetails = "Tap for step-by-step trip details",
    tapToViewAlert = "Tap to view alert",
    timetablesOnly = "Timetables only",
    tripSteps = "Trip steps",
    useMyLocation = "Use my location",
    useNearLocation = "Use near your location",
    pasteApiKey = "Paste API key",
    region = "Region",
    locationUnavailable = "Location unavailable, using city centre",
    noDepartures3h = "No departures in the next 3 hours",
    noOperatorsCity = "No operators in this city",
    noRegionsCountry = "No regions in this country",
    noRoutesTime = "No routes found for that time",
    noRoutesNow = "No routes found to this stop right now",
    noRoutesStops = "No routes or stops found",
    noServiceNow = "No service right now",
    noUpcomingNearby = "No upcoming departures nearby",
    serviceAlert = "Service alert",
    unknownEffect = "Unknown effect",
    bikeShare = "Bike share",
    goTripGuidance = "Trip guidance",
    goGetOffSoon = "Get off soon",
    goTimeToLeave = "Time to leave",
    goAlmostThere = "Almost there",
    liveBuses = "Live buses · timetables",
    liveBusesProxy = "Live buses via proxy · timetables",
    liveBusesKey = "Live buses need API key · timetables",
    liveProxyAvailable = "Live proxy available · timetables",
    liveKeyNeeded = "Live buses here need a free API key",
    liveProxyDescription = "Cloudflare Worker for live bus dots in Auckland, Wellington and Christchurch",
    liveMapUnpublished = "Live vehicle map not published here · trip planner uses realtime where available",
    offlineMapError = "Offline map: ",
    savingOfflineDots = "Saving map for offline use…",
    couldNotReachHorizons = "Could not reach horizons.dynamis.live",
    nearCityCentre = "Near Palmerston North city centre",
    shareTripLink = "Share trip link",
    dueLive = "due · live",
    minutesLive = "minutes · live",
    addFavourite = "Add favourite",
    removeFavourite = "Remove favourite",
)

internal val SpanishStrings = AppStrings(
    languageTag = "es",
    whereTo = "¿A dónde?",
    searchStopsRoutes = "Buscar paradas y rutas",
    clearSearch = "Borrar búsqueda",
    alertsButton = "Alertas",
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
    back = "Atrás",
    goYourTrip = "Tu viaje",
    goKeepOpen = "Mantén esta pantalla abierta para las cuentas regresivas en vivo. Los avisos para bajarte también aparecen como notificaciones si se permiten.",
    goTransfer = "TRANSBORDO",
    goWalking = "CAMINANDO",
    goOnBoard = "A BORDO",
    goDone = "LISTO",
    goNextUp = "PRÓXIMO",
    howBusy = "¿Qué tan lleno está este recorrido?",
    seats = "Asientos",
    standing = "De pie",
    packed = "Lleno",
    thanksReporting = "¡Gracias por informar!",
    fare = "Tarifa",
    serviceAlerts = "Alertas del servicio",
    noActiveAlerts = "No hay alertas activas para esta región",
    noLiveVehicles = "No hay vehículos en vivo ahora",
    openRoute = "Abrir ruta",
    backToTrips = "Volver a viajes",
    cancel = "Cancelar",
    chooseRegion = "Elegir región",
    destination = "Destino",
    leaveNow = "Salir ahora",
    arriveBy1h = "Llegar antes de +1 h",
    findingRoutes = "Buscando rutas...",
    hide = "Ocultar",
    show = "Mostrar",
    hideInactive = "Ocultar líneas inactivas",
    showInactive = "Mostrar líneas inactivas",
    install = "Instalar",
    live = "En vivo",
    liveTrip = "Viaje en vivo",
    liveProxy = "Proxy de vehículos en vivo (opcional)",
    nearbyStops = "Paradas cercanas",
    nearYou = "Cerca de ti",
    pickStartStop = "Elegir parada inicial",
    pinStop = "Fijar parada",
    removePinnedStop = "Quitar parada fijada",
    resetNearYou = "Restablecer a cerca de ti",
    routes = "Rutas",
    save = "Guardar",
    searchCityRegionCountry = "Buscar ciudad, región o país",
    searchRegions = "Buscar regiones",
    stops = "Paradas",
    tapForTripDetails = "Toca para ver el viaje paso a paso",
    tapToViewAlert = "Toca para ver la alerta",
    timetablesOnly = "Solo horarios",
    tripSteps = "Pasos del viaje",
    useMyLocation = "Usar mi ubicación",
    useNearLocation = "Usar cerca de tu ubicación",
    pasteApiKey = "Pegar clave API",
    region = "Región",
    locationUnavailable = "Ubicación no disponible; usando el centro",
    noDepartures3h = "No hay salidas en las próximas 3 horas",
    noOperatorsCity = "No hay operadores en esta ciudad",
    noRegionsCountry = "No hay regiones en este país",
    noRoutesTime = "No se encontraron rutas para esa hora",
    noRoutesNow = "No se encontraron rutas a esta parada ahora",
    noRoutesStops = "No se encontraron rutas ni paradas",
    noServiceNow = "Sin servicio ahora",
    noUpcomingNearby = "No hay salidas cercanas próximas",
    serviceAlert = "Alerta del servicio",
    unknownEffect = "Efecto desconocido",
    bikeShare = "Bicicletas compartidas",
    goTripGuidance = "Guía del viaje",
    goGetOffSoon = "Bájate pronto",
    goTimeToLeave = "Es hora de salir",
    goAlmostThere = "Casi llegas",
    liveBuses = "Autobuses en vivo · horarios",
    liveBusesProxy = "Autobuses en vivo vía proxy · horarios",
    liveBusesKey = "Autobuses en vivo requieren clave API · horarios",
    liveProxyAvailable = "Proxy en vivo disponible · horarios",
    liveKeyNeeded = "Los autobuses en vivo aquí requieren una clave API gratuita",
    liveProxyDescription = "Worker de Cloudflare para autobuses en vivo en Auckland, Wellington y Christchurch",
    liveMapUnpublished = "Mapa de vehículos en vivo no publicado aquí · el planificador usa tiempo real cuando está disponible",
    offlineMapError = "Mapa sin conexión: ",
    savingOfflineDots = "Guardando mapa para uso sin conexión…",
    couldNotReachHorizons = "No se pudo conectar con horizons.dynamis.live",
    nearCityCentre = "Cerca del centro de Palmerston North",
    shareTripLink = "Compartir enlace del viaje",
    dueLive = "ya · en vivo",
    minutesLive = "minutos · en vivo",
    addFavourite = "Añadir a favoritos",
    removeFavourite = "Quitar de favoritos",
)

internal fun appStringsFor(languageTag: String?): AppStrings {
    val tag = languageTag?.lowercase().orEmpty()
    return if (tag.startsWith("es")) SpanishStrings else EnglishStrings
}

internal val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
