package eu.org.blake7.organicbuses.core

/** On-disk cache for raw GTFS feed zips. Actuals use plain java.io files on Android and JVM. */
expect fun readFeedCache(cacheDir: String, key: String, maxAgeSeconds: Long): ByteArray?

expect fun writeFeedCache(cacheDir: String, key: String, bytes: ByteArray)
