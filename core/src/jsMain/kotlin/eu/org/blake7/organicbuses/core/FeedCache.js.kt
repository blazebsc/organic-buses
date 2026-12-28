package eu.org.blake7.organicbuses.core

import kotlin.time.Clock

private val webCache = HashMap<String, Pair<Long, ByteArray>>()

actual fun readFeedCache(cacheDir: String, key: String, maxAgeSeconds: Long): ByteArray? {
    val hit = webCache[key] ?: return null
    val age = (Clock.System.now().toEpochMilliseconds() - hit.first) / 1000
    return if (age > maxAgeSeconds) null else hit.second
}

actual fun writeFeedCache(cacheDir: String, key: String, bytes: ByteArray) {
    webCache[key] = Clock.System.now().toEpochMilliseconds() to bytes
}
