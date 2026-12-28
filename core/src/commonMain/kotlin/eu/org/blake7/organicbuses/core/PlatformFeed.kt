package eu.org.blake7.organicbuses.core

/**
 * Route static feed/API URLs through the Worker on Kotlin/JS where browsers enforce CORS.
 * Native and JVM/Android fetch directly.
 */
expect fun platformFeedUrl(url: String): String
