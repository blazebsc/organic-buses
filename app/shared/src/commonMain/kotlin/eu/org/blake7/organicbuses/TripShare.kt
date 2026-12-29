package eu.org.blake7.organicbuses

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val SHARE_BASE_URL = "https://buses.blake7.eu.org/"

private fun escapeShareField(value: String): String = buildString(value.length) {
    for (ch in value) {
        when (ch) {
            '%' -> append("%25")
            '|' -> append("%7C")
            '\n' -> append("%0A")
            '\r' -> append("%0D")
            else -> append(ch)
        }
    }
}

private fun unescapeShareField(value: String): String {
    val out = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
        if (value[i] == '%' && i + 2 < value.length) {
            val code = value.substring(i + 1, i + 3).toIntOrNull(16)
            if (code != null) {
                out.append(code.toChar())
                i += 3
                continue
            }
        }
        out.append(value[i])
        i++
    }
    return out.toString()
}

private fun queryEncode(value: String): String = buildString(value.length) {
    val hex = "0123456789ABCDEF"
    for (byte in value.encodeToByteArray()) {
        val c = byte.toInt() and 0xFF
        val ch = c.toChar()
        if ((c in 'a'.code..'z'.code) || (c in 'A'.code..'Z'.code) || (c in '0'.code..'9'.code) ||
            ch == '-' || ch == '_' || ch == '.' || ch == '~'
        ) {
            append(ch)
        } else {
            append('%')
            append(hex[c shr 4])
            append(hex[c and 15])
        }
    }
}

@OptIn(ExperimentalEncodingApi::class)
internal fun encodeSharedTrip(journey: UiJourney): String {
    val lines = buildList {
        add("v1")
        add(
            listOf(
                journey.startHm,
                journey.arriveHm,
                journey.durationMin.toString(),
                if (journey.live) "1" else "0",
                journey.localRouteId.orEmpty(),
            ).joinToString("|") { escapeShareField(it) },
        )
        journey.legs.forEach { leg ->
            val fields = mutableListOf(
                leg.mode,
                leg.routeShortName,
                leg.headsign,
                leg.colorHex,
                leg.textColorHex,
                leg.fromName,
                leg.toName,
                leg.startHm,
                leg.endHm,
                leg.durationMin.toString(),
                if (leg.realTime) "1" else "0",
            )
            if (leg.fromLat != null || leg.fromLon != null || leg.toLat != null || leg.toLon != null) {
                fields += listOf(
                    leg.fromLat?.toString().orEmpty(),
                    leg.fromLon?.toString().orEmpty(),
                    leg.toLat?.toString().orEmpty(),
                    leg.toLon?.toString().orEmpty(),
                )
            }
            add(fields.joinToString("|") { escapeShareField(it) })
        }
    }
    return Base64.UrlSafe.encode(lines.joinToString("\n").encodeToByteArray()).trimEnd('=')
}

@OptIn(ExperimentalEncodingApi::class)
internal fun decodeSharedTrip(token: String): UiJourney? {
    val trimmed = token.trim()
    if (trimmed.isEmpty()) return null
    return try {
        val padded = trimmed + "=".repeat((4 - trimmed.length % 4) % 4)
        val raw = Base64.UrlSafe.decode(padded).decodeToString()
        val lines = raw.split('\n')
        if (lines.firstOrNull() != "v1" || lines.size < 2) return null
        val fields = lines[1].split('|').map(::unescapeShareField)
        if (fields.size != 5) return null
        val durationMin = fields[2].toIntOrNull() ?: return null
        val legs = ArrayList<UiLeg>()
        for (line in lines.drop(2)) {
            if (line.isNotEmpty()) {
                val leg = line.split('|').map(::unescapeShareField)
                if (leg.size != 11 && leg.size != 15) return null
                legs += UiLeg(
                    mode = leg[0],
                    routeShortName = leg[1],
                    headsign = leg[2],
                    colorHex = leg[3],
                    textColorHex = leg[4],
                    fromName = leg[5],
                    toName = leg[6],
                    startHm = leg[7],
                    endHm = leg[8],
                    durationMin = leg[9].toIntOrNull() ?: return null,
                    realTime = leg[10] == "1",
                    fromLat = leg.getOrNull(11)?.toDoubleOrNull(),
                    fromLon = leg.getOrNull(12)?.toDoubleOrNull(),
                    toLat = leg.getOrNull(13)?.toDoubleOrNull(),
                    toLon = leg.getOrNull(14)?.toDoubleOrNull(),
                )
            }
        }
        if (legs.isEmpty()) return null
        UiJourney(
            startHm = fields[0],
            arriveHm = fields[1],
            durationMin = durationMin,
            live = fields[3] == "1",
            legs = legs,
            localRouteId = fields[4].ifBlank { null },
        )
    } catch (_: Throwable) {
        null
    }
}

internal fun buildTripShareUrl(
    regionId: String,
    destinationId: String?,
    journey: UiJourney,
): String {
    val params = ArrayList<String>(3)
    params += "region=${queryEncode(regionId)}"
    destinationId?.takeIf { it.isNotBlank() }?.let { params += "dest=${queryEncode(it)}" }
    params += "trip=${encodeSharedTrip(journey)}"
    return SHARE_BASE_URL + "?" + params.joinToString("&")
}

internal fun tripShareSummary(
    journey: UiJourney,
    destinationName: String,
    strings: AppStrings = EnglishStrings,
): String {
    val routes = journey.legs
        .filter { it.mode != "WALK" }
        .joinToString(" → ") { leg -> leg.routeShortName.ifBlank { leg.headsign } }
    return listOf(
        if (destinationName.isNotBlank()) strings.toDestination(destinationName) else "",
        "${journey.startHm}–${journey.arriveHm}",
        "${journey.durationMin} ${strings.minLabel}",
        routes,
    ).filter { it.isNotBlank() }.joinToString(" · ")
}
