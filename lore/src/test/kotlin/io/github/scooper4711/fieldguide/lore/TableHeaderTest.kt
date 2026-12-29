package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TableHeaderTest {
    private fun header(labels: Int) =
        TableHeader.of(List(labels) { bold(if (it == 0) "DEITY" else "LABEL", it * 100, 700) })

    @Test
    fun aHeaderHasTwoToFortyLabels() {
        assertNull(header(1))
        assertEquals(2, assertNotNull(header(2)).columns(emptyList()).size)
        assertEquals(40, assertNotNull(header(40)).columns(emptyList()).size)
        assertNull(header(41))
    }
}
