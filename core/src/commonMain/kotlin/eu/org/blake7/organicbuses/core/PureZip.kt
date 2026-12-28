package eu.org.blake7.organicbuses.core

/**
 * Pure-Kotlin ZIP reader with a small DEFLATE inflater. Used on Kotlin/JS and iOS where
 * java.util.zip is unavailable. Handles the stored/deflate entries GTFS feeds use.
 */
internal class PureZipArchive(private val zipBytes: ByteArray) {
    private class Entry(
        val name: String,
        val method: Int,
        val compressedSize: Int,
        val localHeaderOffset: Int,
    )

    private val entries: Map<String, Entry> = readCentralDirectory()

    fun entryNames(): List<String> = entries.keys.toList()

    fun forEachLine(entryName: String, action: (String) -> Unit) {
        val entry = entries[entryName] ?: entries.values.firstOrNull { it.name.endsWith("/$entryName") } ?: return
        val bytes = readEntryBytes(entry) ?: return
        emitLines(bytes.decodeToString(), action)
    }

    private fun readCentralDirectory(): Map<String, Entry> {
        val eocd = findEndOfCentralDirectory(zipBytes) ?: return emptyMap()
        val count = le16(zipBytes, eocd + 10)
        var offset = le32(zipBytes, eocd + 16)
        val out = LinkedHashMap<String, Entry>(count)
        for (i in 0 until count) {
            if (offset + 46 > zipBytes.size || le32(zipBytes, offset) != 0x02014b50) break
            val method = le16(zipBytes, offset + 10)
            val compressedSize = le32(zipBytes, offset + 20)
            val nameLen = le16(zipBytes, offset + 28)
            val extraLen = le16(zipBytes, offset + 30)
            val commentLen = le16(zipBytes, offset + 32)
            val localOffset = le32(zipBytes, offset + 42)
            if (offset + 46 + nameLen > zipBytes.size) break
            val name = zipBytes.decodeToString(offset + 46, offset + 46 + nameLen)
            if (!name.endsWith("/")) {
                out[name] = Entry(name, method, compressedSize, localOffset)
            }
            offset += 46 + nameLen + extraLen + commentLen
        }
        return out
    }

    private fun readEntryBytes(entry: Entry): ByteArray? {
        val lo = entry.localHeaderOffset
        if (lo + 30 > zipBytes.size || le32(zipBytes, lo) != 0x04034b50) return null
        val nameLen = le16(zipBytes, lo + 26)
        val extraLen = le16(zipBytes, lo + 28)
        val dataStart = lo + 30 + nameLen + extraLen
        val dataEnd = dataStart + entry.compressedSize
        if (dataStart < 0 || dataEnd > zipBytes.size) return null
        return when (entry.method) {
            0 -> zipBytes.copyOfRange(dataStart, dataEnd)
            8 -> Inflater(zipBytes, dataStart, dataEnd).inflate()
            else -> null
        }
    }

    private fun findEndOfCentralDirectory(bytes: ByteArray): Int? {
        val min = maxOf(0, bytes.size - 22 - 65535)
        var i = bytes.size - 22
        while (i >= min) {
            if (le32(bytes, i) == 0x06054b50) return i
            i--
        }
        return null
    }

    private fun le16(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    private fun le32(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or
            ((b[o + 3].toInt() and 0xFF) shl 24)

    private class ByteOut {
        private var buf = ByteArray(4096)
        var size = 0
            private set

        private fun ensure(need: Int) {
            if (size + need <= buf.size) return
            var cap = buf.size
            while (cap < size + need) cap *= 2
            buf = buf.copyOf(cap)
        }

        fun write(b: Int) {
            ensure(1)
            buf[size++] = b.toByte()
        }

        fun append(src: ByteArray, start: Int, len: Int) {
            ensure(len)
            src.copyInto(buf, size, start, start + len)
            size += len
        }

        fun copyMatch(distance: Int, length: Int) {
            if (distance <= 0 || distance > size) return
            ensure(length)
            var from = size - distance
            repeat(length) {
                buf[size++] = buf[from++]
            }
        }

        fun toByteArray(): ByteArray = buf.copyOf(size)
    }

    private class Huffman(val counts: IntArray, val symbols: IntArray) {
        fun decode(r: BitReader): Int {
            var code = 0
            var first = 0
            var index = 0
            for (len in 1..15) {
                code = code or r.bits(1)
                val count = counts[len]
                if (code - count < first) return symbols[index + (code - first)]
                index += count
                first = (first + count) shl 1
                code = code shl 1
            }
            throw IllegalStateException("Invalid Huffman code")
        }

        companion object {
            fun build(lengths: IntArray): Huffman {
                val counts = IntArray(16)
                for (l in lengths) if (l in 1..15) counts[l]++
                val offsets = IntArray(16)
                for (i in 1..15) offsets[i] = offsets[i - 1] + counts[i - 1]
                val symbols = IntArray(lengths.size)
                for (sym in lengths.indices) {
                    val l = lengths[sym]
                    if (l in 1..15) symbols[offsets[l]++] = sym
                }
                return Huffman(counts, symbols)
            }
        }
    }

    private class BitReader(private val src: ByteArray, start: Int, private val end: Int) {
        private var pos = start
        private var bitBuf = 0
        private var bitCount = 0

        fun bits(n: Int): Int {
            while (bitCount < n) {
                if (pos >= end) throw IllegalStateException("Unexpected end of deflate stream")
                bitBuf = bitBuf or ((src[pos++].toInt() and 0xFF) shl bitCount)
                bitCount += 8
            }
            val v = bitBuf and ((1 shl n) - 1)
            bitBuf = bitBuf ushr n
            bitCount -= n
            return v
        }

        fun alignToByte() {
            bitBuf = 0
            bitCount = 0
        }

        fun byte(): Int {
            if (bitCount == 0) {
                if (pos >= end) throw IllegalStateException("Unexpected end of deflate stream")
                return src[pos++].toInt() and 0xFF
            }
            return bits(8)
        }

        fun remaining(): Int = end - pos
    }

    private class Inflater(private val src: ByteArray, start: Int, private val end: Int) {
        private val r = BitReader(src, start, end)
        private val out = ByteOut()

        fun inflate(): ByteArray {
            var last = false
            while (!last) {
                last = r.bits(1) == 1
                when (r.bits(2)) {
                    0 -> storedBlock()
                    1 -> fixedBlock()
                    2 -> dynamicBlock()
                    else -> throw IllegalStateException("Invalid deflate block type")
                }
            }
            return out.toByteArray()
        }

        private fun storedBlock() {
            r.alignToByte()
            val len = r.byte() or (r.byte() shl 8)
            val nlen = r.byte() or (r.byte() shl 8)
            if ((len xor 0xFFFF) != nlen) throw IllegalStateException("Invalid stored block length")
            repeat(len) { out.write(r.byte()) }
        }

        private fun codes(lit: Huffman, dist: Huffman) {
            while (true) {
                val sym = lit.decode(r)
                when {
                    sym < 256 -> out.write(sym)
                    sym == 256 -> return
                    sym in 257..285 -> {
                        val li = sym - 257
                        val length = LENGTH_BASE[li] + r.bits(LENGTH_EXTRA[li])
                        val di = dist.decode(r)
                        if (di > 29) throw IllegalStateException("Invalid distance code")
                        val distance = DIST_BASE[di] + r.bits(DIST_EXTRA[di])
                        out.copyMatch(distance, length)
                    }
                    else -> throw IllegalStateException("Invalid literal/length code")
                }
            }
        }

        private fun fixedBlock() {
            val ll = IntArray(288) { i ->
                when {
                    i < 144 -> 8
                    i < 256 -> 9
                    i < 280 -> 7
                    else -> 8
                }
            }
            val dl = IntArray(32) { 5 }
            codes(Huffman.build(ll), Huffman.build(dl))
        }

        private fun dynamicBlock() {
            val hlit = r.bits(5) + 257
            val hdist = r.bits(5) + 1
            val hclen = r.bits(4) + 4
            val order = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
            val clLengths = IntArray(19)
            for (i in 0 until hclen) clLengths[order[i]] = r.bits(3)
            val clCode = Huffman.build(clLengths)
            val lengths = IntArray(hlit + hdist)
            var i = 0
            while (i < lengths.size) {
                val sym = clCode.decode(r)
                when (sym) {
                    in 0..15 -> lengths[i++] = sym
                    16 -> {
                        if (i == 0) throw IllegalStateException("Invalid code length repeat")
                        val prev = lengths[i - 1]
                        val repeat = 3 + r.bits(2)
                        repeat(repeat) { if (i < lengths.size) lengths[i++] = prev }
                    }
                    17 -> {
                        val repeat = 3 + r.bits(3)
                        repeat(repeat) { if (i < lengths.size) lengths[i++] = 0 }
                    }
                    18 -> {
                        val repeat = 11 + r.bits(7)
                        repeat(repeat) { if (i < lengths.size) lengths[i++] = 0 }
                    }
                    else -> throw IllegalStateException("Invalid code length symbol")
                }
            }
            val ll = lengths.copyOfRange(0, hlit)
            val dl = lengths.copyOfRange(hlit, hlit + hdist)
            codes(Huffman.build(ll), Huffman.build(dl))
        }

        companion object {
            val LENGTH_BASE = intArrayOf(
                3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31,
                35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258,
            )
            val LENGTH_EXTRA = intArrayOf(
                0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
                3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
            )
            val DIST_BASE = intArrayOf(
                1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193,
                257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577,
            )
            val DIST_EXTRA = intArrayOf(
                0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6,
                7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
            )
        }
    }

    private companion object {
        fun emitLines(text: String, action: (String) -> Unit) {
            var start = 0
            val n = text.length
            while (start < n) {
                var i = start
                while (i < n && text[i] != '\n' && text[i] != '\r') i++
                action(text.substring(start, i))
                if (i < n) {
                    i = if (text[i] == '\r' && i + 1 < n && text[i + 1] == '\n') i + 2 else i + 1
                }
                start = i
            }
        }
    }
}
