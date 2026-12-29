package eu.org.blake7.organicbuses

import eu.org.blake7.organicbuses.core.timeToSeconds
import kotlin.math.ceil

internal data class UiLeg(
    val mode: String,
    val routeShortName: String,
    val headsign: String,
    val colorHex: String,
    val textColorHex: String,
    val fromName: String,
    val toName: String,
    val startHm: String,
    val endHm: String,
    val durationMin: Int,
    val realTime: Boolean,
    val fromLat: Double? = null,
    val fromLon: Double? = null,
    val toLat: Double? = null,
    val toLon: Double? = null,
)

internal data class UiJourney(
    val startHm: String,
    val arriveHm: String,
    val durationMin: Int,
    val live: Boolean,
    val legs: List<UiLeg>,
    val localRouteId: String? = null,
)

internal enum class GoPhase { WAIT, WALK, RIDE, ARRIVED }

internal data class GoWindow(val leg: UiLeg, val startSecs: Int, val endSecs: Int)

internal data class GoSession(
    val trip: UiJourney,
    val dayBaseEpoch: Long,
    val startedAtEpoch: Long,
)

internal fun startGoSession(trip: UiJourney, nowEpochSeconds: Long, nowSecondsOfDay: Int): GoSession =
    GoSession(trip, nowEpochSeconds - nowSecondsOfDay, nowEpochSeconds)

internal data class GoStatus(
    val phase: GoPhase,
    val legIndex: Int,
    val legsDone: Int,
    val title: String,
    val detail: String,
    val secondsUntil: Int,
    val minutesUntil: Int,
    val windows: List<GoWindow>,
    val currentWindow: GoWindow?,
) {
    val currentLeg: UiLeg? get() = currentWindow?.leg
}

private const val DAY_SECS = 24 * 3600

/** Resolve trip-local HH:mm times onto a timeline anchored near [nowSecs]. */
internal fun goWindows(journey: UiJourney, nowSecs: Int): List<GoWindow> {
    if (journey.legs.isEmpty()) return emptyList()
    val firstRaw = timeToSeconds(journey.legs.first().startHm) ?: timeToSeconds(journey.startHm)
    val cursorStart = if (firstRaw == null) {
        nowSecs
    } else {
        var v = firstRaw
        while (v < nowSecs - 2 * 3600) v += DAY_SECS
        while (v > nowSecs + 26 * 3600) v -= DAY_SECS
        v
    }
    var cursor = cursorStart
    val out = ArrayList<GoWindow>(journey.legs.size)
    for (leg in journey.legs) {
        val rawStart = timeToSeconds(leg.startHm)
        val rawEnd = timeToSeconds(leg.endHm)
        val start = if (rawStart == null) {
            cursor
        } else {
            var v = rawStart
            while (v < cursor - 120) v += DAY_SECS
            v
        }
        var end = if (rawEnd == null) {
            start + leg.durationMin.coerceAtLeast(1) * 60
        } else {
            var v = rawEnd
            while (v < start) v += DAY_SECS
            v
        }
        if (end <= start) end = start + leg.durationMin.coerceAtLeast(1) * 60
        out.add(GoWindow(leg, start, end))
        cursor = end
    }
    return out
}

internal fun goStatus(journey: UiJourney, nowSecs: Int, strings: AppStrings = EnglishStrings): GoStatus =
    statusForWindows(goWindows(journey, nowSecs), nowSecs, strings)

/** Live status for an active GO session; [nowEpoch] can cross midnight safely. */
internal fun goStatus(session: GoSession, nowEpoch: Long, strings: AppStrings = EnglishStrings): GoStatus {
    val anchorSecs = (session.startedAtEpoch - session.dayBaseEpoch).toInt()
    val nowSecs = (nowEpoch - session.dayBaseEpoch).toInt()
    return statusForWindows(goWindows(session.trip, anchorSecs), nowSecs, strings)
}

private fun statusForWindows(windows: List<GoWindow>, nowSecs: Int, strings: AppStrings): GoStatus {
    if (windows.isEmpty()) {
        return GoStatus(
            phase = GoPhase.ARRIVED,
            legIndex = 0,
            legsDone = 0,
            title = strings.goNoStepsTitle(),
            detail = strings.goNoStepsDetail(),
            secondsUntil = 0,
            minutesUntil = 0,
            windows = windows,
            currentWindow = null,
        )
    }
    var done = 0
    while (done < windows.size && windows[done].endSecs <= nowSecs) done++
    if (done >= windows.size) {
        val last = windows.last()
        return GoStatus(
            phase = GoPhase.ARRIVED,
            legIndex = windows.lastIndex,
            legsDone = windows.size,
            title = strings.goArrivedTitle(),
            detail = strings.goReached(last.leg.toName.ifBlank { strings.goYourDestination() }),
            secondsUntil = 0,
            minutesUntil = 0,
            windows = windows,
            currentWindow = last,
        )
    }
    val idx = done
    val w = windows[idx]
    val leg = w.leg
    val isWalk = leg.mode == "WALK"
    if (nowSecs < w.startSecs) {
        val secs = w.startSecs - nowSecs
        val mins = ceil(secs / 60.0).toInt().coerceAtLeast(0)
        val first = idx == 0
        val title = when {
            secs <= 30 -> if (first) strings.goLeaveNow() else strings.goBoardNow()
            secs >= 3600 && leg.startHm.isNotBlank() -> if (first) strings.goLeaveAt(leg.startHm) else strings.goBoardAt(leg.startHm)
            first -> strings.goLeaveIn(mins)
            else -> strings.goWait(mins)
        }
        val detail = when {
            isWalk -> strings.goWalkToMin(leg.durationMin, leg.toName.ifBlank { strings.goStopWord() })
            first -> strings.goBoardRouteAt(leg.routeShortName.ifBlank { strings.goBusWord() }, leg.fromName.ifBlank { strings.goYourStop() })
            else -> strings.goThenBoard(leg.routeShortName.ifBlank { strings.goBusWord() }, leg.fromName.ifBlank { strings.goTheStop() })
        }
        return GoStatus(GoPhase.WAIT, idx, done, title, detail, secs, mins, windows, w)
    }
    if (isWalk) {
        val secs = w.endSecs - nowSecs
        val mins = ceil(secs / 60.0).toInt().coerceAtLeast(0)
        val title = if (leg.toName.isBlank()) strings.goWalkTitle() else strings.goWalkTo(leg.toName)
        return GoStatus(
            phase = GoPhase.WALK,
            legIndex = idx,
            legsDone = done,
            title = title,
            detail = strings.goWalkDetail(leg.durationMin, leg.endHm.ifBlank { strings.goShortly() }),
            secondsUntil = secs,
            minutesUntil = mins,
            windows = windows,
            currentWindow = w,
        )
    }
    val secs = w.endSecs - nowSecs
    val mins = ceil(secs / 60.0).toInt().coerceAtLeast(0)
    return GoStatus(
        phase = GoPhase.RIDE,
        legIndex = idx,
        legsDone = done,
        title = strings.goRide(leg.routeShortName.ifBlank { strings.goBusWord() }),
        detail = if (leg.toName.isBlank()) strings.goStayOn() else strings.goGetOffAt(leg.toName),
        secondsUntil = secs,
        minutesUntil = mins,
        windows = windows,
        currentWindow = w,
    )
}

/**
 * Seconds from now to schedule a reminder [leadSeconds] before the next occurrence of [startHm].
 * Trips already within the lead window fire shortly (5 seconds); invalid times return null.
 */
internal fun reminderDelaySeconds(startHm: String, nowSecs: Int, leadSeconds: Int = 300): Int? {
    val start = timeToSeconds(startHm) ?: return null
    var target = start
    while (target < nowSecs - 30) target += DAY_SECS
    val delay = target - nowSecs - leadSeconds
    return if (delay <= 0) 5 else delay
}
