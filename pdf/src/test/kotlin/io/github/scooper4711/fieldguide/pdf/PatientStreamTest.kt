package io.github.scooper4711.fieldguide.pdf

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PatientStreamTest {
    private class SlowPipe(bytes: ByteArray, var silentLooks: Int = 0) : BytePipe {
        private val input = bytes.inputStream()
        override fun isReadable(millis: Int) = silentLooks-- <= 0
        override fun readSome(into: ByteArray, offset: Int, count: Int) =
            input.read(into, offset, count).coerceAtLeast(0)
    }

    private val patient = Patience(60_000) { false }

    @Test
    fun readsToTheEnd() {
        val bytes = byteArrayOf(1, -1, 3)
        assertContentEquals(bytes, PatientStream(SlowPipe(bytes, silentLooks = 3), patient).readBytes())
        val stream = PatientStream(SlowPipe(bytes), patient)
        assertEquals(0, stream.read(ByteArray(1), 0, 0))
        assertEquals(listOf(1, 0xff, 3, -1), List(4) { stream.read() })
    }

    @Test
    fun asksBetweenLooksWhetherToGoOn() {
        var looks = 0
        val stream = PatientStream(SlowPipe(byteArrayOf(1), silentLooks = 100), Patience(60_000) { ++looks > 3 })
        assertFailsWith<IOException> { stream.read() }
        assertEquals(4, looks)
    }
}
