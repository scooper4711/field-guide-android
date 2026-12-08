package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class GlobalSearchTest {
    private val entries = listOf(
        entry("Ball Lightning"),
        entry("Dragon (Fire)", category = EntryCategory.BESTIARY),
        entry("Fire Shield"),
        entry("Fireball"),
        entry("Résist Fire"),
        entry("Wildfire", category = EntryCategory.HAZARDS),
    )
    private val search = GlobalSearch(entries)

    @Test
    fun namesStartingWithTheTextComeFirstThenWordStartsThenTheRest() {
        val groups = search.byName("fire")
        assertEquals(listOf(EntryCategory.SPELLS, EntryCategory.BESTIARY, EntryCategory.HAZARDS),
                     groups.map { it.category })
        assertEquals(listOf("Fire Shield", "Fireball", "Résist Fire"), groups[0].entries.names())
        assertEquals(listOf("Dragon (Fire)"), groups[1].entries.names())
    }

    @Test
    fun aNameInQuotationMarksRanksByItsLetters() {
        val quoted = GlobalSearch(listOf(entry("Dragon (Fire)"), entry("Wildfire"), entry("\u2018Fire\u2019 Golem")))
        assertEquals(listOf("\u2018Fire\u2019 Golem", "Dragon (Fire)", "Wildfire"),
                     quoted.byName("fire").flatMap { it.entries }.names())
        assertEquals(listOf("\u2018Fire\u2019 Golem"), quoted.byName("\u2018fire").flatMap { it.entries }.names())
    }

    @Test
    fun everyWordMustBeInTheNameWithoutCaseOrAccents() {
        assertEquals(listOf("Résist Fire"), search.byName(" FIRE resist ").flatMap { it.entries }.names())
        assertEquals(emptyList(), search.byName("fire ice"))
    }

    @Test
    fun noWordsFindNothing() {
        assertEquals(emptyList(), search.byName("  "))
    }

    @Test
    fun aGroupShowsItsFirstMatchesAndCountsThemAll() {
        val group = search.byName("fire", limit = 2).first()
        assertEquals(listOf("Fire Shield", "Fireball"), group.entries.names())
        assertEquals(3, group.total)
    }

    @Test
    fun textMatchesKeepTheCatalogsOrderAndSkipUnknownIDs() {
        val groups = search.byIDs(listOf("id-Wildfire", "id-missing", "id-Fireball", "id-Ball Lightning"))
        assertEquals(listOf(EntryCategory.HAZARDS, EntryCategory.SPELLS), groups.map { it.category })
        assertEquals(listOf("Fireball", "Ball Lightning"), groups[1].entries.names())
    }
}
