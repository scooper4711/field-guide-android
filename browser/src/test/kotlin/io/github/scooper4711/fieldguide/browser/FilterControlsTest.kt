package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.FacetOptions
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlin.test.Test
import kotlin.test.assertEquals

/** How the filters choose and fill their controls: Field Guide's own rules, with its tests' numbers. */
class FilterControlsTest {
    @Test
    fun upToFiveValuesArePillsSixToTwelveAMenuMoreAField() {
        val kinds = listOf(0, 5, 6, 12, 13, 245).map(FacetControl::of)
        assertEquals(
            listOf(FacetControl.PILLS, FacetControl.PILLS, FacetControl.MENU, FacetControl.MENU, FacetControl.FIELD,
                   FacetControl.FIELD),
            kinds,
        )
    }

    @Test
    fun suggestionsStartWithTheTextFirstThenContainItWithoutTheChosenSixAtMost() {
        val traits = listOf("Consumable", "Magical", "Manipulate", "Primal", "Talisman", "Agile")
        assertEquals(listOf("Magical", "Manipulate", "Consumable", "Primal", "Talisman"),
                     FacetSuggestions.of("ma", traits, chosen = emptySet()))
        assertEquals(listOf("Manipulate", "Consumable", "Primal", "Talisman"),
                     FacetSuggestions.of(" MA ", traits, chosen = setOf("Magical")))
        assertEquals(emptyList(), FacetSuggestions.of("", traits, chosen = emptySet()))
        assertEquals(emptyList(), FacetSuggestions.of("  ", traits, chosen = emptySet()))
        val many = (1..20).map { "Trait $it" }
        assertEquals(FacetSuggestions.LIMIT, FacetSuggestions.of("trait", many, chosen = emptySet()).size)
        assertEquals(listOf("Élan"), FacetSuggestions.of("elan", listOf("Élan", "Fire"), chosen = emptySet()))
    }

    @Test
    fun aMenusLabelIsAnyTheOneValueChosenOrHowManyAre() {
        assertEquals("Any", FacetControl.menuLabel(emptySet()))
        assertEquals("Medium", FacetControl.menuLabel(setOf("Medium")))
        assertEquals("2 Chosen", FacetControl.menuLabel(setOf("Medium", "Small")))
    }

    @Test
    fun facetsWithAFieldComeLastAndTheRestKeepTheirOrder() {
        // Rarity has 4 values (pills), size 8 (a menu), traits 16 (a field); source has none.
        val options = FacetOptions(creatures, listOf(Facet.RARITY, Facet.TRAITS, Facet.SOURCE, Facet.SIZE))
        assertEquals(listOf(Facet.RARITY, Facet.SIZE, Facet.TRAITS),
                     FacetControl.ordered(listOf(Facet.RARITY, Facet.TRAITS, Facet.SOURCE, Facet.SIZE), options))
    }

    @Test
    fun aLevelRangesEndsCanMeetButNotCross() {
        val range = 0..20
        // The last two lie outside the range, as a level kept from a longer list.
        val cases = listOf(5 to (0..5 to 5..20), 0 to (0..0 to 0..20), 20 to (0..20 to 20..20),
                           25 to (0..20 to 20..20), -3 to (0..0 to 0..20))
        cases.forEach { (level, choices) ->
            assertEquals(choices.first, LevelBounds.lowerChoices(range, upper = level), "lower, upper at $level")
            assertEquals(choices.second, LevelBounds.upperChoices(range, lower = level), "upper, lower at $level")
        }
    }

    @Test
    fun aLevelAtTheEndOfTheRangeIsNoLimit() {
        assertEquals(null, LevelBounds.limit(0, unset = 0))
        assertEquals(3, LevelBounds.limit(3, unset = 0))
    }

    @Test
    fun traitsAndSourcesReadAsOneOfThem() {
        assertEquals(listOf("trait", "source", "tradition", "item type"),
                     listOf(Facet.TRAITS, Facet.SOURCE, Facet.TRADITION, Facet.ITEM_TYPE).map { it.singular })
    }

    /** Fifteen creatures: four rarities, eight sizes and fifteen traits of their own, with Common for all. */
    private val creatures = (0 until 15).map { index ->
        EntrySummary(
            id = "c$index", system = GameSystem.PATHFINDER, category = EntryCategory.BESTIARY,
            name = "Creature $index", level = index, subtitle = "Creature", image = "",
            facets = mapOf(
                Facet.RARITY to listOf(listOf("Common", "Uncommon", "Rare", "Unique")[index % 4]),
                Facet.SIZE to listOf(sizes[index % sizes.size]),
                Facet.TRAITS to listOf("Trait $index", "Common"),
            ),
        )
    }

    private companion object {
        val sizes = listOf("Tiny", "Small", "Medium", "Large", "Huge", "Gargantuan", "Colossal", "Vast")
    }
}
