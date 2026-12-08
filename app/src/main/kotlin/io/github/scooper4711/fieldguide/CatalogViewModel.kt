package io.github.scooper4711.fieldguide

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.catalog.CatalogException
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryLink
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.GlobalSearch
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the screens show and what the user does to it: the lists, the open pages and the search. */
class CatalogViewModel(application: Application) : AndroidViewModel(application) {
    var browse by mutableStateOf(BrowseState())
        private set

    /** The pages opened one from another; the last one shows. */
    var pages by mutableStateOf(emptyList<OpenPage>())
        private set

    /** The trait whose description shows over the page. */
    var trait by mutableStateOf<EntryPage?>(null)
        private set

    var search by mutableStateOf(SearchState())
        private set

    /** Why the catalog can't be read, for the user; null while it can. */
    var failure by mutableStateOf<String?>(null)
        private set

    private lateinit var catalog: Catalog

    /** A connection of its own, so a slow text search never holds up a list or a page. */
    private lateinit var searcher: Catalog
    private var everything: Pair<GameSystem, GlobalSearch>? = null
    private var loadJob: Job? = null
    private var resultsJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val isOpen = withContext(Dispatchers.IO) { openCatalog() }
            if (isOpen) chooseSystem(browse.system)
        }
    }

    fun chooseSystem(system: GameSystem) {
        viewModelScope.launch {
            val categories = read(emptyList()) { it.categories(system) }
            val category = browse.category?.takeIf(categories::contains)
            browse = BrowseState(isLoading = false, system = system, categories = categories)
            pages = emptyList()
            search = SearchState()
            chooseCategory(category)
        }
    }

    /** Shows `category`'s list, searched for `text`; null shows no list. */
    fun chooseCategory(category: EntryCategory?, text: String = "") {
        search = search.copy(isOpen = false)
        browse = browse.copy(category = category, entries = emptyList(), results = emptyList(),
                             query = EntryQuery(text = text))
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val system = browse.system
            val entries = if (category == null) emptyList() else read(emptyList()) { it.summaries(category, system) }
            browse = browse.copy(entries = entries)
            refreshResults()
        }
    }

    fun update(query: EntryQuery) {
        browse = browse.copy(query = query)
        refreshResults()
    }

    /** Opens an entry from a list, in place of the pages that were open. */
    fun open(id: String) {
        viewModelScope.launch {
            val page = read(null) { it.page(id) } ?: return@launch
            pages = listOf(OpenPage(page))
        }
    }

    /** Follows a link a page's reader tapped. False when the link isn't one of the catalog's. */
    fun follow(link: String): Boolean {
        when {
            link.startsWith(ENTRY_LINK) -> openLinked(EntryLink.entry(of = Uri.decode(link.removePrefix(ENTRY_LINK))))
            link.startsWith(TRAIT_LINK) -> showTrait(Uri.decode(link.removePrefix(TRAIT_LINK)))
            else -> return false
        }
        return true
    }

    /** Leaves the page that shows for the one it was opened from. */
    fun back() {
        pages = pages.dropLast(1)
    }

    fun showDetails(showsDetails: Boolean) {
        val open = pages.lastOrNull() ?: return
        pages = pages.dropLast(1) + open.copy(showsDetails = showsDetails, anchor = "")
    }

    fun closeTrait() {
        trait = null
    }

    fun openSearch() {
        search = search.copy(isOpen = true)
    }

    fun closeSearch() {
        search = search.copy(isOpen = false)
    }

    fun searchEverything(text: String, searchesText: Boolean) {
        search = search.copy(text = text, searchesText = searchesText)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val system = browse.system
            val all = everything(system)
            val groups = if (searchesText) all.byIDs(readSearch(emptyList()) { it.rankedSearch(text, system) })
            else withContext(Dispatchers.Default) { all.byName(text) }
            search = search.copy(groups = groups)
        }
    }

    override fun onCleared() {
        if (::catalog.isInitialized) catalog.close()
        if (::searcher.isInitialized) searcher.close()
    }

    /** Copies the catalog into place and opens it; false, with `failure` set, when that can't be done. */
    private fun openCatalog(): Boolean = try {
        val path = CatalogInstaller(getApplication()).install()
        catalog = Catalog(path)
        searcher = Catalog(path)
        true
    } catch (problem: IOException) {
        failure = "Field Guide couldn't unpack its catalog: ${problem.message}"
        false
    } catch (problem: CatalogException) {
        failure = problem.message
        false
    }

    private fun openLinked(target: EntryLink.Target) {
        viewModelScope.launch {
            val page = read(null) { it.page(target.id) } ?: return@launch
            trait = null
            pages = pages + OpenPage(page, showsDetails = target.isDetails && page.details.isNotEmpty(),
                                     anchor = target.anchor)
        }
    }

    private fun showTrait(slug: String) {
        val system = pages.lastOrNull()?.page?.system ?: browse.system
        viewModelScope.launch { trait = read(null) { it.trait(slug, system) } }
    }

    /** Shows the query's results; a newer query's replace an older one's that is still being worked out. */
    private fun refreshResults() {
        resultsJob?.cancel()
        resultsJob = viewModelScope.launch { showResults() }
    }

    /** Applies the query to the category's entries, with the catalog's matches when it searches their text. */
    private suspend fun showResults() {
        val state = browse
        val category = state.category
        val matches = if (state.query.searchesText && category != null) {
            readSearch(emptySet()) { it.search(state.query.text, category, state.system) }
        } else {
            null
        }
        val results = withContext(Dispatchers.Default) { state.query.apply(state.entries, matches) }
        browse = browse.copy(results = results)
    }

    /** Every entry of `system`, for the search across categories; read once per system. */
    private suspend fun everything(system: GameSystem): GlobalSearch {
        everything?.takeIf { it.first == system }?.let { return it.second }
        val all = GlobalSearch(read(emptyList()) { it.summaries(system) })
        everything = system to all
        return all
    }

    private suspend fun <Result> read(fallback: Result, block: (Catalog) -> Result): Result =
        reading(catalog, fallback, block)

    private suspend fun <Result> readSearch(fallback: Result, block: (Catalog) -> Result): Result =
        reading(searcher, fallback, block)

    /** What `block` reads from `source`, off the main thread; `fallback`, with `failure` set, when it can't. */
    private suspend fun <Result> reading(source: Catalog, fallback: Result, block: (Catalog) -> Result): Result =
        withContext(Dispatchers.IO) {
            try {
                block(source)
            } catch (problem: CatalogException) {
                failure = problem.message
                fallback
            }
        }

    private companion object {
        const val ENTRY_LINK = "entry:"
        const val TRAIT_LINK = "trait:"
    }
}
