package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is on screen survives the system closing the app (A2.6). */
class BrowserSnapshotTest {
    private val filtered = EntryQuery(
        text = "fire",
        searchesText = true,
        minimumLevel = 1,
        maximumLevel = 5,
        chosen = mapOf(Facet.TRAITS to setOf("fire")),
        matchAll = mapOf(Facet.TRAITS to false),
        sort = EntryQuery.Sort.LEVEL,
    )

    /** What a browser, after `use`, gives the system to keep, with the choices it made. */
    private fun closedAfter(use: BrowserFixture.() -> Unit): BrowserSetup {
        var saved = ""
        var kept = emptyMap<String, String>()
        browserTest {
            use()
            settle()
            saved = browser.snapshot()
            kept = choices.toMap()
        }
        return BrowserSetup(kept = kept, saved = saved)
    }

    @Test
    fun theListsSearchAndFiltersComeBack() {
        val setup = closedAfter { browser.chooseCategory(EntryCategory.SPELLS, filtered) }
        browserTest(setup) {
            assertEquals(filtered, browser.browse.value.query)
            assertTrue(browser.browse.value.isListOpen)
            assertNull(pageName)
        }
    }

    @Test
    fun theOpenEntryComesBackWithTheEntriesLeftForIt() {
        val setup = closedAfter {
            browser.open(SampleEntries.FIREBALL)
            browser.follow("entry:${SampleEntries.WYVERN}")
            settle()
            browser.scrolled(240)
        }
        browserTest(setup) {
            assertEquals("Wyvern", pageName)
            assertEquals(240, browser.page.value?.scroll)
            assertEquals(SampleEntries.WYVERN, browser.browse.value.inView)
            assertTrue(browser.canGoBack.value)

            browser.back()
            settle()
            assertEquals("Fireball", pageName)
            assertFalse(browser.canGoBack.value)
        }
    }

    @Test
    fun searchEverythingComesBackWithItsMatches() {
        val setup = closedAfter {
            browser.openSearch()
            browser.searchEverything("fire", searchesText = false)
        }
        browserTest(setup) {
            assertTrue(browser.search.value.isOpen)
            assertEquals("fire", browser.search.value.text)
            assertTrue(browser.search.value.groups.isNotEmpty())
        }
    }

    @Test
    fun closedAgainBeforeTheCatalogOpensTheSameScreenIsKept() {
        val setup = closedAfter { browser.open(SampleEntries.FIREBALL) }
        browserTest(BrowserSetup(kept = setup.kept, saved = setup.saved, settlesStart = false)) {
            assertEquals(setup.saved, browser.snapshot())
        }
    }

    @Test
    fun anotherSystemChosenWhileTheCatalogOpensDropsTheScreenKept() {
        val setup = closedAfter { browser.open(SampleEntries.FIREBALL) }
        browserTest(BrowserSetup(kept = setup.kept, saved = setup.saved, settlesStart = false)) {
            browser.chooseSystem(GameSystem.STARFINDER)
            settle()
            assertEquals(GameSystem.STARFINDER, browser.browse.value.system)
            assertNull(pageName)
        }
    }

    @Test
    fun theScreenOfAnotherSystemThanTheOneChosenStaysAway() {
        val setup = closedAfter { browser.open(SampleEntries.FIREBALL) }
        val kept = setup.kept + (Choices.SYSTEM to GameSystem.STARFINDER.id)
        browserTest(BrowserSetup(kept = kept, saved = setup.saved)) {
            assertNull(pageName)
        }
    }

    @Test
    fun anEntryTheCatalogNoLongerHasLeavesNoPage() {
        val setup = closedAfter { browser.open(SampleEntries.FIREBALL) }
        val saved = setup.saved.orEmpty().replace(SampleEntries.FIREBALL, "gone")
        browserTest(BrowserSetup(kept = setup.kept, saved = saved)) {
            assertNull(pageName)
            assertFalse(browser.canGoBack.value)
        }
    }

    @Test
    fun textThatHoldsNoScreenStartsTheAppAsUsual() {
        val written = closedAfter { browser.chooseCategory(EntryCategory.SPELLS, filtered) }.saved.orEmpty()
        val broken = listOf(
            "not JSON",
            "[]",
            "{}",
            written.replace("\"pf2e\"", "\"pf9e\""),
            written.replace("\"LEVEL\"", "\"COLOR\""),
            written.replace("\"traits\"", "\"smell\""),
            written.replace("\"isListOpen\":true", "\"isListOpen\":\"yes\""),
            written.replace("\"isListOpen\":true", "\"isListOpen\":null"),
            written.replace("\"traits\":false", "\"traits\":null"),
        )
        broken.forEach {
            assertNotEquals(written, it, "each case changes the text")
            assertNull(SnapshotText.read(it), it)
        }
    }

    @Test
    fun onlyTheEntriesLeftLastAreKept() {
        val visits = (1..SnapshotText.KEPT_VISITS + 5).map { EntryNavigator.Visit("entry$it") }
        val snapshot = Snapshot(GameSystem.PATHFINDER, null, false, EntryQuery(), SearchState(), visits)
        assertEquals(visits.takeLast(SnapshotText.KEPT_VISITS), SnapshotText.read(SnapshotText.write(snapshot))?.visits)
    }
}
