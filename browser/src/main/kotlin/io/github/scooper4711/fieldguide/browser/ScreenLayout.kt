package io.github.scooper4711.fieldguide.browser

/** How many columns a window has room for. */
enum class ScreenLayout {
    /** A phone: the sidebar, the list or the page, one at a time. */
    ONE_PANE,

    /** A tablet held upright: the list and the page, with the sidebar a tap away. */
    TWO_PANES,

    /** A tablet in landscape: the sidebar, the list and the page, as on the iPad. */
    THREE_PANES,
    ;

    /** Whether a window this high has room to show a linked page in a popover at its link, not in a sheet. */
    fun hasRoomForPopover(height: Float): Boolean = this != ONE_PANE && height >= TABLET_SIDE

    companion object {
        private const val THREE_PANE_WIDTH = 900f
        private val sidebar = 230f..320f
        private val drawer = 300f..360f
        private val list = 240f..340f
        private const val LIST_SHARE = 0.42f
        private const val NARROW_BAR = 300f

        /** A tablet's shorter side is at least this; a phone's is less, however it is held. */
        private const val TABLET_SIDE = 600f

        /** The sidebar's width beside the list: wider for larger text, so its words don't break. */
        fun sidebarWidth(fontScale: Float): Float = (sidebar.start * fontScale).coerceIn(sidebar)

        /** The sidebar's width as a drawer, which also grows with the text. */
        fun drawerWidth(fontScale: Float): Float = (drawer.start * fontScale).coerceIn(drawer)

        /**
         * The list's width, where it has `room` to share with the page: narrower in a small window, so the page
         * keeps the larger part.
         */
        fun listWidth(room: Float): Float = (room * LIST_SHARE).coerceIn(list)

        /** Whether a pane's bar this wide has no room for its title, at this text size, between the buttons. */
        fun stacksPaneTitle(barWidth: Float, fontScale: Float): Boolean = barWidth / fontScale < NARROW_BAR

        /** The layout of a window of this size, in density-independent pixels. */
        fun of(width: Float, height: Float): ScreenLayout = when {
            width >= THREE_PANE_WIDTH -> THREE_PANES
            width >= TABLET_SIDE && height >= TABLET_SIDE -> TWO_PANES
            else -> ONE_PANE
        }
    }
}
