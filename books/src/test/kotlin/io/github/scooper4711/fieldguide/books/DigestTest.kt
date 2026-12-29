package io.github.scooper4711.fieldguide.books

import kotlin.test.Test
import kotlin.test.assertEquals

class DigestTest {
    @Test
    fun aStreamHasTheDigestOfItsBytes() {
        val text = "teapot ".repeat(50_000)
        assertEquals(Digest.of(text), Digest.of(text.byteInputStream()))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Digest.of("abc"))
    }
}
