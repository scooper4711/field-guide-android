package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import java.io.IOException
import kotlin.io.path.absolutePathString
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class BrowserTest {
    @Test
    fun aFirstLaunchShowsPathfindersSpells() = browserTest {
        val browse = browser.browse.value
        assertFalse(browse.isLoading)
        assertEquals(GameSystem.PATHFINDER, browse.system)
        assertEquals(EntryCategory.GM_SCREEN, browse.categories.first())
        assertEquals(EntryCategory.SPELLS, browse.category)
        assertEquals(listOf("Fireball", "Spark"), resultNames)
        assertNull(browser.failure.value)
    }

    @Test
    fun aLaterLaunchShowsWhatWasChosenLast() = browserTest(
        BrowserSetup(kept = mapOf(Choices.SYSTEM to "pf2e", Choices.CATEGORY to "deities")),
    ) {
        assertEquals(EntryCategory.DEITIES, browser.browse.value.category)
        assertEquals(listOf("Ember"), resultNames)

        browser.chooseCategory(EntryCategory.CLASSES)
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(mapOf(Choices.SYSTEM to "sf2e", Choices.CATEGORY to "spells"), choices)
    }

    @Test
    fun aKeptCategoryTheSystemLacksGivesItsFirstAndUnknownChoicesTheFirstLaunchs() = browserTest(
        BrowserSetup(kept = mapOf(Choices.SYSTEM to "sf2e", Choices.CATEGORY to "deities")),
    ) {
        assertEquals(GameSystem.STARFINDER, browser.browse.value.system)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
        assertEquals(listOf("Laser"), resultNames)
        assertEquals(GameSystem.PATHFINDER, Choices(MemoryChoiceStore(mutableMapOf(Choices.SYSTEM to "d20"))).system)
        assertEquals(EntryCategory.SPELLS, Choices(MemoryChoiceStore(mutableMapOf(Choices.CATEGORY to "x"))).category)
    }

    @Test
    fun aCategoryListsItsEntriesAndAQueryNarrowsThem() = browserTest {
        browser.chooseCategory(EntryCategory.SPELLS)
        settle()
        assertEquals(listOf("Fireball", "Spark"), resultNames)

        browser.update(EntryQuery(text = "spa"))
        settle()
        assertEquals(listOf("Spark"), resultNames)

        browser.update(EntryQuery(text = "roaring", searchesText = true))
        settle()
        assertEquals(listOf("Fireball"), resultNames)
    }

    @Test
    fun aSystemSwitchKeepsTheSearchTextAndDropsTheFilters() = browserTest {
        val query = EntryQuery(text = "s", minimumLevel = 2).toggling("Fire", Facet.TRAITS)
        browser.update(query)
        settle()
        assertEquals(emptyList(), resultNames)

        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(EntryQuery(text = "s"), browser.browse.value.query)
        assertEquals(listOf("Laser"), resultNames)

        browser.chooseSystem(GameSystem.STARFINDER)
        browser.chooseCategory(EntryCategory.SPELLS)
        settle()
        assertEquals(EntryQuery(), browser.browse.value.query)
    }

    @Test
    fun aSystemSwitchKeepsACategoryTheSystemHasAndClosesThePages() = browserTest {
        browser.chooseCategory(EntryCategory.SPELLS)
        browser.open(SampleEntries.FIREBALL)
        settle()
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(listOf(EntryCategory.SPELLS), browser.browse.value.categories)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
        assertEquals(listOf("Laser"), resultNames)
        assertNull(pageName)
    }

    @Test
    fun aSystemSwitchShowsTheFirstCategoryWhenTheSystemLacksTheOneChosen() = browserTest {
        browser.chooseCategory(EntryCategory.DEITIES)
        settle()
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
        assertEquals("spells", choices[Choices.CATEGORY])
    }

    @Test
    fun anEntryThatIsntThereOpensNothing() = browserTest {
        browser.open(SampleEntries.SPARK)
        browser.open("no such entry")
        browser.follow("entry:no such entry")
        settle()
        assertEquals("Spark", pageName)
        assertFalse(browser.canGoBack.value)
    }

    @Test
    fun aLinkOpensDetailsOnlyWhereThereAreSomeAndKeepsItsHeading() = browserTest {
        browser.follow("entry:${SampleEntries.FIGHTER}#details")
        settle()
        assertEquals(OpenPage(browser.page.value!!.page, EntryTab.DETAILS), browser.page.value)

        browser.follow("entry:${SampleEntries.FIREBALL}#details")
        settle()
        assertEquals(EntryTab.OVERVIEW, browser.page.value?.tab)

        browser.follow("entry:${SampleEntries.FIGHTER}#key-attribute")
        settle()
        assertEquals(OpenPage(browser.page.value!!.page, anchor = "key-attribute"), browser.page.value)
    }

    @Test
    fun aCreaturesSideIsKeptForEveryCreatureAndTheNextLaunch() = browserTest {
        browser.open(SampleEntries.WYVERN)
        settle()
        assertEquals(EntryTab.STATS, browser.page.value?.tab)

        browser.showTab(EntryTab.LORE)
        assertEquals(EntryTab.LORE, browser.page.value?.tab)
        assertEquals("lore", choices[Choices.CREATURE_TAB])

        browser.open(SampleEntries.EMBER)
        settle()
        assertEquals(EntryTab.OVERVIEW, browser.page.value?.tab, "a deity opens on its overview")
        browser.showTab(EntryTab.LORE)
        browser.showTab(EntryTab.STATS)
        assertEquals(EntryTab.LORE, browser.page.value?.tab, "a tab the page lacks changes nothing")

        browser.back()
        settle()
        assertEquals(EntryTab.LORE, browser.page.value?.tab)
        browser.showTab(EntryTab.STATS)
        assertEquals("card", choices[Choices.CREATURE_TAB])
    }

    @Test
    fun aCreatureOpensOnTheSideKeptFromAnEarlierLaunch() =
        browserTest(BrowserSetup(kept = mapOf(Choices.CREATURE_TAB to "lore"))) {
            browser.open(SampleEntries.WYVERN)
            settle()
            assertEquals(EntryTab.LORE, browser.page.value?.tab)
            assertEquals("<section class=\"description\"><p>Wyverns hunt from high crags.</p></section>",
                         browser.page.value?.html)
        }

    @Test
    fun theDetailsTabIsChosenOnThePageThatShows() = browserTest {
        browser.showTab(EntryTab.DETAILS)
        assertNull(pageName)

        browser.follow("entry:${SampleEntries.FIGHTER}#key-attribute")
        settle()
        browser.showTab(EntryTab.DETAILS)
        assertEquals(OpenPage(browser.page.value!!.page, EntryTab.DETAILS, anchor = ""), browser.page.value)
    }

    @Test
    fun aTraitShowsInThePagesSystemAndAFollowedEntryClosesIt() = browserTest {
        browser.peek("trait:fire", PeekPlacement.Point(40, 60))
        settle()
        assertEquals(PeekPlacement.Point(40, 60), browser.peek.value?.place)
        assertEquals("Fire", browser.peek.value?.page?.name)
        assertEquals(false, browser.peek.value?.opens)

        browser.follow("entry:${SampleEntries.LASER}")
        settle()
        assertNull(browser.peek.value?.page)

        browser.follow("trait:tech")
        settle()
        assertEquals("Tech", browser.peek.value?.page?.name)
        browser.closePeek()
        assertNull(browser.peek.value?.page)

        browser.follow("trait:fire")
        settle()
        assertNull(browser.peek.value?.page, "Starfinder's page has no Fire trait")
    }

    @Test
    fun linksThatLeaveTheAppChangeNothing() = browserTest {
        assertEquals(LinkDestination.Outside("https://example.com"), browser.follow("https://example.com"))
        assertEquals(LinkDestination.Ignored, browser.follow("javascript:alert(1)"))
        settle()
        assertNull(pageName)
        assertNull(browser.peek.value?.page)
    }

    @Test
    fun searchEverythingFindsNamesOrTextAcrossCategories() = browserTest {
        browser.openSearch()
        browser.searchEverything("f", searchesText = false)
        settle()
        val groups = browser.search.value.groups
        assertEquals(setOf("Fighter", "Fireball", "Frightened"), groups.flatMap { it.entries }.map { it.name }.toSet())
        assertEquals(listOf(1, 1, 1), groups.map { it.total })

        browser.searchEverything("fighter", searchesText = false)
        settle()
        assertEquals(listOf(EntryCategory.CLASSES), browser.search.value.groups.map { it.category })

        browser.searchEverything("hearth", searchesText = true)
        settle()
        assertEquals(listOf("Ember"), browser.search.value.groups.flatMap { it.entries }.map { it.name })
        assertEquals(SearchState(isOpen = true, text = "hearth", searchesText = true,
                                 groups = browser.search.value.groups), browser.search.value)
    }

    @Test
    fun searchEverythingLooksInTheSystemThatShows() = browserTest {
        browser.searchEverything("laser", searchesText = false)
        settle()
        assertEquals(emptyList(), browser.search.value.groups)

        browser.openSearch()
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(listOf("Laser"), browser.search.value.groups.flatMap { it.entries }.map { it.name })
        assertEquals("laser", browser.search.value.text)
        assertTrue(browser.search.value.isOpen)
    }

    @Test
    fun aMatchOpenedOnAPhoneClosesTheSearchAndLeavesTheListBehindIt() = browserTest {
        browser.openSearch()
        browser.searchEverything("ember", searchesText = false)
        settle()
        browser.openMatch("no such entry")
        settle()
        assertTrue(browser.search.value.isOpen)
        assertNull(pageName)

        browser.openMatch(SampleEntries.EMBER)
        settle()
        assertEquals("Ember", pageName)
        assertFalse(browser.search.value.isOpen)
        assertTrue(browser.browse.value.isListOpen)
        assertEquals("ember", browser.search.value.text)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
    }

    @Test
    fun aMatchOpenedBesideTheSearchLeavesItOpen() = browserTest {
        browser.openSearch()
        browser.open(SampleEntries.EMBER)
        settle()
        assertEquals("Ember", pageName)
        assertTrue(browser.search.value.isOpen)
        assertFalse(browser.browse.value.isListOpen)
    }

    @Test
    fun aCategoryChosenFromTheSearchClosesItAndCarriesItsText() = browserTest {
        browser.openSearch()
        browser.searchEverything("fire", searchesText = false)
        settle()
        browser.chooseCategory(EntryCategory.SPELLS, browser.search.value.listQuery)
        settle()
        assertFalse(browser.search.value.isOpen)
        assertEquals("fire", browser.browse.value.query.text)
        assertEquals(listOf("Fireball"), resultNames)

        browser.openSearch()
        assertTrue(browser.search.value.isOpen)
        browser.closeSearch()
        assertFalse(browser.search.value.isOpen)
    }

    @Test
    fun aCategoryChosenFromATextSearchSearchesTheTextToo() = browserTest {
        browser.searchEverything("hearth", searchesText = true)
        settle()
        val group = browser.search.value.groups.single()
        browser.chooseCategory(group.category, browser.search.value.listQuery)
        settle()
        assertEquals(group.total, resultNames.size)
        assertEquals(listOf("Ember"), resultNames)
        assertTrue(browser.browse.value.isListOpen, "a phone shows the list the group opened, not the sidebar")
    }

    @Test
    fun aPhoneOpensOnTheSidebarAndACategoryOpensItsList() = browserTest {
        assertFalse(browser.browse.value.isListOpen)

        browser.chooseCategory(EntryCategory.CONDITIONS)
        settle()
        assertTrue(browser.browse.value.isListOpen)

        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertTrue(browser.browse.value.isListOpen, "a system switch leaves the phone where it was")

        browser.leaveList()
        assertFalse(browser.browse.value.isListOpen)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
    }

    @Test
    fun aSystemChosenWhileTheCatalogOpensIsTheOneShown() = browserTest(BrowserSetup(settlesStart = false)) {
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertNull(browser.failure.value)
        assertEquals(GameSystem.STARFINDER, browser.browse.value.system)
        assertEquals(listOf("Laser"), resultNames)
        assertEquals("sf2e", choices[Choices.SYSTEM])
    }

    @Test
    fun aSystemSwitchWithoutASearchReadsNothingForIt() = browserTest {
        browser.openSearch()
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertEquals(SearchState(isOpen = true), browser.search.value)
    }

    @Test
    fun aTextSearchWaitsForTheTypingToStop() = browserTest {
        browser.chooseCategory(EntryCategory.SPELLS)
        settle()
        browser.update(EntryQuery(text = "roar", searchesText = true))
        advance(Browser.TEXT_SEARCH_DELAY - 1.milliseconds)
        assertEquals(listOf("Fireball", "Spark"), resultNames)

        browser.update(EntryQuery(text = "flame", searchesText = true))
        advance(Browser.TEXT_SEARCH_DELAY - 1.milliseconds)
        assertEquals(listOf("Fireball", "Spark"), resultNames)
        settle()
        assertEquals(listOf("Spark"), resultNames)

        browser.searchEverything("hearth", searchesText = true)
        advance(Browser.TEXT_SEARCH_DELAY - 1.milliseconds)
        assertEquals(emptyList(), browser.search.value.groups)
        settle()
        assertEquals(1, browser.search.value.groups.size)
    }

    @Test
    fun aTextSearchDoesntWaitForAFilterOrAnEmptyText() = browserTest {
        browser.chooseCategory(EntryCategory.SPELLS)
        settle()
        val search = EntryQuery(text = "flame", searchesText = true)
        browser.update(search)
        settle()
        assertEquals(listOf("Spark"), resultNames)

        browser.update(search.copy(minimumLevel = 2))
        advance(1.milliseconds)
        assertEquals(emptyList(), resultNames)

        browser.update(EntryQuery(searchesText = true))
        browser.searchEverything("", searchesText = true)
        advance(1.milliseconds)
        assertEquals(listOf("Fireball", "Spark"), resultNames)
    }

    @Test
    fun theLaterOfTwoQuickSystemChoicesWins() = browserTest {
        browser.chooseSystem(GameSystem.STARFINDER)
        browser.chooseSystem(GameSystem.PATHFINDER)
        settle()
        assertEquals(GameSystem.PATHFINDER, browser.browse.value.system)
        assertEquals(EntryCategory.GM_SCREEN, browser.browse.value.categories.first())
    }

    @Test
    fun aSearchStillRunningForTheCategoryLeftShowsNothingInTheNext() = browserTest {
        browser.chooseCategory(EntryCategory.SPELLS)
        settle()
        browser.update(EntryQuery(text = "roar", searchesText = true))
        browser.chooseCategory(EntryCategory.CONDITIONS)
        settle()
        assertEquals(listOf("Frightened"), resultNames)
    }

    @Test
    fun aCatalogThatCantBeUnpackedIsReported() = browserTest(
        BrowserSetup(install = { throw IOException("disk full") }),
    ) {
        assertEquals("Field Guide couldn't unpack its catalog: disk full", browser.failure.value)
        assertTrue(browser.browse.value.isLoading)
        browser.open(SampleEntries.FIREBALL)
        browser.searchEverything("fire", searchesText = true)
        settle()
        assertNull(pageName)
        assertEquals(emptyList(), browser.search.value.groups)
    }

    @Test
    fun aCatalogThatCantBeOpenedIsReported() = browserTest(
        BrowserSetup(install = { it.resolve("missing/catalog.sqlite").absolutePathString() }),
    ) {
        assertTrue(browser.failure.value.orEmpty().contains("missing/catalog.sqlite"), browser.failure.value)
    }

    @Test
    fun aFileThatIsNoCatalogIsReportedWhenItIsRead() = browserTest(
        BrowserSetup(install = { folder ->
            folder.resolve("empty.sqlite").also { it.writeText("") }.absolutePathString()
        }),
    ) {
        assertTrue(browser.failure.value.orEmpty().contains("SELECT"), browser.failure.value)
        assertEquals(emptyList(), browser.browse.value.categories)
        assertNull(browser.browse.value.category)

        browser.update(EntryQuery(text = "roaring", searchesText = true))
        settle()
        assertEquals(emptyList(), resultNames)
    }
}
