package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageTabsTest {
    @Test
    fun anAncestryOrClassHasItsOverviewAndDetails() {
        val tabs = PageTabs(page(EntryCategory.CLASSES, details = "<h2>Key</h2>${EntryPage.LORE_MARKER}"))
        assertEquals(listOf(EntryTab.OVERVIEW, EntryTab.DETAILS), tabs.tabs)
        assertEquals(STATS + LORE, tabs.html(EntryTab.OVERVIEW), "its description is its overview's body")
        assertEquals("<h2>Key</h2>", tabs.html(EntryTab.DETAILS))
        assertFalse(tabs.areCreatures)
    }

    @Test
    fun aDeitysLoreLeavesItsOverview() {
        val tabs = PageTabs(page(EntryCategory.DEITIES))
        assertEquals(listOf(EntryTab.OVERVIEW, EntryTab.LORE), tabs.tabs)
        assertEquals(STATS, tabs.html(EntryTab.OVERVIEW))
        assertEquals(LORE, tabs.html(EntryTab.LORE))
        assertFalse(tabs.areCreatures)
    }

    @Test
    fun aCreaturesStatsKeepTheDescriptionUnderThem() {
        val tabs = PageTabs(page(EntryCategory.BESTIARY))
        assertEquals(listOf(EntryTab.STATS, EntryTab.LORE), tabs.tabs)
        assertEquals(STATS + LORE, tabs.html(EntryTab.STATS))
        assertEquals(LORE, tabs.html(EntryTab.LORE))
        assertTrue(tabs.areCreatures)
    }

    @Test
    fun theBooksLoreTakesThePlaceOfThePagesOwn() {
        val deity = PageTabs(page(EntryCategory.DEITIES).copy(bookLore = BOOK))
        assertEquals(BOOK, deity.html(EntryTab.LORE))
        assertEquals(STATS, deity.html(EntryTab.OVERVIEW), "its own description doesn't come back")
        val creature = PageTabs(page(EntryCategory.BESTIARY).copy(bookLore = BOOK))
        assertEquals(BOOK, creature.html(EntryTab.LORE))
        assertEquals(STATS + LORE, creature.html(EntryTab.STATS))
    }

    @Test
    fun theBooksLoreGivesAPageWithoutADescriptionItsLoreTab() {
        val expected = mapOf(EntryCategory.DEITIES to EntryTab.OVERVIEW, EntryCategory.BESTIARY to EntryTab.STATS)
        for ((category, first) in expected) {
            val tabs = PageTabs(page(category, html = STATS).copy(bookLore = BOOK))
            assertEquals(listOf(first, EntryTab.LORE), tabs.tabs)
            assertEquals(STATS, tabs.html(first))
            assertEquals(BOOK, tabs.html(EntryTab.LORE))
        }
    }

    @Test
    fun aPageWithOneSideHasNoTabs() {
        val withoutLore = listOf(EntryCategory.DEITIES, EntryCategory.BESTIARY).map { page(it, html = STATS) }
        val others = listOf(page(EntryCategory.SPELLS), page(category = null))
        (withoutLore + others).forEach { page ->
            val tabs = PageTabs(page)
            assertEquals(emptyList(), tabs.tabs, "${page.category}")
            assertEquals(page.html, tabs.html(EntryTab.OVERVIEW))
            assertEquals(page.html, tabs.html(EntryTab.LORE), "a tab the page lacks shows the page")
        }
    }

    @Test
    fun theTabThatShowsIsTheOneWantedWhereThePageHasIt() {
        val creature = PageTabs(page(EntryCategory.BESTIARY))
        assertEquals(EntryTab.LORE, creature.tab(EntryTab.LORE))
        assertEquals(EntryTab.STATS, creature.tab(EntryTab.DETAILS))
        assertEquals(EntryTab.STATS, creature.tab(null))
        assertEquals(EntryTab.OVERVIEW, PageTabs(page(EntryCategory.SPELLS)).tab(EntryTab.LORE))
    }

    private fun page(category: EntryCategory?, html: String = STATS + LORE, details: String = "") =
        EntryPage("id", "Name", GameSystem.PATHFINDER, html, details, category)

    private companion object {
        const val STATS = "<p><strong>AC</strong> 24</p><hr>"
        const val BOOK = "<section class=\"description\"><p>From a book.</p></section>"
        const val LORE = "<section class=\"description\"><p>Made up for the test.</p></section>"
    }
}
