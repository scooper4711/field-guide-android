package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryLink
import io.github.scooper4711.fieldguide.catalog.GameSystem

/**
 * What a tapped link does: show what it leads to over the page, or follow it. [openEntry] opens a linked entry in
 * full; [pageSystem] is the system of the open page, or of the screen when none is open.
 */
internal class LinkTaps(
    private val peeks: Peeks,
    private val pageSystem: () -> GameSystem,
    private val openEntry: (EntryLink.Target) -> Unit,
) {
    /**
     * Shows what a link tapped on the open page leads to over that page: an entry's page, to read there or to open,
     * or a trait's description, for a tap at `place` in the window. The caller opens a link that leaves the app.
     */
    fun peek(link: String, place: PeekPlacement.Point): LinkDestination {
        val destination = LinkDestination.of(link)
        when (destination) {
            is LinkDestination.Entry -> peeks.show(destination.target, link, place)
            is LinkDestination.Trait -> showTrait(destination.slug, place)
            is LinkDestination.Outside, LinkDestination.Ignored -> Unit
        }
        return destination
    }

    /**
     * Follows a link tapped on a page that shows over the open one: an entry opens in full, a trait's description
     * takes the place of what shows. The caller opens a link that leaves the app.
     */
    fun follow(link: String): LinkDestination {
        val destination = LinkDestination.of(link)
        when (destination) {
            is LinkDestination.Entry -> openEntry(destination.target)
            // The trait shows where the page it is named on shows.
            is LinkDestination.Trait ->
                showTrait(destination.slug, peeks.shown.value?.place ?: PeekPlacement.Point(0, 0))
            is LinkDestination.Outside, LinkDestination.Ignored -> Unit
        }
        return destination
    }

    /**
     * Opens the entry that shows over the page in full, as its link asked for it. What shows over the page goes
     * at once, so a second tap on Open while the entry is read can't open it twice.
     */
    fun openPeek() {
        val link = peeks.shown.value?.link?.takeIf(String::isNotEmpty) ?: return
        peeks.close()
        follow(link)
    }

    /** Shows a trait's description as its system has it: the system of the page the link is on. */
    private fun showTrait(slug: String, place: PeekPlacement.Point) {
        peeks.show(slug, peeks.shown.value?.page?.system ?: pageSystem(), place)
    }
}
