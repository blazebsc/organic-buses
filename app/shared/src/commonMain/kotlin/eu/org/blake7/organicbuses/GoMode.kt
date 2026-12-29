package eu.org.blake7.organicbuses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.org.blake7.organicbuses.core.LatLon

private val GoPanelBg = Color(0xFF10161D)
private val GoHeroBg = Color(0xFF13241B)

@Composable
internal fun GoModeOverlay(
    session: GoSession,
    destinationName: String,
    nowEpoch: Long,
    userLocation: LatLon? = null,
    userHeading: Float? = null,
    onClose: () -> Unit,
    onShare: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val status = remember(session, nowEpoch) { goStatus(session, nowEpoch, strings) }
    val guidance = remember(status.phase, status.legIndex, userLocation, userHeading, session) {
        userLocation?.let { goWalkGuidance(it, status, userHeading) }
    }
    var alertMessage by remember(session) { mutableStateOf<String?>(null) }
    val notified = remember(session) { HashSet<String>() }
    val tripEndEpoch = remember(session, status.windows) {
        status.windows.lastOrNull()?.let { session.dayBaseEpoch + it.endSecs } ?: (session.startedAtEpoch + 3600)
    }
    LaunchedEffect(status.phase, status.title, status.detail, destinationName, tripEndEpoch) {
        platformUpdateTripLiveActivity(
            title = status.title,
            detail = status.detail,
            destination = destinationName,
            endsAtEpoch = tripEndEpoch,
            active = true,
        )
    }
    DisposableEffect(session) {
        onDispose {
            platformUpdateTripLiveActivity("", "", destinationName, 0, false)
        }
    }

    LaunchedEffect(session, nowEpoch) {
        val s = status
        when {
            s.phase == GoPhase.RIDE && s.secondsUntil in 0..120 &&
                notified.add("getoff-${s.legIndex}") -> {
                val stop = s.currentLeg?.toName.orEmpty().ifBlank { destinationName }
                val msg = strings.goGetReadyGetOff(stop)
                alertMessage = msg
                platformNotifyTripAlert(strings.goGetOffSoon, msg)
            }
            s.phase == GoPhase.WAIT && s.legIndex == 0 && s.secondsUntil in 0..60 &&
                notified.add("leave") -> {
                alertMessage = s.detail
                platformNotifyTripAlert(strings.goTimeToLeave, s.detail)
            }
            s.phase == GoPhase.WALK && s.legIndex == s.windows.lastIndex && s.secondsUntil in 0..90 &&
                notified.add("arrive") -> {
                val name = destinationName.ifBlank { s.currentLeg?.toName.orEmpty() }
                val msg = strings.goArriving(name)
                alertMessage = msg
                platformNotifyTripAlert(strings.goAlmostThere, msg)
            }
            s.phase == GoPhase.ARRIVED && notified.add("done") -> {
                val name = destinationName.ifBlank { s.currentLeg?.toName.orEmpty() }
                alertMessage = strings.goArrivedAt(name)
            }
        }
    }

    val atStopTarget = guidance?.takeIf { it.target.isBoardingStop && it.distanceMeters <= 25.0 }?.target
    LaunchedEffect(session, atStopTarget, status.legIndex) {
        if (atStopTarget != null && notified.add("atstop-${status.legIndex}")) {
            val name = atStopTarget.name.ifBlank { strings.goStopWord() }
            val msg = strings.goAtStop(name)
            alertMessage = msg
            platformNotifyTripAlert(strings.goAtStopTitle(), msg)
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0F14)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("GO", color = Color(0xFF35C46B), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Text(
                        if (destinationName.isNotBlank()) strings.toDestination(destinationName) else strings.goTripGuidance,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                    )
                }
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onShare() },
                    shape = RoundedCornerShape(12.dp),
                    color = GoPanelBg,
                ) {
                    Text(
                        strings.share,
                        color = Color(0xFF7FD4FF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClose() },
                    shape = RoundedCornerShape(12.dp),
                    color = GoPanelBg,
                ) {
                    Text(
                        strings.endTrip,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(GoHeroBg)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (status.phase) {
                                    GoPhase.WAIT -> if (status.legIndex == 0) strings.goNextUp else strings.goTransfer
                                    GoPhase.WALK -> strings.goWalking
                                    GoPhase.RIDE -> strings.goOnBoard
                                    GoPhase.ARRIVED -> strings.goDone
                                },
                                color = Color(0xFF7FE3A5),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                            )
                            Text(
                                status.title,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                            )
                        }
                        if (status.phase == GoPhase.ARRIVED) {
                            Text(strings.goDoneWord(), color = Color(0xFF35C46B), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        } else {
                            val clock = status.currentLeg?.startHm.orEmpty()
                            if (status.phase == GoPhase.WAIT && status.minutesUntil > 60 && clock.isNotBlank()) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        clock,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 28.sp,
                                    )
                                    Text(
                                        strings.goDeparts(),
                                        color = Muted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        status.minutesUntil.toString(),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 34.sp,
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        strings.minLabel,
                                        color = Muted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(status.detail, color = Color(0xFFD7DEE5), fontSize = 14.sp)
                    Spacer(Modifier.size(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GoChip(strings.arriveAt(session.trip.arriveHm.ifBlank { "--:--" }))
                        Spacer(Modifier.width(6.dp))
                        GoChip("${session.trip.durationMin} ${strings.minLabel}")
                        if (session.trip.live) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.Sensors,
                                contentDescription = null,
                                tint = Color(0xFF35C46B),
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(strings.liveLabel, color = Color(0xFF35C46B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                guidance?.let { g ->
                    val stopName = g.target.name.ifBlank { strings.goStopWord() }
                    val atStop = g.target.isBoardingStop && g.distanceMeters <= 25.0
                    val instruction = g.relativeDegrees?.let { strings.goRelativeDirection(it) }
                        ?: strings.goHeadCompass(g.bearingDegrees)
                    Spacer(Modifier.size(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF16232D)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(58.dp).background(Color(0xFF0D141B), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Navigation,
                                contentDescription = strings.goArrowToStop(stopName),
                                tint = Color(0xFF7FD4FF),
                                modifier = Modifier.size(34.dp).rotate(g.arrowRotationDegrees),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (atStop) {
                                    strings.goAtStop(stopName)
                                } else {
                                    strings.goWalkDistanceTarget(strings.walkDistance(g.distanceMeters), stopName)
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Text(
                                instruction,
                                color = Color(0xFF9FE3B8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }

                alertMessage?.let { msg ->
                    Spacer(Modifier.size(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF3A2A12)).padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(msg, color = Color(0xFFFFE0B2), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.size(16.dp))
                Text(
                    strings.goYourTrip,
                    color = Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.size(6.dp))
                status.windows.forEachIndexed { index, window ->
                    val leg = window.leg
                    val done = index < status.legsDone
                    val active = !done && index == status.legIndex && status.phase != GoPhase.ARRIVED
                    GoLegRow(leg = leg, index = index, done = done, active = active)
                    Spacer(Modifier.size(8.dp))
                }
                Text(
                    strings.goKeepOpen,
                    color = Color(0xFF7A8A99),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun GoChip(text: String) {
    Text(
        text,
        color = Color(0xFFCFE8D9),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF20352A))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun GoLegRow(leg: UiLeg, index: Int, done: Boolean, active: Boolean) {
    val isWalk = leg.mode == "WALK"
    val bg = when {
        active -> Color(0xFF16241D)
        done -> Color(0xFF0E141A)
        else -> Color(0xFF111820)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(28.dp).background(
                when {
                    done -> Color(0xFF1B8A4B)
                    active -> Color(0xFF35C46B)
                    else -> Color(0xFF24303B)
                },
                CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (done) "✓" else "${index + 1}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            if (isWalk) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.DirectionsWalk,
                        contentDescription = null,
                        tint = if (done) Muted else Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        LocalAppStrings.current.walkMinutes(leg.durationMin),
                        color = if (done) Muted else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    if (leg.startHm.isNotBlank() || leg.endHm.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${leg.startHm} → ${leg.endHm}",
                            color = Muted,
                            fontSize = 11.sp,
                        )
                    }
                }
                Text(
                    "${leg.fromName.ifBlank { LocalAppStrings.current.goStartWord() }} → ${leg.toName.ifBlank { LocalAppStrings.current.goStopWord().replaceFirstChar { it.uppercase() } }}",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
                val bgColor = brightColor(leg.colorHex)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clip(RoundedCornerShape(6.dp)).background(bgColor)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            leg.routeShortName.ifBlank { LocalAppStrings.current.goBusWord().replaceFirstChar { it.uppercase() } },
                            color = readableText(bgColor),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (leg.headsign.isNotBlank()) LocalAppStrings.current.toward(leg.headsign) else LocalAppStrings.current.goToPlace(leg.toName),
                        color = if (done) Muted else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
                Text(
                    "${leg.startHm} → ${leg.endHm} · ${leg.durationMin} ${LocalAppStrings.current.minLabel}",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    LocalAppStrings.current.boardGetOff(leg.fromName.ifBlank { LocalAppStrings.current.goStopWord() }, leg.toName.ifBlank { LocalAppStrings.current.goYourStop() }),
                    color = Color(0xFFD7DEE5),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (leg.realTime) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 3.dp),
                    ) {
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
        if (active) {
            Text(
                LocalAppStrings.current.goNowUpper(),
                color = Color(0xFF35C46B),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp),
            )
        }
    }
}
