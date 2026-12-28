package eu.org.blake7.organicbuses.core

import io.ktor.http.encodeURLQueryComponent

actual fun platformFeedUrl(url: String): String {
    if (url.startsWith(DEFAULT_LIVE_PROXY_URL)) return url
    return DEFAULT_LIVE_PROXY_URL + "/feed?url=" + url.encodeURLQueryComponent()
}
