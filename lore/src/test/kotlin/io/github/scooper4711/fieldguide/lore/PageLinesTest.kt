package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals

class PageLinesTest {
    private val lines = PageLines(Box(0.0, 0.0, 600.0, 800.0))

    /** Sets `text` a letter at a time from `left`, each half as wide as its size, a space being a letter too. */
    private fun set(
        text: String, left: Double, bottom: Double = 700.0, font: String = "A-Regular", size: Double = 10.0,
    ) {
        val width = size / 2
        text.forEachIndexed { index, sign ->
            val start = left + index * width
            lines.add(Letter(TextRun("$sign", font, size), Box(start, bottom, width, size), Stretch(start, width)))
        }
    }

    private fun texts() = lines.page().lines.map { it.text }

    @Test
    fun lettersOfOneFontAreOneRun() {
        set("The keeper", 80.0)
        set("lamp", 130.0, font = "A-Bold")
        set("s", 150.0, font = "A-Bold", size = 12.0)
        val line = lines.page().lines.single()
        val runs = listOf(
            TextRun("The keeper", "A-Regular", 10.0), TextRun("lamp", "A-Bold", 10.0), TextRun("s", "A-Bold", 12.0),
        )
        assertEquals(TextLine(runs, Box(80.0, 700.0, 76.0, 12.0)), line)
    }

    @Test
    fun columnsTheReaderGivesAsOneLineAreCutApart() {
        for (bottom in listOf(700.0, 688.0)) {
            set("left column", 80.0, bottom)
            set("right column", 320.0, bottom)
            lines.endLine()
        }
        assertEquals(listOf("left column", "right column", "left column", "right column"), texts())
    }

    @Test
    fun piecesOnOneSideOfTheSplitAreJoinedAgain() {
        set("Edicts", 80.0)
        set("oil the hinges", 125.0)
        set("right column", 320.0)
        lines.endLine()
        set("below", 80.0, 688.0)
        assertEquals(listOf("Edicts oil the hinges", "right column", "below"), texts())
        assertEquals(Box(80.0, 700.0, 115.0, 10.0), lines.page().lines.first().box)
    }

    @Test
    fun aStepBackOrATurnStartsALineOfItsOwn() {
        set("second", 200.0)
        set("first", 80.0)
        lines.add(Letter(TextRun("T", "A-Regular", 10.0), Box(110.0, 700.0, 5.0, 10.0), Stretch(105.0, 5.0, 90)))
        assertEquals(listOf("second", "first", "T"), texts())
    }

    @Test
    fun aSmallStepBackDoesNot() {
        set("lam", 80.0)
        set("ps", 90.0)
        assertEquals(listOf("lamps"), texts())
    }

    @Test
    fun theReadersSpaceIsNeverASecondOne() {
        lines.addSpace()
        set("oil", 80.0)
        lines.addSpace()
        lines.addSpace()
        set("the ", 97.0)
        lines.addSpace()
        set("hinges", 119.0)
        assertEquals(listOf("oil the hinges"), texts())
    }

    @Test
    fun spacesAtALinesEndCountNeitherInItsTextNorInItsBox() {
        set("lamp ", 80.0)
        set("  ", 105.0, font = "A-Bold")
        val expected = TextLine(listOf(TextRun("lamp", "A-Regular", 10.0)), Box(80.0, 700.0, 20.0, 10.0))
        assertEquals(listOf(expected), lines.page().lines)
    }

    @Test
    fun spacesAtAPiecesStartAreNoSecondSpaceWhenItIsJoined() {
        set("oil", 80.0)
        set(" ", 110.0, font = "A-Bold")
        set(" the hinges", 115.0)
        val runs = listOf(TextRun("oil ", "A-Regular", 10.0), TextRun("the hinges", "A-Regular", 10.0))
        assertEquals(runs, lines.page().lines.single().runs)
    }

    @Test
    fun aLineOfNothingButSpacesAndPicturesIsLeftOut() {
        set(" \u00A0 ", 80.0)
        lines.endLine()
        set("\uFFFC\u0007", 80.0)
        lines.endLine()
        assertEquals(TextPage(Box(0.0, 0.0, 600.0, 800.0), emptyList()), lines.page())
    }

    @Test
    fun aPictureInALineLeavesItsLettersOneRun() {
        set("la\uFFFCmp", 80.0)
        assertEquals(listOf(TextRun("lamp", "A-Regular", 10.0)), lines.page().lines.single().runs)
    }

    @Test
    fun signsBecomeTheOnesTheRulesLookFor() {
        val signs = mapOf(
            "\uFB01" to "fi", "\uFB04" to "ffl", "\uFB06" to "st", "\u2010" to "-", "\u2011" to "-", "\u00A0" to " ",
            "\u2013" to "\u2013", "\u00AD" to "\u00AD", "\t" to "\t", "\u200B" to "", "\u0085" to "", "\uFFFC" to "",
            "\u00E9" to "\u00E9", "plain" to "plain",
        )
        assertEquals(signs, signs.mapValues { (sign, _) -> LetterSigns.plain(sign) })
    }

    @Test
    fun aPageWithATablesHeaderKeepsItsWords() {
        set("DEITY", 80.0, font = "A-Bold")
        set("HOLY SYMBOL", 200.0, font = "A-Bold")
        lines.endLine()
        set("Tin", 80.0, 688.0)
        lines.addSpace()
        set("Mouse", 97.0, 688.0)
        set("a", 125.0, 688.0)
        set("b", 130.0, 670.0)
        val words = lines.page().words
        assertEquals(listOf("DEITY", "HOLY", "SYMBOL", "Tin", "Mouse", "a", "b"), words.map { it.text })
        assertEquals(Box(225.0, 700.0, 30.0, 10.0), words[2].box)
        assertEquals(listOf(true, false), listOf(words[0], words[3]).map { it.startsBold })
    }

    @Test
    fun anyOtherPageKeepsNoWords() {
        set("DEITY", 80.0)
        lines.endLine()
        set("The deity of teapots", 80.0, 660.0)
        assertEquals(emptyList(), lines.page().words)
    }
}
