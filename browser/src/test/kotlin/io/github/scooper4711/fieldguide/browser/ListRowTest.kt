package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.SectionOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListRowTest {
    @Test
    fun aCategoryWithoutSectionsIsOneFlatList() {
        val rows = ListRow.of(listOf(entry("a"), entry("b")), order = null)
        assertEquals(listOf("a", "b"), rows.map { it.key })
        assertEquals(1, ListRow.position("b", rows))
        assertNull(ListRow.position("z", rows))
    }

    @Test
    fun sectionsPutATitleBeforeTheirEntriesAndUntitledEntriesLast() {
        val results = listOf(entry("cover", "Running"), entry("loose"), entry("light", "Exploring"),
                             entry("stealth", "Running"))
        val rows = ListRow.of(results, SectionOrder.TITLE)
        assertEquals(listOf("section:Exploring", "light", "section:Running", "cover", "stealth", "loose"),
                     rows.map { it.key })
        assertEquals(4, ListRow.position("stealth", rows))
        assertEquals(5, ListRow.position("loose", rows))
    }

    @Test
    fun aTitleIsNeverTakenForAnEntry() {
        val rows = ListRow.of(listOf(entry("section:Running", "Running")), SectionOrder.CATALOG)
        assertEquals(1, ListRow.position("section:Running", rows))
    }

    private fun entry(id: String, section: String? = null) = EntrySummary(
        id = id, system = GameSystem.PATHFINDER, category = EntryCategory.GM_SCREEN, name = id, level = null,
        subtitle = "", image = "", facets = mapOf(Facet.SECTION to listOfNotNull(section)),
    )
}
