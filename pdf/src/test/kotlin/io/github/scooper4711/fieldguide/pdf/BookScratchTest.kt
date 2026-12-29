package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.io.RandomAccess
import java.io.EOFException
import java.io.IOException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BookScratchTest {
    private val file = MemoryFile()
    private val scratch = BookScratch(file, keptPages = 2)

    /** What a buffer should hold: a plain array and a place in it. */
    private class Model(val buffer: RandomAccess) {
        var bytes = ByteArray(0)
        var position = 0

        fun write(part: ByteArray) {
            buffer.write(part)
            bytes = bytes.copyOf(maxOf(bytes.size, position + part.size))
            part.copyInto(bytes, position)
            position += part.size
        }

        fun seek(place: Int) {
            buffer.seek(place.toLong())
            position = place
        }

        fun readAndCompare(count: Int) {
            val part = ByteArray(count)
            val expected = bytes.copyOfRange(position, minOf(position + count, bytes.size))
            assertEquals(if (expected.isEmpty()) -1 else expected.size, buffer.read(part))
            assertContentEquals(expected, part.copyOf(expected.size))
            position += expected.size
        }

        fun clear() {
            buffer.clear()
            bytes = ByteArray(0)
            position = 0
        }
    }

    @Test
    fun buffersThatTakeTurnsHoldWhatWasWrittenToThem() {
        val random = Random(77)
        val models = List(4) { Model(scratch.createBuffer()) }
        repeat(6000) {
            val model = models.random(random)
            when (random.nextInt(20)) {
                in 0..7 -> model.write(random.nextBytes(random.nextInt(1, 6000)))
                in 8..11 -> model.seek(random.nextInt(model.bytes.size + 1))
                in 12..18 -> model.readAndCompare(random.nextInt(1, 9000))
                else -> if (random.nextInt(8) == 0) model.clear()
            }
            assertEquals(model.position.toLong(), model.buffer.position)
            assertEquals(model.bytes.size.toLong(), model.buffer.length())
        }
        for (model in models) {
            model.seek(0)
            assertContentEquals(model.bytes, model.buffer.readFully(model.bytes.size))
        }
        assertNull(file.failure)
    }

    @Test
    fun clearedPagesAreUsedAgain() {
        val buffer = scratch.createBuffer()
        repeat(50) {
            buffer.write(ByteArray(10 * PAGE_BYTES) { 7 })
            buffer.clear()
        }
        assertTrue(file.bytes.size <= 10 * PAGE_BYTES)
        assertEquals(0, buffer.length())
    }

    @Test
    fun readsAndStepsByTheByte() {
        val buffer = scratch.createBuffer(byteArrayOf(1, -1).inputStream())
        assertEquals(1, buffer.peek())
        assertEquals(1, buffer.read())
        assertEquals(1, buffer.available())
        assertEquals(255, buffer.read())
        assertTrue(buffer.isEOF)
        assertEquals(-1, buffer.read())
        assertEquals(-1, buffer.peek())
        buffer.rewind(1)
        buffer.write(9)
        buffer.seek(1)
        assertEquals(9, buffer.read())
        buffer.close()
        assertTrue(buffer.isClosed)
    }

    @Test
    fun aPlaceOrACountOutsideTheBufferIsRefused() {
        val buffer = scratch.createBuffer(ByteArray(3).inputStream())
        assertFailsWith<EOFException> { buffer.seek(4) }
        assertFailsWith<EOFException> { buffer.rewind(1) }
        assertFailsWith<EOFException> { buffer.readFully(4) }
    }

    /** What two real books took, in megabytes: the book, then its scratch file. */
    @Test
    fun reservesMoreThanABookTakes() {
        for ((book, scratch) in listOf(62L to 76L, 298L to 310L)) assertTrue(roomToRead(book shl 20) > scratch shl 20)
        assertFailsWith<IOException> { roomToRead(-1) }
    }

    @Test
    fun aFailedWriteComesOutAndIsRemembered() {
        for (breaking in listOf<MemoryFile.() -> Unit>({ isBroken = true }, { isFull = true })) {
            val file = MemoryFile().apply(breaking)
            val buffer = BookScratch(file, keptPages = 2).createBuffer()
            assertFailsWith<IOException> { buffer.write(ByteArray(3 * PAGE_BYTES)) }
            assertNotNull(file.failure)
        }
    }
}
