package eu.org.blake7.organicbuses.core

import java.io.File

private fun cacheFile(cacheDir: String, key: String) = File(cacheDir, "ob-feed-$key.zip")

actual fun readFeedCache(cacheDir: String, key: String, maxAgeSeconds: Long): ByteArray? {
    val f = cacheFile(cacheDir, key)
    if (!f.isFile) return null
    val age = (System.currentTimeMillis() - f.lastModified()) / 1000
    if (age > maxAgeSeconds) return null
    return runCatching { f.readBytes() }.getOrNull()
}

actual fun writeFeedCache(cacheDir: String, key: String, bytes: ByteArray) {
    runCatching {
        File(cacheDir).mkdirs()
        cacheFile(cacheDir, key).writeBytes(bytes)
    }
}
