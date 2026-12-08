package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FacetTest {
    @Test
    fun rarityAndSizeSortInGameOrder() {
        assertEquals(listOf("Common", "Rare", "Unique"), Facet.RARITY.sorted(listOf("Unique", "Common", "Rare")))
        assertEquals(listOf("Tiny", "Huge"), Facet.SIZE.sorted(listOf("Huge", "Tiny")))
    }

    @Test
    fun valuesOutsideTheGameOrderComeLastByName() {
        assertEquals(listOf("Cantrip", "2", "10", "Focus", "Ritual"),
                     Facet.RANK.sorted(listOf("Ritual", "10", "Focus", "2", "Cantrip")))
    }

    @Test
    fun otherFacetsSortNaturally() {
        assertEquals(listOf("Bestiary 2", "Bestiary 10"), Facet.SOURCE.sorted(listOf("Bestiary 10", "Bestiary 2")))
    }

    @Test
    fun onlyTraitsAndTraditionsHoldSeveral() {
        assertEquals(listOf(Facet.TRAITS, Facet.TRADITION), Facet.entries.filter { it.holdsSeveral })
        assertTrue(Facet.TRAITS.requiresAllAtFirst)
        assertFalse(Facet.TRADITION.requiresAllAtFirst)
    }

    @Test
    fun facetsCategoriesAndSystemsAreFoundByTheirCatalogIDs() {
        assertEquals(Facet.CASTING_TIME, Facet.of("castingTime"))
        assertNull(Facet.of("price"))
        assertEquals(EntryCategory.GM_SCREEN, EntryCategory.of("gmScreen"))
        assertNull(EntryCategory.of("vehicles"))
        assertEquals(GameSystem.STARFINDER, GameSystem.of("sf2e"))
        assertNull(GameSystem.of("dnd5e"))
    }

    @Test
    fun categoriesKnowTheirFiltersLevelsAndSections() {
        assertEquals(listOf(Facet.RANK, Facet.SPELL_KIND, Facet.TRADITION, Facet.CASTING_TIME),
                     EntryCategory.SPELLS.facets)
        assertEquals(listOf(Facet.SECTION), EntryCategory.ORGANIZED_PLAY.facets)
        assertEquals(listOf(Facet.ACTION_TYPE), EntryCategory.ACTIONS.facets)
        assertEquals(listOf(Facet.SIZE), EntryCategory.BESTIARY.facets)
        assertEquals(listOf(Facet.FEAT_CATEGORY), EntryCategory.FEATS.facets)
        assertEquals(listOf(Facet.ITEM_TYPE), EntryCategory.EQUIPMENT.facets)
        assertEquals(listOf(Facet.COMPLEXITY), EntryCategory.HAZARDS.facets)
        assertTrue(EntryCategory.DEITIES.facets.isEmpty())
        assertTrue(EntryCategory.BESTIARY.hasLevels)
        assertFalse(EntryCategory.CONDITIONS.hasLevels)
        assertEquals(SectionOrder.CATALOG, EntryCategory.ORGANIZED_PLAY.sectionOrder)
        assertEquals(SectionOrder.TITLE, EntryCategory.GM_SCREEN.sectionOrder)
        assertNull(EntryCategory.SPELLS.sectionOrder)
    }
}
