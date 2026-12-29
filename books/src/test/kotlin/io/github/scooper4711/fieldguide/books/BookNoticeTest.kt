package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.MadeUpList.LAMPS
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import io.github.scooper4711.fieldguide.lore.TextPage
import kotlin.test.Test
import kotlin.test.assertEquals

class BookNoticeTest {
    private fun notice(vararg lines: String): TextPage =
        page(*lines.mapIndexed { row, line -> text(line, 80, 700 - row * 12) }.toTypedArray())

    private fun title(vararg pages: TextPage) = BookNotice.book(pages.toList(), MadeUpList.list)?.title

    @Test
    fun aBookIsTheLastOneOfTheListThatItsNoticeNames() {
        val credits = arrayOf("Teapot Core \u00A9 2024, Paizo Inc.", "Lost Lids- Lamps & Spoons \u00A9 2025 Paizo Inc.")
        assertEquals(LAMPS, title(notice(*credits)))
        assertEquals("Teapot Core", title(notice(*credits.reversedArray())))
        assertEquals(LAMPS, title(notice(*credits, "The Unknown Kettle \u00A9 2026, Paizo Inc.")))
    }

    @Test
    fun aNoticeMayBreakAroundItsSignOrFollowAnotherOnItsLine() {
        assertEquals(LAMPS, title(notice("The makers of", LAMPS, "\u00A9", "2026, Paizo Inc.")))
        assertEquals("Teapot Core", title(notice("$LAMPS \u00A9 2025, PaizoTeapot Core \u00A9 2026, Paizo Inc.")))
    }

    @Test
    fun aSampleIsNotTheBookItCredits() {
        val credit = "Teapot Core \u00A9 2026, Paizo Inc."
        assertEquals("Sample Teapots", title(notice(credit, "Sample", "Teapots uses trademarks and copyrights.")))
        assertEquals("Sample Teapots", title(notice("SAMPLE TEAPOTS is free.", credit)))
        assertEquals("Teapot Core", title(notice("A sample of teapots", credit)))
    }

    @Test
    fun onlyPaizosOwnCopyrightInTheClosingPagesCounts() {
        assertEquals(null, title(notice("Teapot Core \u00A9 2026, A. Potter", "Teapot Core \u00A9 Paizo")))
        assertEquals(null, title())
        val book = notice("$LAMPS \u00A9 2026, Paizo Inc.")
        assertEquals(LAMPS, title(book, *Array(7) { notice() }))
        assertEquals(null, title(book, *Array(8) { notice() }))
    }
}
