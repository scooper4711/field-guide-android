package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What Search Everything reads with: the catalog, what it remembers of it, and where the matching is worked out. */
internal class SearchSources(
    val reader: CatalogReader,
    val memory: SearchMemory,
    val dispatchers: BrowserDispatchers,
)

/** The search across every category of the system `system` gives. The text typed last wins. */
internal class EverythingSearch(
    private val scope: CoroutineScope,
    private val sources: SearchSources,
    private val system: () -> GameSystem,
) {
    private val mutableState = MutableStateFlow(SearchState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null

    fun open() {
        mutableState.value = state.value.copy(isOpen = true)
    }

    /** Opens the search ready for typing, as a keyboard shortcut does. */
    fun openForTyping() {
        mutableState.value = state.value.copy(isOpen = true, wantsFocus = true)
    }

    fun close() {
        mutableState.value = state.value.copy(isOpen = false, wantsFocus = false)
    }

    /** Notes that the search's field has the keyboard's input now. */
    fun focused() {
        mutableState.value = state.value.copy(wantsFocus = false)
    }

    /** Drops the matches, which are of the system left. */
    fun clearMatches() {
        mutableState.value = state.value.copy(groups = emptyList())
    }

    /** Shows the search as `saved` has it, and looks for its matches again. */
    fun restore(saved: SearchState) {
        mutableState.value = saved
        again()
    }

    /** Looks again for the text there is; with none it would read every entry of the system for nothing. */
    fun again() {
        if (state.value.text.isNotBlank()) look(state.value.text, state.value.searchesText)
    }

    fun look(text: String, searchesText: Boolean) {
        mutableState.value = state.value.copy(text = text, searchesText = searchesText)
        job?.cancel()
        job = scope.launch {
            if (searchesText && text.isNotBlank()) delay(Browser.TEXT_SEARCH_DELAY)
            val system = system()
            val all = sources.memory.everything(system)
            val groups = if (searchesText) {
                all.byIDs(sources.reader.search(emptyList()) { it.rankedSearch(text, system) })
            } else {
                withContext(sources.dispatchers.computing) { all.byName(text) }
            }
            mutableState.value = state.value.copy(groups = groups)
        }
    }
}
