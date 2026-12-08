package io.github.scooper4711.fieldguide.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Search Everything opened from a hardware keyboard (A2.12). */
class BrowserKeyboardTest {
    @Test
    fun theSearchOpensReadyForTypingUntilItsFieldHasTheInput() = browserTest {
        browser.searchFromKeyboard()
        assertTrue(browser.search.value.isOpen)
        assertTrue(browser.search.value.wantsFocus)

        browser.searchFocused()
        assertTrue(browser.search.value.isOpen)
        assertFalse(browser.search.value.wantsFocus)
    }

    @Test
    fun aSearchClosedBeforeItsFieldShowedAsksForNothingLater() = browserTest {
        browser.searchFromKeyboard()
        browser.closeSearch()
        browser.openSearch()
        assertEquals(SearchState(isOpen = true), browser.search.value)
    }
}
