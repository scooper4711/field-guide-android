package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/** The lore of the user's books, on every way to a page. */
class BrowserLoreTest {
    private val setup = BrowserSetup(lore = { it.copy(bookLore = "<p>${it.name}'s lore.</p>") })
    private val BrowserFixture.shown get() = browser.page.value?.html

    @Test
    fun anOpenedPageHasItAndSoDoesBack() = browserTest(setup) {
        browser.open(SampleEntries.EMBER)
        settle()
        browser.showTab(EntryTab.LORE)
        assertEquals("<p>Ember's lore.</p>", shown)
        browser.open(SampleEntries.FIREBALL)
        settle()
        browser.back()
        settle()
        assertEquals("<p>Ember's lore.</p>", shown)
    }

    @Test
    fun aLinkToDetailsShowsItOverThePageAndInFull() = browserTest(setup) {
        browser.open(SampleEntries.FIREBALL)
        browser.peek("entry:${SampleEntries.FIGHTER}#details")
        settle()
        assertContains(browser.peek.value!!.html, "<p>Fighter's lore.</p>")
        browser.openPeek()
        settle()
        assertContains(shown.orEmpty(), "<p>Fighter's lore.</p>")
    }

    @Test
    fun aDeityOverThePageShowsWithoutIt() = browserTest(setup) {
        browser.open(SampleEntries.FIREBALL)
        browser.peek("entry:${SampleEntries.EMBER}")
        settle()
        assertFalse("Ember's lore" in browser.peek.value!!.html)
    }

    @Test
    fun aPageThatIsReadAgainShowsTheNewLoreWhereTheReaderWas() {
        var lore = "Old."
        browserTest(BrowserSetup(lore = { it.copy(bookLore = "<p>$lore</p>") })) {
            browser.readAgain()
            settle()
            assertEquals(null, pageName)
            browser.open(SampleEntries.EMBER)
            settle()
            browser.showTab(EntryTab.LORE)
            browser.scrolled(to = 40)
            val before = browser.page.value
            browser.readAgain()
            settle()
            assertSame(before, browser.page.value, "nothing new to draw")
            lore = "New."
            browser.readAgain()
            settle()
            assertEquals("<p>New.</p>" to 40, shown to browser.page.value?.scroll)
            assertFalse(browser.canGoBack.value)
        }
    }

    @Test
    fun aScreenThatComesBackHasIt() {
        var kept = ""
        browserTest(setup) {
            browser.chooseCategory(EntryCategory.DEITIES)
            browser.open(SampleEntries.EMBER)
            settle()
            browser.showTab(EntryTab.LORE)
            kept = browser.snapshot()
        }
        browserTest(BrowserSetup(lore = setup.lore, saved = kept)) { assertEquals("<p>Ember's lore.</p>", shown) }
    }
}
