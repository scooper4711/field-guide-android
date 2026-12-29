package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatLineRulesTest {
    private val edicts = stat("Edicts", "oil the hinges", 80, 600)

    @Test
    fun readsAKnownLabelAndItsValue() {
        assertEquals(StatLine("Edicts", "oil the hinges"), StatLineRules.read(edicts))
        assertEquals(StatLine("Sacred Animal", "moth"), StatLineRules.read(stat("Sacred Animals", "moth", 80, 600)))
        assertEquals(StatLine("", "LN"), StatLineRules.read(stat("Alignment", "LN", 80, 600)))
    }

    @Test
    fun otherLinesAreNotStatLines() {
        assertNull(StatLineRules.read(text("Prose.", 80, 600)))
        assertNull(StatLineRules.read(bold("Edicts", 80, 600)))
        assertNull(StatLineRules.read(text(" ", 80, 600)))
    }

    @Test
    fun aWrappedLineIsIndentedAndInItsValuesFont() {
        assertTrue(StatLineRules.continues(text("and the locks", 89, 588), edicts))
        assertTrue(StatLineRules.continues(text("and the locks", 89, 588, font = "Fixture-Italic"), edicts))
        assertTrue(StatLineRules.continues(text("and the locks", 89, 588), bold("Edicts", 80, 600)))
        val others = listOf(
            text("flush left", 80, 588), text("in another font", 89, 588, font = "Other-Regular"),
            text("in another size", 89, 588, size = 12), bold("bold", 89, 588),
        )
        for (line in others) assertFalse(StatLineRules.continues(line, edicts), line.text)
        assertFalse(StatLineRules.continues(text("after nothing", 89, 588), statLine = null))
    }
}
