package eu.org.blake7.organicbuses.core

actual class ZipArchive actual constructor(zipBytes: ByteArray) {
    private val delegate = PureZipArchive(zipBytes)

    actual fun entryNames(): List<String> = delegate.entryNames()

    actual fun forEachLine(entryName: String, action: (String) -> Unit) =
        delegate.forEachLine(entryName, action)
}
