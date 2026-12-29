package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.io.RandomAccessRead
import java.io.EOFException

/** A book's PDF as PDFBox reads it, keeping the last pages of the file it used. For one thread only. */
internal class BookSource(private val file: PlacedFile) : RandomAccessRead {
    private val length = file.length
    private var position = 0L
    private var isClosed = false
    private var current = -1L
    private var bytes = ByteArray(0)
    private val kept = object : LinkedHashMap<Long, ByteArray>(KEPT, LOAD, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Long, ByteArray>) = size > KEPT
    }

    override fun read(): Int {
        if (isEOF) return -1
        val byte = page()[(position % PAGE_BYTES).toInt()]
        position++
        return byte.toInt() and BYTE
    }

    override fun read(into: ByteArray) = read(into, 0, into.size)

    override fun read(into: ByteArray, offset: Int, count: Int): Int {
        if (isEOF) return -1
        val start = (position % PAGE_BYTES).toInt()
        val taken = minOf(count.toLong(), (PAGE_BYTES - start).toLong(), length - position).toInt()
        page().copyInto(into, offset, start, start + taken)
        position += taken
        return taken
    }

    override fun readFully(count: Int): ByteArray {
        if (count > length - position) throw EOFException("$count bytes at $position of $length")
        val into = ByteArray(count)
        var done = 0
        while (done < count) done += read(into, done, count - done)
        return into
    }

    override fun peek(): Int = read().also { if (it != -1) position-- }

    override fun rewind(count: Int) {
        position -= count
    }

    override fun seek(position: Long) {
        this.position = position
    }

    override fun getPosition() = position
    override fun length() = length
    override fun isClosed() = isClosed
    override fun isEOF() = position >= length
    override fun available() = minOf(length - position, Int.MAX_VALUE.toLong()).toInt()

    /** The file is its opener's to close. */
    override fun close() {
        isClosed = true
        kept.clear()
    }

    private fun page(): ByteArray {
        val number = position / PAGE_BYTES
        if (number != current) {
            bytes = kept.getOrPut(number) { ByteArray(PAGE_BYTES).also { file.read(number * PAGE_BYTES, it) } }
            current = number
        }
        return bytes
    }

    private companion object {
        const val KEPT = 1000
        const val LOAD = 0.75f
        const val BYTE = 0xff
    }
}
