package eu.org.blake7.organicbuses.core

/**
 * Minimal zip reader for GTFS feeds. Actuals use java.util.zip on Android and JVM.
 * Entries are streamed line-by-line so large stop_times files never sit in memory as text.
 */
expect class ZipArchive(zipBytes: ByteArray) {
    fun entryNames(): List<String>
    fun forEachLine(entryName: String, action: (String) -> Unit)
}
