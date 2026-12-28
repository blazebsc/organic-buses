package eu.org.blake7.organicbuses.core

import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

actual class ZipArchive actual constructor(private val zipBytes: ByteArray) {
    actual fun entryNames(): List<String> {
        val names = ArrayList<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                if (!e.isDirectory) names.add(e.name)
            }
        }
        return names
    }

    actual fun forEachLine(entryName: String, action: (String) -> Unit) {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                if (!e.isDirectory && (e.name == entryName || e.name.endsWith("/$entryName"))) {
                    BufferedReader(InputStreamReader(zis, Charsets.UTF_8)).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            action(line)
                        }
                    }
                    return
                }
            }
        }
    }
}
