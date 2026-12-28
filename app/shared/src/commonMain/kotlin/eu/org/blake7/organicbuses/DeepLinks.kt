package eu.org.blake7.organicbuses

private fun decodeQueryValue(value: String): String {
    if ('%' !in value && '+' !in value) return value
    val bytes = ArrayList<Byte>(value.length)
    var i = 0
    while (i < value.length) {
        val ch = value[i]
        when {
            ch == '+' -> {
                bytes += ' '.code.toByte()
                i++
            }
            ch == '%' && i + 2 < value.length -> {
                val hex = value.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    bytes += hex.toByte()
                    i += 3
                } else {
                    bytes += ch.code.toByte()
                    i++
                }
            }
            else -> {
                for (b in ch.toString().encodeToByteArray()) bytes += b
                i++
            }
        }
    }
    return bytes.toByteArray().decodeToString()
}

/** Parses web and custom-scheme links: ?region=&route=&stop=&dest=&trip= */
internal fun parseDeepLinkUrl(rawUrl: String?): InitialDeepLink? {
    val raw = rawUrl?.trim().orEmpty()
    val queryStart = raw.indexOf('?')
    if (queryStart < 0) return null
    val query = raw.substring(queryStart + 1).substringBefore('#')
    val params = HashMap<String, String>()
    for (part in query.split('&')) {
        if (part.isEmpty()) continue
        val idx = part.indexOf('=')
        val key = decodeQueryValue(if (idx >= 0) part.substring(0, idx) else part)
        val value = decodeQueryValue(if (idx >= 0) part.substring(idx + 1) else "")
        if (value.isNotBlank()) params[key] = value
    }
    val region = params["region"]?.takeIf { it.isNotBlank() }
    val route = params["route"]?.takeIf { it.isNotBlank() }
    val stop = params["stop"]?.takeIf { it.isNotBlank() }
    val dest = params["dest"]?.takeIf { it.isNotBlank() }
    val trip = params["trip"]?.takeIf { it.isNotBlank() }
    if (region == null && route == null && stop == null && dest == null && trip == null) return null
    return InitialDeepLink(
        regionId = region,
        routeId = route,
        stopId = stop,
        destinationId = dest,
        tripToken = trip,
    )
}
