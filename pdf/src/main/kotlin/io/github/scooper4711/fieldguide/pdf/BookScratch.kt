package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.io.RandomAccess
import com.tom_roush.pdfbox.io.ScratchFile
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/**
 * PDFBox's scratch storage in a file the app opened: the isolated reader can make none itself, and a big book doesn't
 * fit in memory. `keptPages` stay in memory. **For one thread only,** as the reader is: nothing here locks.
 */
internal class BookScratch(file: PlacedFile, keptPages: Int = KEPT) :
    ScratchFile(MemoryUsageSetting.setupMainMemoryOnly()) {
    private val pages = ScratchPages(file, keptPages)

    override fun createBuffer(): RandomAccess = ScratchBuffer(pages)

    override fun createBuffer(input: InputStream): RandomAccess = ScratchBuffer(pages).also { buffer ->
        val part = ByteArray(PAGE_BYTES)
        var count = input.read(part)
        while (count >= 0) {
            buffer.write(part, 0, count)
            count = input.read(part)
        }
        buffer.seek(0)
    }

    private companion object {
        const val KEPT = 512
    }
}

/** The scratch file's pages: which are free, and the ones in memory, written out when others need the room. */
internal class ScratchPages(private val file: PlacedFile, private val keptPages: Int) {
    private class Page {
        val bytes = ByteArray(PAGE_BYTES)
        var isChanged = false
    }

    private val kept = LinkedHashMap<Int, Page>(16, LOAD, true)
    private val free = ArrayDeque<Int>()
    private var count = 0
    private var lastId = -1
    private var last = Page()

    /** A page nobody uses, whose bytes are the caller's to write. */
    fun take(): Int {
        val id = free.removeLastOrNull() ?: count++
        keep(id, Page().also { it.isChanged = true })
        return id
    }

    fun give(id: Int) {
        kept.remove(id)
        if (id == lastId) lastId = -1
        free.addLast(id)
    }

    fun bytes(id: Int): ByteArray = page(id).bytes

    fun bytesToChange(id: Int): ByteArray = page(id).also { it.isChanged = true }.bytes

    private fun page(id: Int): Page {
        if (id == lastId) return last
        val page = kept[id] ?: Page().also {
            file.read(id.toLong() * PAGE_BYTES, it.bytes)
            keep(id, it)
        }
        lastId = id
        last = page
        return page
    }

    private fun keep(id: Int, page: Page) {
        kept[id] = page
        if (kept.size <= keptPages) return
        val (oldest, old) = kept.entries.first()
        if (old.isChanged) file.write(oldest.toLong() * PAGE_BYTES, old.bytes)
        kept.remove(oldest)
        if (oldest == lastId) lastId = -1
    }

    private companion object {
        const val LOAD = 0.75f
    }
}

/** One of PDFBox's buffers, on pages of the scratch file. */
private class ScratchBuffer(private val pages: ScratchPages) : RandomAccess {
    private val ids = ArrayList<Int>()
    private var position = 0L
    private var size = 0L
    private var isClosed = false
    private val inPage get() = (position % PAGE_BYTES).toInt()
    private val page get() = ids[(position / PAGE_BYTES).toInt()]

    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)
    override fun write(bytes: ByteArray) = write(bytes, 0, bytes.size)

    override fun write(bytes: ByteArray, offset: Int, count: Int) {
        var done = 0
        while (done < count) {
            if (position == ids.size.toLong() * PAGE_BYTES) ids += pages.take()
            val part = minOf(count - done, PAGE_BYTES - inPage)
            bytes.copyInto(pages.bytesToChange(page), inPage, offset + done, offset + done + part)
            position += part
            done += part
            size = maxOf(size, position)
        }
    }

    override fun read(): Int {
        if (isEOF) return -1
        val byte = pages.bytes(page)[inPage]
        position++
        return byte.toInt() and BYTE
    }

    override fun read(into: ByteArray) = read(into, 0, into.size)

    override fun read(into: ByteArray, offset: Int, count: Int): Int {
        if (isEOF) return -1
        var done = 0
        while (done < count && !isEOF) {
            val part = minOf((count - done).toLong(), (PAGE_BYTES - inPage).toLong(), size - position).toInt()
            pages.bytes(page).copyInto(into, offset + done, inPage, inPage + part)
            position += part
            done += part
        }
        return done
    }

    override fun readFully(count: Int): ByteArray {
        if (count > size - position) throw EOFException("$count bytes at $position of $size")
        return ByteArray(count).also { read(it) }
    }

    override fun seek(position: Long) {
        if (position !in 0..size) throw EOFException("place $position of $size")
        this.position = position
    }

    override fun rewind(count: Int) = seek(position - count)
    override fun peek(): Int = read().also { if (it != -1) position-- }
    override fun getPosition() = position
    override fun length() = size
    override fun isClosed() = isClosed
    override fun isEOF() = position >= size
    override fun available() = minOf(size - position, Int.MAX_VALUE.toLong()).toInt()

    override fun clear() {
        ids.forEach(pages::give)
        ids.clear()
        position = 0
        size = 0
    }

    override fun close() {
        clear()
        isClosed = true
    }

    private companion object {
        const val BYTE = 0xff
    }
}

/**
 * How many bytes to reserve for the scratch file of a book of `bookBytes`: it grows bigger than the book. Monster Core
 * (62 MB) took 76 MB, and Divine Mysteries (298 MB) took 310 MB.
 */
internal fun roomToRead(bookBytes: Long): Long {
    if (bookBytes < 0) throw IOException("the book is no file with a size")
    return bookBytes + bookBytes / 4 + SMALL_BOOK_ROOM
}

private const val SMALL_BOOK_ROOM = 8L * 1024 * 1024
