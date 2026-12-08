package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.browser.PeekPlacement.Point
import io.github.scooper4711.fieldguide.browser.PeekPlacement.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PeekPlacementTest {
    private val window = Size(1000, 800)
    private val limit = Size(460, 560)

    private fun placement(tap: Point, window: Size = this.window) = PeekPlacement(tap, window, limit, gap = 10)

    @Test
    fun aPopoverGoesUnderTheTapWhereItFitsAtFullHeight() {
        val placement = placement(Point(500, 200))
        assertTrue(placement.isBelow)
        assertEquals(limit, placement.size)
        assertEquals(Point(270, 210), placement.corner(Size(460, 300)))
    }

    @Test
    fun itGoesOverTheTapWhenThereIsMoreRoomAndGrowsUpward() {
        val placement = placement(Point(500, 600))
        assertFalse(placement.isBelow)
        assertEquals(Size(460, 560), placement.size)
        assertEquals(Point(270, 290), placement.corner(Size(460, 300)))
        assertEquals(Point(270, 30), placement.corner(Size(460, 560)))
    }

    @Test
    fun itIsNoTallerThanTheRoomOnItsSide() {
        assertEquals(Size(460, 380), placement(Point(500, 400)).size, "under: 800 - 400 - two gaps")
        assertEquals(Size(460, 430), placement(Point(500, 450)).size, "over: 450 - two gaps")
        assertTrue(placement(Point(500, 400)).isBelow, "under when the room is the same")
    }

    @Test
    fun itStaysInsideTheWindowsSides() {
        assertEquals(10, placement(Point(40, 200)).corner(Size(460, 300)).x)
        assertEquals(530, placement(Point(990, 200)).corner(Size(460, 300)).x)
    }

    @Test
    fun aNarrowOrTinyWindowGivesWhatRoomThereIs() {
        val narrow = placement(Point(150, 100), window = Size(300, 800))
        assertEquals(280, narrow.size.width)
        assertEquals(10, narrow.corner(Size(280, 300)).x)
        assertEquals(10, narrow.corner(Size(400, 300)).x, "a popover wider than the window starts at the gap")
        assertEquals(Size(0, 0), placement(Point(5, 5), window = Size(15, 15)).size)
    }
}
