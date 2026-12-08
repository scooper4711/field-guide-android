package io.github.scooper4711.fieldguide.browser

/**
 * Where the page column is and has been, so Back works like a browser's: the entry that shows, and each entry
 * left for another, however it was left (a link, the list, Search Everything).
 */
class EntryNavigator {
    /**
     * An entry as it shows or as it was left: which, on which tab, at which heading, and how far its reader had
     * scrolled, as the page's view counts it. No tab is the page's first.
     */
    data class Visit(val id: String, val tab: EntryTab? = null, val anchor: String = "", val scroll: Int = 0)

    var current: Visit? = null
        private set

    /** The entries left, the most recent last. */
    var history: List<Visit> = emptyList()
        private set

    val canGoBack: Boolean get() = history.isNotEmpty()

    /** Shows the entry chosen in a list or a search, from its top. Choosing the one that shows leaves nothing. */
    fun choose(id: String) {
        if (current?.id == id) return
        leave(to = Visit(id))
    }

    /** Shows a linked entry as the link says, leaving the one that shows, even when it is the same entry. */
    fun open(visit: Visit) = leave(to = visit)

    /** Notes the tab the entry that shows was turned to, so Back returns to it there. */
    fun showTab(tab: EntryTab) {
        current = current?.copy(tab = tab, anchor = "", scroll = 0)
    }

    /** Notes how far the entry that shows is scrolled, so Back returns to it there. */
    fun scrolled(to: Int) {
        current = current?.copy(scroll = to)
    }

    /** Back to the entry left last, as it was left; null, with no entry showing, when none was. */
    fun goBack(): Visit? {
        current = history.lastOrNull()
        history = history.dropLast(1)
        return current
    }

    /** Every entry left, the most recent last, then the one that shows: what `restore` takes. */
    val visits: List<Visit> get() = history + listOfNotNull(current)

    /** Brings back what `visits` held: the last one shows and the others were left for it. */
    fun restore(visits: List<Visit>) {
        history = visits.dropLast(1)
        current = visits.lastOrNull()
    }

    /** Forgets the entry that shows and those left, for a switch of system, whose lists don't hold them. */
    fun forget() {
        current = null
        history = emptyList()
    }

    private fun leave(to: Visit) {
        current?.let { history = history + it }
        current = to
    }
}
