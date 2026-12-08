package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryQueryTest {
    private val fireball = entry("Fireball", level = 3, facets = mapOf(
        Facet.TRAITS to listOf("Fire", "Manipulate"), Facet.TRADITION to listOf("Arcane", "Primal"),
        Facet.RARITY to listOf("Common"),
    ))
    private val heal = entry("Heal", level = 1, facets = mapOf(
        Facet.TRAITS to listOf("Healing", "Manipulate"), Facet.TRADITION to listOf("Divine", "Primal"),
        Facet.RARITY to listOf("Common"),
    ))
    private val wish = entry("Élan Wish", level = 10, facets = mapOf(Facet.RARITY to listOf("Rare")))
    private val guide = entry("Spell Guide")
    private val entries = listOf(wish, fireball, heal, guide)

    @Test
    fun anEmptyQueryKeepsEveryEntryInItsOrder() {
        assertEquals(entries, EntryQuery().apply(entries))
        assertFalse(EntryQuery().isFiltered)
    }

    @Test
    fun namesMatchEveryWordWithoutCaseOrAccents() {
        assertEquals(listOf("Élan Wish"), EntryQuery(text = "wish elan").apply(entries).names())
        assertEquals(emptyList(), EntryQuery(text = "fire heal").apply(entries).names())
    }

    @Test
    fun textSearchUsesTheCatalogsMatches() {
        val query = EntryQuery(text = "damage", searchesText = true)
        assertEquals(listOf("Fireball"), query.apply(entries, textMatches = setOf(fireball.id)).names())
    }

    @Test
    fun textSearchWithoutWordsOrMatchesFallsBackToAllOrToNames() {
        assertEquals(entries, EntryQuery(text = " ", searchesText = true).apply(entries, textMatches = emptySet()))
        assertEquals(listOf("Heal"), EntryQuery(text = "heal", searchesText = true).apply(entries).names())
    }

    @Test
    fun aLevelRangeLeavesOutEntriesWithoutALevel() {
        assertEquals(listOf("Fireball", "Heal"), EntryQuery(maximumLevel = 3).apply(entries).names())
        assertEquals(listOf("Élan Wish", "Fireball"), EntryQuery(minimumLevel = 3).apply(entries).names())
        assertEquals(listOf("Fireball"), EntryQuery(minimumLevel = 2, maximumLevel = 5).apply(entries).names())
        assertTrue(EntryQuery(minimumLevel = 2).isFiltered)
    }

    @Test
    fun traitsNeedEveryChosenValueAtFirst() {
        val query = EntryQuery().toggling("Manipulate", Facet.TRAITS).toggling("Fire", Facet.TRAITS)
        assertTrue(query.requiresAll(Facet.TRAITS))
        assertEquals(listOf("Fireball"), query.apply(entries).names())
    }

    @Test
    fun traitsSetToAnyNeedOneChosenValue() {
        val query = EntryQuery(matchAll = mapOf(Facet.TRAITS to false))
            .toggling("Healing", Facet.TRAITS).toggling("Fire", Facet.TRAITS)
        assertEquals(listOf("Fireball", "Heal"), query.apply(entries).names())
    }

    @Test
    fun traditionsNeedAnyChosenValueAtFirstAndAllWhenAsked() {
        val any = EntryQuery().toggling("Arcane", Facet.TRADITION).toggling("Divine", Facet.TRADITION)
        assertEquals(listOf("Fireball", "Heal"), any.apply(entries).names())
        val all = any.copy(matchAll = mapOf(Facet.TRADITION to true))
        assertEquals(emptyList(), all.apply(entries).names())
    }

    @Test
    fun aFacetWithOneValueNeverRequiresAll() {
        val query = EntryQuery(matchAll = mapOf(Facet.RARITY to true))
            .toggling("Common", Facet.RARITY).toggling("Rare", Facet.RARITY)
        assertFalse(query.requiresAll(Facet.RARITY))
        assertEquals(listOf("Élan Wish", "Fireball", "Heal"), query.apply(entries).names())
    }

    @Test
    fun togglingAChosenValueTakesItAway() {
        val query = EntryQuery().toggling("Rare", Facet.RARITY)
        assertEquals(setOf("Rare"), query.chosen(Facet.RARITY))
        assertTrue(query.isFiltered)
        val cleared = query.toggling("Rare", Facet.RARITY)
        assertFalse(cleared.isFiltered)
        assertEquals(entries, cleared.apply(entries))
    }

    @Test
    fun unfilteredKeepsTheSearchAndTheSort() {
        val query = EntryQuery(text = "heal", minimumLevel = 1, maximumLevel = 2, sort = EntryQuery.Sort.LEVEL)
            .toggling("Rare", Facet.RARITY)
        assertEquals(EntryQuery(text = "heal", sort = EntryQuery.Sort.LEVEL), query.unfiltered())
    }

    @Test
    fun sortingByLevelOrdersALevelsNamesWithoutTheirQuotationMarks() {
        val level = listOf(entry("Bolt", level = 2), entry("\"Arc\" Lash", level = 2), entry("Cinder", level = 1))
        val sorted = EntryQuery(sort = EntryQuery.Sort.LEVEL).apply(level)
        assertEquals(listOf("Cinder", "\"Arc\" Lash", "Bolt"), sorted.names())
    }

    @Test
    fun sortingByLevelPutsEntriesWithoutOneLast() {
        val sorted = EntryQuery(sort = EntryQuery.Sort.LEVEL).apply(entries + entry("Aid", level = 1))
        assertEquals(listOf("Aid", "Heal", "Fireball", "Élan Wish", "Spell Guide"), sorted.names())
    }

    @Test
    fun facetOptionsCountValuesInDisplayOrder() {
        val options = FacetOptions(entries, listOf(Facet.RARITY, Facet.TRAITS))
        assertEquals(listOf("Common", "Rare"), options.values(of = Facet.RARITY))
        assertEquals(listOf("Fire", "Healing", "Manipulate"), options.values(of = Facet.TRAITS))
        assertEquals(2, options.count(of = "Manipulate", facet = Facet.TRAITS))
        assertEquals(0, options.count(of = "Unique", facet = Facet.RARITY))
        assertEquals(emptyList(), options.values(of = Facet.SOURCE))
    }

    @Test
    fun theLevelRangeSpansTheEntriesThatHaveALevel() {
        assertEquals(1..10, FacetOptions.levelRange(of = entries))
        assertNull(FacetOptions.levelRange(of = listOf(guide)))
    }
}
