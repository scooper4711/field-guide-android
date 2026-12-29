package io.github.scooper4711.fieldguide.pdf

import java.io.EOFException
import java.io.IOException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BookSourceTest {
    private val bytes = Random(7).nextBytes(3 * PAGE_BYTES + 5)
    private val file = MemoryFile(bytes)
    private val source = BookSource(file, bytes.size.toLong())

    @Test
    fun readsWhatTheFileHoldsFromAnyPlace() {
        assertContentEquals(bytes, source.readFully(bytes.size))
        assertEquals(-1, source.read())
        assertEquals(-1, source.read(ByteArray(4)))
        for (place in listOf(0, 1, PAGE_BYTES - 1, PAGE_BYTES, bytes.size - 1)) {
            source.seek(place.toLong())
            assertEquals(bytes.size - place, source.available())
            assertEquals(bytes[place].toInt() and 0xff, source.peek())
            assertEquals(bytes[place].toInt() and 0xff, source.read())
            source.rewind(1)
            assertEquals(place.toLong(), source.position)
        }
    }

    @Test
    fun readsNoFurtherThanTheEnd() {
        source.seek(bytes.size - 3L)
        assertFailsWith<EOFException> { source.readFully(4) }
        val part = ByteArray(9)
        assertEquals(3, source.read(part))
        assertContentEquals(bytes.takeLast(3).toByteArray(), part.copyOf(3))
        assertTrue(source.isEOF)
        assertEquals(bytes.size.toLong(), source.length())
        source.close()
        assertTrue(source.isClosed)
    }

    @Test
    fun aFailedReadComesOutAndIsRemembered() {
        file.isBroken = true
        assertFailsWith<IOException> { source.read() }
        assertNotNull(file.failure)
    }
}
