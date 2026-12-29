package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals

class ColumnOrderTest {
    private fun line(text: String, left: Int, bottom: Int, width: Int) =
        TextLine(listOf(TextRun(text, "Regular", 9.0)), Box(left.toDouble(), bottom.toDouble(), width.toDouble(), 10.0))

    /** A narrow sidebar on the left, the wide column on the right with a short heading. */
    private val page = listOf(
        line("Main 1", 243, 700, 300), line("Side 1", 86, 690, 140), line("Heading", 243, 650, 50),
        line("Side 2", 86, 640, 140), line("Main 2", 243, 600, 300),
    )

    private fun texts(lines: List<TextLine>) = ColumnOrder.lines(lines, pageWidth = 612.0).map { it.text }

    @Test
    fun ordersAWideColumnBesideANarrowSidebar() {
        assertEquals(listOf("Side 1", "Side 2", "Main 1", "Heading", "Main 2"), texts(page))
    }

    @Test
    fun columnsMeetWhereTheFewestLinesCross() {
        assertEquals(300.0, ColumnOrder.split(emptyList(), pageWidth = 600.0))
        val odd = listOf(
            line("Main", 60, 700, 300), line("Main", 60, 690, 300), line("Side", 374, 700, 150),
            line("Short", 243, 680, 100),
        )
        assertEquals(371.0, ColumnOrder.split(odd, pageWidth = 612.0))
    }

    @Test
    fun aTitleAcrossBothColumnsIsReadWhereItStands() {
        assertEquals("Title", texts(page + line("Title", 60, 720, 480)).first())
    }

    @Test
    fun aBulletAndItsTextAreOneRow() {
        assertEquals(listOf("\u2022", "Bake", "Sing"), texts(listOf(
            line("Bake", 80, 701, 60), line("\u2022", 70, 700, 4), line("Sing", 80, 680, 60),
        )))
    }

    @Test
    fun aHalfRoundsUp() {
        assertEquals(listOf(3.0, 4.0, 2.0), listOf(2.5, 3.5, 2.4).map(::halfUp))
    }
}
