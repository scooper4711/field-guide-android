package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.PageDescription

/** One side of an entry's page. */
enum class EntryTab {
    OVERVIEW,
    DETAILS,
    STATS,
    LORE,
}

/**
 * The tabs an entry's page has, and what each shows: an ancestry's or class's Overview and Details, a deity's
 * Overview and Lore, a creature's Stats and Lore. A page with one side has none.
 */
class PageTabs(private val page: EntryPage) {
    /** A deity's or creature's lore: the user's books' where they have any, else the page's own description. */
    private val lore = page.bookLore.ifEmpty { page.lore }

    val tabs: List<EntryTab> = when {
        page.details.isNotEmpty() -> listOf(EntryTab.OVERVIEW, EntryTab.DETAILS)
        lore.isEmpty() -> emptyList()
        page.category == EntryCategory.DEITIES -> listOf(EntryTab.OVERVIEW, EntryTab.LORE)
        page.category == EntryCategory.BESTIARY -> listOf(EntryTab.STATS, EntryTab.LORE)
        // Every other page's description is its body, not lore beside it.
        else -> emptyList()
    }

    /** Whether the tabs are a creature's, whose choice is kept for every creature. */
    val areCreatures: Boolean get() = EntryTab.STATS in tabs

    /** The tab that shows when `wanted` is asked for: that one where the page has it, else the page's first. */
    fun tab(wanted: EntryTab?): EntryTab = wanted?.takeIf(tabs::contains) ?: tabs.firstOrNull() ?: EntryTab.OVERVIEW

    /** What `tab` shows. A deity's lore leaves its overview; a creature's stats keep the description under them. */
    fun html(tab: EntryTab): String = when (this.tab(tab)) {
        EntryTab.DETAILS -> page.shownDetails
        EntryTab.LORE -> lore
        EntryTab.OVERVIEW -> if (EntryTab.LORE in tabs) PageDescription.removingSection(page.html) else page.html
        EntryTab.STATS -> page.html
    }
}
