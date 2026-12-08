package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class EntrySummaryTest {
    private fun page(name: String, section: String?) = entry(
        name, category = EntryCategory.GM_SCREEN,
        facets = if (section == null) emptyMap() else mapOf(Facet.SECTION to listOf(section)),
    )

    private val pages = listOf(page("Index", null), page("Cover", "Stealth"), page("Areas", "Combat"),
                               page("Hiding", "Stealth"))

    @Test
    fun sectionsComeInTheOrderOfTheirFirstEntries() {
        val groups = EntryGroup.bySection(pages)
        assertEquals(listOf("", "Stealth", "Combat"), groups.map { it.title })
        assertEquals(listOf("Cover", "Hiding"), groups[1].entries.names())
    }

    @Test
    fun sectionsByTitlePutEntriesWithoutOneLast() {
        val groups = EntryGroup.bySection(pages, order = SectionOrder.TITLE)
        assertEquals(listOf("Combat", "Stealth", ""), groups.map { it.title })
    }

    @Test
    fun anEntryWithoutAFacetHasNoValues() {
        assertEquals(emptyList(), pages[0].values(of = Facet.TRAITS))
    }
}
