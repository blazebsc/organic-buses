package eu.org.blake7.organicbuses.core

import kotlin.time.Clock

// ponytail: in-memory cache on iOS; add NSFileManager persistence if cold-start feed reloads feel slow.
private val iosCache = HashMap<String, Pair<Long, ByteArray>>()

actual fun readFeedCache(cacheDir: String, key: String, maxAgeSeconds: Long): ByteArray? {
    val hit = iosCache[key] ?: return null
    val age = (Clock.System.now().toEpochMilliseconds() - hit.first) / 1000
    return if (age > maxAgeSeconds) null else hit.second
}

actual fun writeFeedCache(cacheDir: String, key: String, bytes: ByteArray) {
    iosCache[key] = Clock.System.now().toEpochMilliseconds() to bytes
}
