package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.GlobalSearch

/** The sidebar's choices and the list they give. */
data class BrowseState(
    val isLoading: Boolean = true,
    val system: GameSystem = GameSystem.PATHFINDER,
    val categories: List<EntryCategory> = emptyList(),
    val category: EntryCategory? = null,
    /**
     * Whether the category's list is what a phone shows, in place of the sidebar. A wide screen shows both and
     * doesn't ask.
     */
    val isListOpen: Boolean = false,
    /**
     * The entry whose row the list brings into view: the one that shows, or the one that showed last, so a phone's
     * list is at it when its page closes. None once the user chooses a category with no entry showing, as on a
     * phone: that list starts at its top.
     */
    val inView: String? = null,
    /** Every entry of the category. */
    val entries: List<EntrySummary> = emptyList(),
    val query: EntryQuery = EntryQuery(),
    /** The entries the query leaves, in its order. */
    val results: List<EntrySummary> = emptyList(),
)

/**
 * A page the user opened, with what it shows: which of its tabs, and where it opens: at a heading, or as far down
 * as its reader had scrolled when they left it (`scroll`, as the page's view counts it; 0 is the top).
 */
data class OpenPage(
    val page: EntryPage,
    val tab: EntryTab = EntryTab.OVERVIEW,
    val anchor: String = "",
    val scroll: Int = 0,
) {
    /** The page's tabs; none when it has one side only. */
    val tabs: List<EntryTab> get() = PageTabs(page).tabs

    /** What the tab that shows holds, as HTML. */
    val html: String get() = PageTabs(page).html(tab)
}

/** The search across every category of the system. */
data class SearchState(
    val isOpen: Boolean = false,
    val text: String = "",
    /** When true, the entries' whole text is searched instead of their names. */
    val searchesText: Boolean = false,
    val groups: List<GlobalSearch.Group> = emptyList(),
    /** Whether the search's field is to take the keyboard's input, until it has. */
    val wantsFocus: Boolean = false,
) {
    /** The same search in one category's list, for a group's "All": the list then shows what the group counted. */
    val listQuery: EntryQuery get() = EntryQuery(text = text, searchesText = searchesText)
}
