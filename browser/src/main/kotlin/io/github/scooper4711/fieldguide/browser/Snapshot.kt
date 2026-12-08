package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.GameSystem

/**
 * What is on screen, to bring back when the system closed the app in the background: the list's search and filters,
 * Search Everything, and the entry that shows with those left for it. What the user chose for good (the system, the
 * category, a creature's tab) is in `Choices` instead.
 */
internal data class Snapshot(
    val system: GameSystem,
    val category: EntryCategory?,
    val isListOpen: Boolean,
    val query: EntryQuery,
    val search: SearchState,
    /** The entries left, the most recent last, then the one that shows; none when no page does. */
    val visits: List<EntryNavigator.Visit>,
)
