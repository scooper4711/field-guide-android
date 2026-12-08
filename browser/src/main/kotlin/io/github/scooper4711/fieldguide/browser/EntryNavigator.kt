package io.github.scooper4711.fieldguide.browser

/**
 * Where the page column is and has been, so Back works like a browser's: the entry that shows, and each entry
 * left for another, however it was left (a link, the list, Search Everything).
 */
class EntryNavigator {
    /** An entry as it shows or as it was left: which, on its Details or its overview, at which heading. */
    data class Visit(val id: String, val showsDetails: Boolean = false, val anchor: String = "")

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
    fun showDetails(showsDetails: Boolean) {
        current = current?.copy(showsDetails = showsDetails, anchor = "")
    }

    /** Back to the entry left last, as it was left; null, with no entry showing, when none was. */
    fun goBack(): Visit? {
        current = history.lastOrNull()
        history = history.dropLast(1)
        return current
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
