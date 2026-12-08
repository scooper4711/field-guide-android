package io.github.scooper4711.fieldguide.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScreenLayoutTest {
    @Test
    fun aWideWindowHasThreePanes() {
        assertEquals(ScreenLayout.THREE_PANES, ScreenLayout.of(1280f, 800f))
        assertEquals(ScreenLayout.THREE_PANES, ScreenLayout.of(900f, 400f))
    }

    @Test
    fun aTabletHeldUprightHasTwoPanes() {
        assertEquals(ScreenLayout.TWO_PANES, ScreenLayout.of(800f, 1280f))
        assertEquals(ScreenLayout.TWO_PANES, ScreenLayout.of(600f, 600f))
    }

    @Test
    fun aPhoneHasOnePaneHoweverItIsHeld() {
        assertEquals(ScreenLayout.ONE_PANE, ScreenLayout.of(411f, 900f))
        assertEquals(ScreenLayout.ONE_PANE, ScreenLayout.of(850f, 390f))
        assertEquals(ScreenLayout.ONE_PANE, ScreenLayout.of(599f, 1000f))
    }

    @Test
    fun aPopoverNeedsColumnsAndHeight() {
        assertTrue(ScreenLayout.TWO_PANES.hasRoomForPopover(1280f))
        assertTrue(ScreenLayout.THREE_PANES.hasRoomForPopover(600f))
        assertFalse(ScreenLayout.THREE_PANES.hasRoomForPopover(400f))
        assertFalse(ScreenLayout.ONE_PANE.hasRoomForPopover(1000f))
    }

    @Test
    fun theSidebarWidensWithTheTextUpToALimit() {
        assertEquals(230f, ScreenLayout.sidebarWidth(0.85f))
        assertEquals(230f, ScreenLayout.sidebarWidth(1f))
        assertEquals(276f, ScreenLayout.sidebarWidth(1.2f))
        assertEquals(320f, ScreenLayout.sidebarWidth(2f))
        assertEquals(300f, ScreenLayout.drawerWidth(1f))
        assertEquals(360f, ScreenLayout.drawerWidth(2f))
    }
}
