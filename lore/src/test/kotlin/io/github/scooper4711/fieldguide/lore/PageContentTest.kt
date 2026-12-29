package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals

class PageContentTest {
    @Test
    fun leavesOutThePagesMargins() {
        val prose = text("Prose.", 100, 400)
        val page = page(
            text("Tab", 0, 400), prose, text("Tab", 600, 400), text("12", 300, 20), text("Running header", 300, 780),
        )
        assertEquals(listOf(prose), PageContent.lines(page, sideMargin = 0.1))
        assertEquals(emptyList(), PageContent.lines(page, sideMargin = 0.4))
        assertEquals(listOf("Prose.", "Running header"), PageContent.linesWithHeader(page, 0.1).map { it.text })
    }
}
