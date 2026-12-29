package eu.org.blake7.organicbuses

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalizationTest {
    @Test
    fun resolvesSpanishAndFallsBackToEnglish() {
        assertEquals("es", appStringsFor("es-NZ").languageTag)
        assertEquals("¿A dónde?", appStringsFor("es").whereTo)
        assertEquals("en", appStringsFor("en-GB").languageTag)
        assertEquals("Where to?", appStringsFor(null).whereTo)
        assertEquals("Where to?", appStringsFor("fr").whereTo)
    }

    @Test
    fun formatsDynamicStringsPerLanguage() {
        assertEquals("To Cairns", EnglishStrings.toDestination("Cairns"))
        assertEquals("A Cairns", SpanishStrings.toDestination("Cairns"))
        assertEquals("Direction 2", EnglishStrings.directionNumber(2))
        assertEquals("Dirección 2", SpanishStrings.directionNumber(2))
        assertEquals("Board 107 toward Terrace End", EnglishStrings.boardToward("107", "Terrace End"))
        assertEquals("Tomar 107 hacia Terrace End", SpanishStrings.boardToward("107", "Terrace End"))
        assertEquals("Caminar 5 min", SpanishStrings.walkMinutes(5))
        assertEquals("Bajarse en Main St", SpanishStrings.getOffAt("Main St"))
        assertEquals("Salir en 5 min", SpanishStrings.goLeaveIn(5))
        assertEquals("Viaja en 107", SpanishStrings.goRide("107"))
        assertEquals("Ride 107", EnglishStrings.goRide("107"))
        assertEquals("No services running today in Cairns", EnglishStrings.noServicesToday("Cairns"))
        assertEquals("No hay servicios hoy en Cairns", SpanishStrings.noServicesToday("Cairns"))
        assertEquals("Mapa guardado sin conexión · 2 MB", SpanishStrings.mapSavedOffline("2 MB"))
        assertEquals("Autobús", SpanishStrings.modeLabel("Bus"))
        assertEquals("Bus", EnglishStrings.modeLabel("Bus"))
        assertEquals("Recordarme 5 min antes · sale 08:15", SpanishStrings.remindBefore("08:15"))
        assertEquals("Viaje en Organic Buses a Cairns", SpanishStrings.tripTitle("Cairns"))
        assertEquals("Organic Buses trip", EnglishStrings.tripTitle(""))
        assertEquals("Alerta de servicio: Ruta 107", SpanishStrings.serviceAlertRoute("107"))
        assertEquals("Una alerta de servicio afecta a tu parada favorita.", SpanishStrings.favouriteStopAlertFallback())
    }

    @Test
    fun allLocalizedFieldsAreNonBlank() {
        for (strings in listOf(EnglishStrings, SpanishStrings)) {
            val fields = listOf(
                strings.whereTo, strings.searchStopsRoutes, strings.clearSearch, strings.alertsButton, strings.mapStyle, strings.recenterMap,
                strings.nearbyStopsFollow, strings.pinned, strings.showNearbyLines, strings.hidePanelForMap,
                strings.favourite, strings.stop, strings.startTripGo, strings.share, strings.endTrip,
                strings.searchStartStop, strings.pinnedDepartures, strings.nearbyDepartures,
                strings.nearbyLabel, strings.noUpcomingDepartures, strings.liveLabel, strings.nowLabel,
                strings.minLabel, strings.back, strings.goYourTrip, strings.goKeepOpen,
                strings.backToTrips, strings.cancel, strings.chooseRegion, strings.destination,
                strings.leaveNow, strings.arriveBy1h, strings.findingRoutes, strings.hide,
                strings.show, strings.hideInactive, strings.showInactive, strings.install,
                strings.live, strings.liveTrip, strings.liveProxy, strings.nearbyStops,
                strings.nearYou, strings.pickStartStop, strings.pinStop, strings.removePinnedStop,
                strings.resetNearYou, strings.routes, strings.save, strings.searchCityRegionCountry,
                strings.searchRegions, strings.stops, strings.tapForTripDetails, strings.tapToViewAlert,
                strings.timetablesOnly, strings.tripSteps, strings.useMyLocation, strings.useNearLocation,
                strings.pasteApiKey, strings.region, strings.locationUnavailable, strings.noDepartures3h,
                strings.noOperatorsCity, strings.noRegionsCountry, strings.noRoutesTime,
                strings.noRoutesNow, strings.noRoutesStops, strings.noServiceNow, strings.noUpcomingNearby,
                strings.serviceAlert, strings.unknownEffect, strings.bikeShare, strings.goTripGuidance,
                strings.goGetOffSoon, strings.goTimeToLeave, strings.goAlmostThere, strings.addFavourite, strings.removeFavourite, strings.liveBuses, strings.liveBusesProxy, strings.liveBusesKey, strings.liveProxyAvailable, strings.liveKeyNeeded, strings.liveProxyDescription, strings.liveMapUnpublished, strings.offlineMapError, strings.savingOfflineDots, strings.couldNotReachHorizons, strings.nearCityCentre, strings.shareTripLink, strings.dueLive, strings.minutesLive,
                strings.goTransfer, strings.goWalking, strings.goOnBoard, strings.goDone,
                strings.goNextUp, strings.howBusy, strings.seats, strings.standing,
                strings.packed, strings.thanksReporting, strings.fare, strings.serviceAlerts,
                strings.noActiveAlerts, strings.noLiveVehicles, strings.openRoute,
            )
            assertTrue(fields.all { it.isNotBlank() }, "blank string in ${strings.languageTag}")
        }
    }
}
