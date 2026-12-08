package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowserPeekTest {
    @Test
    fun aLinkOnThePageShowsItsEntryOverThePageWithoutOpeningIt() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        settle()
        val link = "entry:${SampleEntries.WYVERN}#tactics"
        assertEquals(LinkDestination.of(link), browser.peek(link, PeekPlacement.Point(300, 200)))
        settle()

        val peek = browser.peek.value!!
        assertEquals("Wyvern", peek.page.name)
        assertEquals(peek.page.html, peek.html, "a creature's page shows whole, its lore under its stats")
        assertEquals("tactics", peek.anchor)
        assertEquals(PeekPlacement.Point(300, 200), peek.place)
        assertTrue(peek.opens)
        assertEquals("Fireball", pageName)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
        assertFalse(browser.canGoBack.value)
    }

    @Test
    fun openShowsTheEntryInFullAsTheLinkAskedAndBackReturns() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.peek("entry:${SampleEntries.FIGHTER}#details")
        settle()
        assertEquals(browser.peek.value?.page?.detailsWithoutLore, browser.peek.value?.html)

        browser.openPeek()
        assertNull(browser.peek.value, "it goes at the tap, before the entry is read")
        browser.openPeek()
        settle()
        assertEquals(OpenPage(browser.page.value!!.page, EntryTab.DETAILS), browser.page.value)
        assertEquals("Fighter", pageName)
        assertEquals(EntryCategory.CLASSES, browser.browse.value.category)

        browser.back()
        settle()
        assertEquals("Fireball", pageName, "a second tap on Open didn't open the entry twice")
    }

    @Test
    fun aLinkToDetailsThePageLacksShowsThePage() = browserTest {
        browser.peek("entry:${SampleEntries.EMBER}#details")
        settle()
        assertEquals(browser.peek.value?.page?.html, browser.peek.value?.html)
    }

    @Test
    fun anEntryLinkInsideOpensInFullAndATraitLinkTakesItsPlace() = browserTest {
        browser.peek("entry:${SampleEntries.LASER}", PeekPlacement.Point(300, 200))
        settle()
        browser.follow("trait:tech")
        settle()
        assertEquals("Tech", browser.peek.value?.page?.name, "the trait of the system of the page it is on")
        assertEquals(false, browser.peek.value?.opens)
        assertEquals(PeekPlacement.Point(300, 200), browser.peek.value?.place, "where the page it is named on showed")

        browser.openPeek()
        settle()
        assertEquals("Tech", browser.peek.value?.page?.name, "a trait has no page to open")
        assertNull(pageName)

        browser.follow("entry:${SampleEntries.WYVERN}")
        settle()
        assertNull(browser.peek.value)
        assertEquals("Wyvern", pageName)
    }

    @Test
    fun theLinkTappedLastWinsAndClosingStopsOneStillBeingRead() = browserTest {
        browser.peek("entry:${SampleEntries.WYVERN}")
        browser.peek("entry:${SampleEntries.SPARK}")
        settle()
        assertEquals("Spark", browser.peek.value?.page?.name)

        browser.peek("entry:${SampleEntries.WYVERN}")
        browser.closePeek()
        settle()
        assertNull(browser.peek.value)
    }

    @Test
    fun aLinkToNoEntryOrOutOfTheAppShowsNothing() = browserTest {
        browser.peek("entry:no such entry")
        assertEquals(LinkDestination.Outside("https://example.com"), browser.peek("https://example.com"))
        assertEquals(LinkDestination.Ignored, browser.peek("javascript:alert(1)"))
        browser.openPeek()
        settle()
        assertNull(browser.peek.value)
        assertNull(pageName)
    }
}
