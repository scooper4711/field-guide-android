package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Back like a browser's, and a link's entry shown as if chosen in the sidebar (Field Guide's R5.3). */
class BrowserBackTest {
    @Test
    fun aLinkShowsItsEntryInItsCategoryAndBackReturnsToTheEntryLeft() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.follow("entry:${SampleEntries.WYVERN}")
        settle()
        assertEquals("Wyvern", pageName)
        assertEquals(EntryCategory.BESTIARY, browser.browse.value.category)
        assertEquals("bestiary", choices[Choices.CATEGORY])
        assertTrue("Wyvern" in resultNames)
        assertTrue(browser.canGoBack.value)

        browser.back()
        settle()
        assertEquals("Fireball", pageName)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
        assertFalse(browser.canGoBack.value)

        browser.back()
        settle()
        assertNull(pageName, "with no entry left, Back closes the page")
    }

    @Test
    fun theListKeepsTheEntryThatShowedLastInViewUntilACategoryIsChosen() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.follow("entry:${SampleEntries.WYVERN}")
        settle()
        assertEquals(SampleEntries.WYVERN, browser.browse.value.inView)

        browser.back()
        browser.back()
        settle()
        assertNull(pageName)
        assertEquals(SampleEntries.FIREBALL, browser.browse.value.inView, "a phone's list is at the entry left")

        browser.chooseCategory(EntryCategory.BESTIARY)
        settle()
        assertNull(browser.browse.value.inView, "a category chosen with no entry showing starts at its top")
    }

    @Test
    fun aCategoryChosenBesideAnOpenEntryBringsItsRowIntoView() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        settle()
        browser.chooseCategory(EntryCategory.BESTIARY)
        browser.chooseCategory(EntryCategory.SPELLS, EntryQuery(text = "fire"))
        settle()
        assertEquals(SampleEntries.FIREBALL, browser.browse.value.inView, "as after a search group's All")
    }

    @Test
    fun choosingInAListLeavesTheEntryForBackToo() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.open(SampleEntries.SPARK)
        settle()
        assertTrue(browser.canGoBack.value)

        browser.back()
        settle()
        assertEquals("Fireball", pageName)
    }

    @Test
    fun aSearchThatHidesTheLinkedEntryIsDroppedAndOneThatShowsItStays() = browserTest {
        browser.update(EntryQuery(text = "spark"))
        browser.follow("entry:${SampleEntries.SPARK}")
        settle()
        assertEquals("spark", browser.browse.value.query.text)

        browser.follow("entry:${SampleEntries.FIREBALL}")
        settle()
        assertEquals(EntryQuery(), browser.browse.value.query)
        assertTrue("Fireball" in resultNames)
    }

    @Test
    fun aLinkClosesSearchEverythingForTheEntrysList() = browserTest {
        browser.openSearch()
        browser.follow("entry:${SampleEntries.WYVERN}")
        settle()
        assertFalse(browser.search.value.isOpen)
        assertEquals(EntryCategory.BESTIARY, browser.browse.value.category)
    }

    @Test
    fun backReturnsToThePlaceTheReaderHadScrolledTo() = browserTest {
        browser.follow("entry:${SampleEntries.FIGHTER}#key-attribute")
        settle()
        assertEquals("key-attribute", browser.page.value?.anchor)
        browser.scrolled(to = 480)
        assertEquals(0, browser.page.value?.scroll, "scrolling redraws nothing")

        browser.open(SampleEntries.FIREBALL)
        settle()
        assertEquals(OpenPage(browser.page.value!!.page), browser.page.value, "a chosen entry opens at its top")

        browser.back()
        settle()
        assertEquals("Fighter", pageName)
        assertEquals(OpenPage(browser.page.value!!.page, scroll = 480), browser.page.value, "there, not at the heading")

        browser.showTab(EntryTab.DETAILS)
        assertEquals(0, browser.page.value?.scroll)
    }

    @Test
    fun backReturnsToTheTabTheEntryWasLeftOn() = browserTest {
        browser.follow("entry:${SampleEntries.FIGHTER}#key-attribute")
        settle()
        browser.showTab(EntryTab.DETAILS)
        browser.open(SampleEntries.FIREBALL)
        settle()

        browser.back()
        settle()
        assertEquals(OpenPage(browser.page.value!!.page, EntryTab.DETAILS), browser.page.value)
        assertEquals("Fighter", pageName)
        assertEquals(EntryCategory.CLASSES, browser.browse.value.category)
    }

    @Test
    fun aSystemSwitchForgetsTheEntriesLeft() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.open(SampleEntries.SPARK)
        settle()
        browser.chooseSystem(GameSystem.STARFINDER)
        settle()
        assertNull(pageName)
        assertFalse(browser.canGoBack.value)

        browser.back()
        settle()
        assertNull(pageName)
    }

    @Test
    fun anEntryOfTheOtherSystemOpensWithoutTouchingTheLists() = browserTest {
        browser.update(EntryQuery(text = "spark"))
        browser.openSearch()
        browser.follow("entry:${SampleEntries.LASER}")
        settle()
        assertEquals("Laser", pageName)
        assertEquals(GameSystem.PATHFINDER, browser.browse.value.system)
        assertEquals("spark", browser.browse.value.query.text)
        assertTrue(browser.search.value.isOpen)
    }

    @Test
    fun changesOfThePageHappenInTheOrderAskedFor() = browserTest {
        browser.open(SampleEntries.FIREBALL)
        browser.follow("entry:${SampleEntries.WYVERN}")
        browser.back()
        settle()
        assertEquals("Fireball", pageName)
        assertEquals(EntryCategory.SPELLS, browser.browse.value.category)
    }
}
