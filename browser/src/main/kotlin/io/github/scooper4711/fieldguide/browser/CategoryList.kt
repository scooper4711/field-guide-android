package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The category's list in [state]: its entries read from the catalog, and the query's results. A newer category or
 * query replaces an older one's work that is still running.
 */
internal class CategoryList(
    private val scope: CoroutineScope,
    private val sources: SearchSources,
    private val state: MutableStateFlow<BrowseState>,
) {
    private var loadJob: Job? = null
    private var resultsJob: Job? = null

    /** Loads `category`'s entries and applies `query`; null, in a system without categories, shows no list. */
    fun show(category: EntryCategory?, query: EntryQuery) {
        state.value = state.value.copy(category = category, entries = emptyList(), results = emptyList(),
                                       query = query)
        // A search still running for the category left mustn't show its results under this one.
        resultsJob?.cancel()
        loadJob?.cancel()
        loadJob = scope.launch {
            val system = state.value.system
            val entries = category?.let {
                sources.reader.lists(emptyList()) { catalog -> catalog.summaries(it, system) }
            }
            state.value = state.value.copy(entries = entries.orEmpty())
            refreshResults()
        }
    }

    fun update(query: EntryQuery) {
        state.value = state.value.copy(query = query)
        refreshResults()
    }

    /** Shows the query's results; a newer query's replace an older one's that is still being worked out. */
    private fun refreshResults() {
        resultsJob?.cancel()
        resultsJob = scope.launch { showResults() }
    }

    /** Applies the query to the category's entries, with the catalog's matches when it searches their text. */
    private suspend fun showResults() {
        val shown = state.value
        val matches = TextSearch.of(shown)?.let { sources.memory.matches(it) }
        val results = withContext(sources.dispatchers.computing) { shown.query.apply(shown.entries, matches) }
        state.value = state.value.copy(results = results)
    }
}
