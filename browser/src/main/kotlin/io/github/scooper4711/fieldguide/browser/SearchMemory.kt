package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.GlobalSearch
import kotlinx.coroutines.delay

/** A list's search of its entries' text. */
internal data class TextSearch(val text: String, val category: EntryCategory, val system: GameSystem) {
    companion object {
        /** The search `state` asks for; null when it searches names or shows no list. */
        fun of(state: BrowseState): TextSearch? {
            val category = state.category?.takeIf { state.query.searchesText } ?: return null
            return TextSearch(state.query.text, category, state.system)
        }
    }
}

/** What the searches read from the catalog, kept so the same question isn't asked twice running. */
internal class SearchMemory(private val reader: CatalogReader) {
    private var everything: Pair<GameSystem, GlobalSearch>? = null
    private var textMatches: Pair<TextSearch, Set<String>>? = null

    /**
     * The entries whose text matches. A new search waits a moment first: SQLite can't be stopped once it runs, so a
     * query for every letter typed would queue up behind the one before, and the first letters match most of the
     * catalog. The last search's matches are kept, so a change of filter or sort asks nothing and waits for nothing.
     */
    suspend fun matches(wanted: TextSearch): Set<String> {
        textMatches?.takeIf { it.first == wanted }?.let { return it.second }
        if (wanted.text.isNotBlank()) delay(Browser.TEXT_SEARCH_DELAY)
        val found = reader.search(emptySet()) { it.search(wanted.text, wanted.category, wanted.system) }
        textMatches = wanted to found
        return found
    }

    /** Every entry of `system`, for the search across categories; read once per system. */
    suspend fun everything(system: GameSystem): GlobalSearch {
        everything?.takeIf { it.first == system }?.let { return it.second }
        val all = GlobalSearch(reader.lists(emptyList()) { it.summaries(system) })
        everything = system to all
        return all
    }
}
