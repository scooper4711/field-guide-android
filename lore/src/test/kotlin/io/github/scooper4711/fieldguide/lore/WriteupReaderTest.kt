package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WriteupReaderTest {
    /** Field Guide's own way, which goes over the rest of the write-up again for each line. */
    private fun WriteupReader.asFieldGuide(lines: List<TextLine>, index: Int, isBeforeAll: Boolean): Boolean {
        val rest = lines.drop(index + 1)
        if (rest.take(4).any { StatLineRules.read(it) != null }) return true
        val next = if (isBeforeAll) rest.firstOrNull { !isProse(it) } else null
        return next != null && !StatLineRules.read(next)?.label.isNullOrEmpty()
    }

    private fun line(kind: Int, row: Int): TextLine = when (kind) {
        0 -> stat("Edicts", "trim the wick", 80, row)
        1 -> stat("Alignment", "warm", 80, row)
        2 -> bold("THE CHURCH", 80, row, size = 14)
        3 -> text("DEVOTEE BENEFITS", 80, row)
        4 -> text("Another font.", 80, row, font = "Other-Regular")
        else -> text("The lamp is lit at dusk.", 80, row)
    }

    @Test
    fun statLinesAheadAreFoundAsFieldGuideFindsThem() {
        val random = Random(20261229)
        val answers = mutableMapOf<Pair<Boolean, Boolean>, Int>()
        repeat(2_000) { book ->
            // The more kinds of prose, the longer the way to the next line that is none.
            val kinds = 6 + random.nextInt(40)
            val lines = List(random.nextInt(1, 40)) { line(random.nextInt(kinds), 700 - it * 12) }
            val reader = WriteupReader(lines)
            for (index in lines.indices) for (isBeforeAll in listOf(true, false)) {
                val expected = reader.asFieldGuide(lines, index, isBeforeAll)
                assertEquals(expected, reader.precedesStatLines(index, isBeforeAll), "$book, $index, $isBeforeAll")
                answers.merge(isBeforeAll to expected, 1, Int::plus)
            }
        }
        assertEquals(4, answers.size)
        assertTrue(answers.values.all { it > 1_000 }, "$answers")
    }
}
