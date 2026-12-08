package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.catalog.CatalogException
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryLink
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.GlobalSearch
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The threads the catalog is read on and the lists are worked out on. A test passes its own. */
class BrowserDispatchers(
    val reading: CoroutineDispatcher = Dispatchers.IO,
    val computing: CoroutineDispatcher = Dispatchers.Default,
)

/**
 * What a browser is given: where the user's choices are kept, its threads, and `install`, which puts the catalog in
 * a file and gives its path. `install` runs once, off the caller's thread.
 */
class BrowserEnvironment(
    val choices: ChoiceStore = MemoryChoiceStore(),
    val dispatchers: BrowserDispatchers = BrowserDispatchers(),
    val install: () -> String,
)

/**
 * What the screens show and what the user does to it: the lists, the open pages and the search.
 *
 * Everything but reading the catalog runs on `scope`'s own thread, which is the only one that changes what the
 * screens show.
 */
class Browser(private val scope: CoroutineScope, environment: BrowserEnvironment) : AutoCloseable {
    private val choices = Choices(environment.choices)
    private val dispatchers = environment.dispatchers
    private val install = environment.install

    private val mutableBrowse = MutableStateFlow(BrowseState(system = choices.system))
    val browse = mutableBrowse.asStateFlow()

    /** The pages opened one from another; the last one shows. */
    private val mutablePages = MutableStateFlow(emptyList<OpenPage>())
    val pages = mutablePages.asStateFlow()

    /** The trait whose description shows over the page. */
    private val mutableTrait = MutableStateFlow<EntryPage?>(null)
    val trait = mutableTrait.asStateFlow()

    private val mutableSearch = MutableStateFlow(SearchState())
    val search = mutableSearch.asStateFlow()

    /** Why the catalog can't be read, for the user; null while it can. */
    private val mutableFailure = MutableStateFlow<String?>(null)
    val failure = mutableFailure.asStateFlow()

    private var catalogs: OpenCatalogs? = null
    private var everything: Pair<GameSystem, GlobalSearch>? = null
    private var textMatches: Pair<TextSearch, Set<String>>? = null
    /** The system asked for last, which may not show yet. */
    private var wantedSystem = choices.system
    private var systemJob: Job? = null
    private var loadJob: Job? = null
    private var resultsJob: Job? = null
    private var searchJob: Job? = null

    /** Installs and opens the catalog, then shows the system and the category the user chose last. */
    fun start() {
        // Not kept as `systemJob`: a system chosen while the catalog opens mustn't stop the opening.
        scope.launch {
            catalogs = withContext(dispatchers.reading) { open() }
            if (catalogs != null) systemJob = scope.launch { show(wantedSystem, EntryQuery()) }
        }
    }

    /**
     * Shows the other system. The filters are the system left's, whose traits, sources and levels may not exist
     * here, so they go; the search text still applies. Search Everything looks again, in the new system.
     */
    fun chooseSystem(system: GameSystem) {
        if (system == wantedSystem) return
        wantedSystem = system
        choices.system = system
        // While the catalog opens, the choice is only noted: the opening shows the system wanted when it is done.
        if (catalogs == null) return
        val query = browse.value.query.let { EntryQuery(text = it.text, searchesText = it.searchesText) }
        // Two quick choices finish in the order they were made: the later one stops the earlier.
        systemJob?.cancel()
        systemJob = scope.launch {
            show(system, query)
            // Only a search there is: with no text it would read every entry of the system for nothing.
            if (search.value.text.isNotBlank()) searchEverything(search.value.text, search.value.searchesText)
        }
    }

    /** Shows `category`'s list, searched as `query` says, and closes Search Everything. */
    fun chooseCategory(category: EntryCategory, query: EntryQuery = EntryQuery()) {
        choices.category = category
        mutableSearch.value = search.value.copy(isOpen = false)
        showCategory(category, query)
        mutableBrowse.value = browse.value.copy(isListOpen = true)
    }

    /** Goes from the category's list back to the sidebar, on a phone. The category stays chosen. */
    fun leaveList() {
        mutableBrowse.value = browse.value.copy(isListOpen = false)
    }

    /**
     * Lists `system`'s categories and shows the one chosen last, or the system's first when it has no such
     * category. That one is then the one chosen last, as on the iPad.
     */
    private suspend fun show(system: GameSystem, query: EntryQuery) {
        val categories = read(emptyList()) { it.categories(system) }
        val category = choices.category.takeIf(categories::contains) ?: categories.firstOrNull()
        category?.let { choices.category = it }
        mutableBrowse.value = BrowseState(isLoading = false, system = system, categories = categories,
                                          isListOpen = browse.value.isListOpen)
        mutablePages.value = emptyList()
        mutableSearch.value = search.value.copy(groups = emptyList())
        showCategory(category, query)
    }

    /** Loads `category`'s entries and applies `query`; null, in a system without categories, shows no list. */
    private fun showCategory(category: EntryCategory?, query: EntryQuery) {
        mutableBrowse.value = browse.value.copy(category = category, entries = emptyList(), results = emptyList(),
                                                query = query)
        // A search still running for the category left mustn't show its results under this one.
        resultsJob?.cancel()
        loadJob?.cancel()
        loadJob = scope.launch {
            val system = browse.value.system
            val entries = if (category == null) emptyList() else read(emptyList()) { it.summaries(category, system) }
            mutableBrowse.value = browse.value.copy(entries = entries)
            refreshResults()
        }
    }

    fun update(query: EntryQuery) {
        mutableBrowse.value = browse.value.copy(query = query)
        refreshResults()
    }

    /** Opens an entry from a list, in place of the pages that were open. */
    fun open(id: String) {
        scope.launch { showPage(id) }
    }

    /**
     * Opens a match of Search Everything where the search has the whole screen, as on a phone: the search goes
     * away with it, so Back from the page shows the category's list. Nothing changes when there is no such entry.
     */
    fun openMatch(id: String) {
        scope.launch {
            if (!showPage(id)) return@launch
            mutableSearch.value = search.value.copy(isOpen = false)
            mutableBrowse.value = browse.value.copy(isListOpen = true)
        }
    }

    /** Shows the entry's page alone, in place of the pages open; false when there is no such entry. */
    private suspend fun showPage(id: String): Boolean {
        val page = read(null) { it.page(id) } ?: return false
        mutablePages.value = listOf(OpenPage(page))
        return true
    }

    /** Follows a link a page's reader tapped, when it leads somewhere in the app. The caller opens one that leaves. */
    fun follow(link: String): LinkDestination {
        val destination = LinkDestination.of(link)
        when (destination) {
            is LinkDestination.Entry -> openLinked(destination.target)
            is LinkDestination.Trait -> showTrait(destination.slug)
            is LinkDestination.Outside, LinkDestination.Ignored -> Unit
        }
        return destination
    }

    /** Leaves the page that shows for the one it was opened from. */
    fun back() {
        mutablePages.value = pages.value.dropLast(1)
    }

    fun showDetails(showsDetails: Boolean) {
        val open = pages.value.lastOrNull() ?: return
        mutablePages.value = pages.value.dropLast(1) + open.copy(showsDetails = showsDetails, anchor = "")
    }

    fun closeTrait() {
        mutableTrait.value = null
    }

    fun openSearch() {
        mutableSearch.value = search.value.copy(isOpen = true)
    }

    fun closeSearch() {
        mutableSearch.value = search.value.copy(isOpen = false)
    }

    fun searchEverything(text: String, searchesText: Boolean) {
        mutableSearch.value = search.value.copy(text = text, searchesText = searchesText)
        searchJob?.cancel()
        searchJob = scope.launch {
            if (searchesText && text.isNotBlank()) delay(TEXT_SEARCH_DELAY)
            val system = browse.value.system
            val all = everything(system)
            val groups = if (searchesText) {
                all.byIDs(readSearch(emptyList()) { it.rankedSearch(text, system) })
            } else {
                withContext(dispatchers.computing) { all.byName(text) }
            }
            mutableSearch.value = search.value.copy(groups = groups)
        }
    }

    override fun close() {
        catalogs?.close()
        catalogs = null
    }

    /** The installed catalog, opened; null, with `failure` set, when that can't be done. */
    private fun open(): OpenCatalogs? = try {
        val path = install()
        OpenCatalogs(lists = Catalog(path), search = Catalog(path))
    } catch (problem: IOException) {
        mutableFailure.value = "Field Guide couldn't unpack its catalog: ${problem.message}"
        null
    } catch (problem: CatalogException) {
        mutableFailure.value = problem.message
        null
    }

    private fun openLinked(target: EntryLink.Target) {
        scope.launch {
            val page = read(null) { it.page(target.id) } ?: return@launch
            mutableTrait.value = null
            val showsDetails = target.isDetails && page.details.isNotEmpty()
            mutablePages.value = pages.value + OpenPage(page, showsDetails = showsDetails, anchor = target.anchor)
        }
    }

    private fun showTrait(slug: String) {
        val system = pages.value.lastOrNull()?.page?.system ?: browse.value.system
        scope.launch { mutableTrait.value = read(null) { it.trait(slug, system) } }
    }

    /** Shows the query's results; a newer query's replace an older one's that is still being worked out. */
    private fun refreshResults() {
        resultsJob?.cancel()
        resultsJob = scope.launch { showResults() }
    }

    /** Applies the query to the category's entries, with the catalog's matches when it searches their text. */
    private suspend fun showResults() {
        val state = browse.value
        val matches = TextSearch.of(state)?.let { matches(it) }
        val results = withContext(dispatchers.computing) { state.query.apply(state.entries, matches) }
        mutableBrowse.value = browse.value.copy(results = results)
    }

    /**
     * The entries whose text matches. A new search waits a moment first: SQLite can't be stopped once it runs, so a
     * query for every letter typed would queue up behind the one before, and the first letters match most of the
     * catalog. The last search's matches are kept, so a change of filter or sort asks nothing and waits for nothing.
     */
    private suspend fun matches(wanted: TextSearch): Set<String> {
        textMatches?.takeIf { it.first == wanted }?.let { return it.second }
        if (wanted.text.isNotBlank()) delay(TEXT_SEARCH_DELAY)
        val found = readSearch(emptySet()) { it.search(wanted.text, wanted.category, wanted.system) }
        textMatches = wanted to found
        return found
    }

    /** Every entry of `system`, for the search across categories; read once per system. */
    private suspend fun everything(system: GameSystem): GlobalSearch {
        everything?.takeIf { it.first == system }?.let { return it.second }
        val all = GlobalSearch(read(emptyList()) { it.summaries(system) })
        everything = system to all
        return all
    }

    private suspend fun <Result> read(fallback: Result, block: (Catalog) -> Result): Result =
        reading(catalogs?.lists, fallback, block)

    private suspend fun <Result> readSearch(fallback: Result, block: (Catalog) -> Result): Result =
        reading(catalogs?.search, fallback, block)

    /** What `block` reads from `source`, off the caller's thread; `fallback`, with `failure` set, when it can't. */
    private suspend fun <Result> reading(source: Catalog?, fallback: Result, block: (Catalog) -> Result): Result {
        if (source == null) return fallback
        return withContext(dispatchers.reading) {
            try {
                block(source)
            } catch (problem: CatalogException) {
                mutableFailure.value = problem.message
                fallback
            }
        }
    }

    companion object {
        /** How long a search of the entries' text waits for the next letter. */
        val TEXT_SEARCH_DELAY = 250.milliseconds
    }

    /** A list's search of its entries' text. */
    private data class TextSearch(val text: String, val category: EntryCategory, val system: GameSystem) {
        companion object {
            /** The search `state` asks for; null when it searches names or shows no list. */
            fun of(state: BrowseState): TextSearch? {
                val category = state.category?.takeIf { state.query.searchesText } ?: return null
                return TextSearch(state.query.text, category, state.system)
            }
        }
    }

    /** Two connections, so a slow text search never holds up a list or a page. */
    private class OpenCatalogs(val lists: Catalog, val search: Catalog) : AutoCloseable {
        override fun close() {
            lists.close()
            search.close()
        }
    }
}
