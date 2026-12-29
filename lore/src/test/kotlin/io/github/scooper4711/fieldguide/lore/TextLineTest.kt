package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextLineTest {
    private val box = Box(left = 60.0, bottom = 700.0, width = 100.0, height = 10.0)

    private fun line(vararg runs: TextRun) = TextLine(runs.toList(), box)

    @Test
    fun aBoxCountsFromThePagesLowerLeftCorner() {
        assertEquals(listOf(160.0, 710.0, 110.0, 705.0), listOf(box.right, box.top, box.middleX, box.middleY))
    }

    @Test
    fun aRunsFamilyIsItsFontWithoutTheStyle() {
        assertEquals("SabonLTStd", TextRun("a", "SabonLTStd-Italic", 9.0).family)
        assertEquals("Taroca", TextRun("a", "Taroca", 9.0).family)
        assertEquals("", TextRun("a", "", 9.0).family)
        assertTrue(TextRun("a", "GoodOT-CondBold", 9.0).isBold)
        assertFalse(TextRun("a", "GoodOT", 9.0).isBold)
    }

    @Test
    fun aLinesTextIsItsRunsWithoutTheSpaceAroundThem() {
        assertEquals("Edicts bring order", line(TextRun(" Edicts", "B", 9.0), TextRun(" bring order ", "R", 9.0)).text)
    }

    @Test
    fun aLinesSizeIsTheOneMostOfItsLettersHave() {
        assertEquals(9.0, line(TextRun("A", "R", 30.0), TextRun("badar keeps", "R", 9.0)).size)
        assertEquals(8.0, line(TextRun("same", "R", 9.0), TextRun("many", "R", 8.0)).size)
        assertEquals(0.0, line().size)
    }

    @Test
    fun aLineStartsWithItsFirstLetters() {
        val line = line(TextRun("  ", "Taroca-Bold", 9.0), TextRun("Hello", "GoodOT-Italic", 9.0))
        assertEquals("GoodOT", line.family)
        assertFalse(line.startsBold)
        assertTrue(line(TextRun("Edicts", "GoodOT-Bold", 9.0)).startsBold)
        assertEquals("", line().family)
        assertFalse(line().startsBold)
    }
}
