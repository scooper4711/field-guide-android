package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryPage
import kotlin.math.max
import kotlin.math.min

/**
 * A linked page shown over the page that names it, before it is opened in full: an entry's, as the link asks for
 * it (its Details, a heading), or a trait's description, which has no page to open.
 */
data class Peek(
    val page: EntryPage,
    val html: String,
    val anchor: String = "",
    val link: String = "",
    /**
     * Where the link was tapped on the open page, in the window, in pixels: where a popover goes. It is kept with
     * the peek, which outlives the screen that drew it when the device is turned.
     */
    val place: PeekPlacement.Point = PeekPlacement.Point(0, 0),
) {
    /** Whether Open shows the page in full. */
    val opens: Boolean get() = link.isNotEmpty()
}

/**
 * Where a link's popover goes in a window, in pixels: under the place tapped when it fits there at its full height
 * or there is more room than above, else over it; no taller than the room on that side, and inside the window's
 * sides. The side depends only on the tap, so a popover doesn't jump while its page loads and it grows.
 */
class PeekPlacement(private val tap: Point, private val window: Size, limit: Size, private val gap: Int) {
    data class Point(val x: Int, val y: Int)
    data class Size(val width: Int, val height: Int)

    private val roomBelow = window.height - tap.y - 2 * gap
    private val roomAbove = tap.y - 2 * gap

    val isBelow: Boolean = roomBelow >= limit.height || roomBelow >= roomAbove

    /** The most the popover may measure. */
    val size = Size(
        width = max(min(limit.width, window.width - 2 * gap), 0),
        height = max(min(limit.height, if (isBelow) roomBelow else roomAbove), 0),
    )

    /** The top left corner of a popover that measures `popover`. */
    fun corner(popover: Size): Point {
        val rightmost = max(window.width - popover.width - gap, gap)
        val left = (tap.x - popover.width / 2).coerceIn(gap, rightmost)
        return Point(left, if (isBelow) tap.y + gap else tap.y - gap - popover.height)
    }
}
