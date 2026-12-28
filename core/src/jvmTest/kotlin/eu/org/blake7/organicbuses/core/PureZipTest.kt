package eu.org.blake7.organicbuses.core

import java.io.ByteArrayInputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PureZipTest {
    @Test
    fun matchesJavaZipReaderOnCommittedFeeds() {
        val files = listOf("gisborne.zip", "invercargill.zip", "marlborough.zip").map { File("../feeds/$it") }
        for (file in files) {
            val bytes = file.readBytes()
            val pure = PureZipArchive(bytes)
            val javaLines = LinkedHashMap<String, List<String>>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val e = zis.nextEntry ?: break
                    if (e.isDirectory) continue
                    val lines = ArrayList<String>()
                    val reader = BufferedReader(InputStreamReader(zis, Charsets.UTF_8))
                    while (true) lines.add(reader.readLine() ?: break)
                    javaLines[e.name] = lines
                }
            }
            assertEquals(javaLines.keys.toList(), pure.entryNames(), file.name)
            for ((name, lines) in javaLines) {
                val pureLines = ArrayList<String>()
                pure.forEachLine(name) { pureLines.add(it) }
                assertEquals(lines, pureLines, "${file.name}:$name")
            }
            assertTrue(pure.entryNames().isNotEmpty())
        }
    }
}
