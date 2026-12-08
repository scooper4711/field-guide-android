package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.browser.EntryNavigator.Visit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryNavigatorTest {
    private val navigator = EntryNavigator()

    @Test
    fun choosingInAListIsHistoryAndChoosingTheSameEntryIsnt() {
        navigator.choose("goblin")
        assertFalse(navigator.canGoBack)

        navigator.choose("goblin")
        navigator.choose("ogre")
        assertEquals(listOf(Visit("goblin")), navigator.history)
        assertEquals(Visit("goblin"), navigator.goBack())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun anOpenedLinkLeavesTheEntryAsItWasEvenForTheSameEntry() {
        navigator.choose("fighter")
        navigator.showDetails(true)
        navigator.open(Visit("fighter", anchor = "key-attribute"))
        navigator.open(Visit("ogre", anchor = "tactics"))
        assertEquals(Visit("ogre", anchor = "tactics"), navigator.current)

        assertEquals(Visit("fighter", anchor = "key-attribute"), navigator.goBack())
        assertEquals(Visit("fighter", showsDetails = true), navigator.goBack())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun anEntryLeftAtAHeadingComesBackAtIt() {
        navigator.choose("goblin")
        navigator.open(Visit("ogre", anchor = "tactics"))
        navigator.choose("goblin")
        assertEquals(Visit("ogre", anchor = "tactics"), navigator.goBack())
    }

    @Test
    fun turningATabDropsTheHeadingAndWithoutAnEntryDoesNothing() {
        navigator.showDetails(true)
        assertNull(navigator.current)

        navigator.open(Visit("fighter", anchor = "key-attribute"))
        navigator.showDetails(true)
        assertEquals(Visit("fighter", showsDetails = true), navigator.current)
    }

    @Test
    fun backWithNothingLeftShowsNoEntryAndForgettingDropsEverything() {
        navigator.choose("goblin")
        assertNull(navigator.goBack())
        assertNull(navigator.current)

        navigator.choose("goblin")
        navigator.choose("ogre")
        assertTrue(navigator.canGoBack)
        navigator.forget()
        assertFalse(navigator.canGoBack)
        assertNull(navigator.current)
    }
}
