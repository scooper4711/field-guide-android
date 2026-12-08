package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryLink
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

    /** The entry that shows, as it shows. */
    private val mutablePage = MutableStateFlow<OpenPage?>(null)
    val page = mutablePage.asStateFlow()

    /** Whether Back has an entry to go back to: one left for another by a link, in the list or in a search. */
    private val mutableCanGoBack = MutableStateFlow(false)
    val canGoBack = mutableCanGoBack.asStateFlow()

    private val navigator = EntryNavigator()
    /** What the system kept of the screen it closed, until it shows again. */
    private var unrestored = environment.saved?.let(SnapshotText::read)
    /** One change of the page at a time, in the order asked for, though each reads the catalog first. */
    private val pageChanges = Mutex()

    private val mutableSearch = MutableStateFlow(SearchState())
    val search = mutableSearch.asStateFlow()

    private val reader = CatalogReader(dispatchers.reading)
    private val peeks = Peeks(scope, reader)
    /** The linked page that shows over the page: an entry's before it is opened, or a trait's description. */
    val peek = peeks.shown

    /** Why the catalog can't be read, for the user; null while it can. */
    val failure = reader.failure

    private val searches = SearchMemory(reader)
    /** The system asked for last, which may not show yet. */
    private var wantedSystem = choices.system
    private var systemJob: Job? = null
    private var loadJob: Job? = null
    private var resultsJob: Job? = null
    private var searchJob: Job? = null

    /**
     * Installs and opens the catalog, then shows the system and the category the user chose last, with what was on
     * screen when the system closed the app.
     */
    fun start() {
        // Not kept as `systemJob`: a system chosen while the catalog opens mustn't stop the opening.
        scope.launch {
            if (reader.open(install)) systemJob = scope.launch { showFirst() }
        }
    }

    /** What is on screen, for the system to keep and give back as `BrowserEnvironment.saved`. */
    fun snapshot(): String {
        val shown = browse.value
        // Closed again before the last screen came back: that one is still what the user left.
        return SnapshotText.write(
            unrestored
                ?: Snapshot(shown.system, shown.category, shown.isListOpen, shown.query, search.value, navigator.visits),
        )
    }

    /**
     * Shows the other system. The filters are the system left's, whose traits, sources and levels may not exist
     * here, so they go; the search text still applies. Search Everything looks again, in the new system.
     */
    fun chooseSystem(system: GameSystem) {
        if (system == wantedSystem) return
        wantedSystem = system
        choices.system = system
        // The screen that was closed was the other system's.
        unrestored = null
        // While the catalog opens, the choice is only noted: the opening shows the system wanted when it is done.
        if (!reader.isOpen) return
        val query = browse.value.query.let { EntryQuery(text = it.text, searchesText = it.searchesText) }
        // Two quick choices finish in the order they were made: the later one stops the earlier.
        systemJob?.cancel()
        systemJob = scope.launch {
            show(system) { query }
            // Only a search there is: with no text it would read every entry of the system for nothing.
            if (search.value.text.isNotBlank()) searchEverything(search.value.text, search.value.searchesText)
        }
    }

    /** Shows `category`'s list, searched as `query` says, and closes Search Everything. */
    fun chooseCategory(category: EntryCategory, query: EntryQuery = EntryQuery()) {
        choices.category = category
        mutableSearch.value = search.value.copy(isOpen = false)
        showCategory(category, query)
        // The list starts at its top, unless an entry shows beside it, whose row it then brings into view.
        val shown = page.value?.page?.id
        mutableBrowse.value = browse.value.copy(isListOpen = true, inView = shown)
    }

    /** Goes from the category's list back to the sidebar, on a phone. The category stays chosen. */
    fun leaveList() {
        mutableBrowse.value = browse.value.copy(isListOpen = false)
    }

    private suspend fun showFirst() {
        val saved = unrestored?.takeIf { it.system == wantedSystem }
        // A search and filters belong to their category's list.
        show(wantedSystem) { category -> saved?.query?.takeIf { category == saved.category } ?: EntryQuery() }
        if (saved != null) restore(saved)
        unrestored = null
    }

    private suspend fun restore(saved: Snapshot) {
        mutableBrowse.value = browse.value.copy(isListOpen = saved.isListOpen)
        mutableSearch.value = saved.search
        if (saved.search.text.isNotBlank()) searchEverything(saved.search.text, saved.search.searchesText)
        pageChanges.withLock {
            val visit = saved.visits.lastOrNull() ?: return
            // The catalog may be a newer one, without the entry.
            val entry = reader.lists(null) { it.page(visit.id) } ?: return
            navigator.restore(saved.visits)
            show(opened(entry, visit))
        }
    }

    /**
     * Lists `system`'s categories and shows the one chosen last, or the system's first when it has no such
     * category. That one is then the one chosen last, as on the iPad.
     */
    private suspend fun show(system: GameSystem, query: (EntryCategory?) -> EntryQuery) {
        val categories = reader.lists(emptyList()) { it.categories(system) }
        val category = choices.category.takeIf(categories::contains) ?: categories.firstOrNull()
        category?.let { choices.category = it }
        mutableBrowse.value = BrowseState(isLoading = false, system = system, categories = categories,
                                          isListOpen = browse.value.isListOpen)
        // The other system's lists don't hold the entries left.
        navigator.forget()
        show(page = null)
        mutableSearch.value = search.value.copy(groups = emptyList())
        showCategory(category, query(category))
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
            val entries = category?.let { reader.lists(emptyList()) { catalog -> catalog.summaries(it, system) } }
            mutableBrowse.value = browse.value.copy(entries = entries.orEmpty())
            refreshResults()
        }
    }

    fun update(query: EntryQuery) {
        mutableBrowse.value = browse.value.copy(query = query)
        refreshResults()
    }

    /** Opens an entry from a list. The one that showed is left for Back to return to. */
    fun open(id: String) {
        changePage { choose(id) }
    }

    /**
     * Opens a match of Search Everything where the search has the whole screen, as on a phone: the search goes
     * away with it, so Back from the page shows the category's list. Nothing changes when there is no such entry.
     */
    fun openMatch(id: String) {
        changePage {
            if (!choose(id)) return@changePage
            mutableSearch.value = search.value.copy(isOpen = false)
            mutableBrowse.value = browse.value.copy(isListOpen = true)
        }
    }

    /**
     * Shows what a link tapped on the open page leads to over that page: an entry's page, to read there or to open,
     * or a trait's description, for a tap at `place` in the window. The caller opens a link that leaves the app.
     */
    fun peek(link: String, place: PeekPlacement.Point = PeekPlacement.Point(0, 0)): LinkDestination {
        val destination = LinkDestination.of(link)
        when (destination) {
            is LinkDestination.Entry -> peeks.show(destination.target, link, place)
            is LinkDestination.Trait -> showTrait(destination.slug, place)
            is LinkDestination.Outside, LinkDestination.Ignored -> Unit
        }
        return destination
    }

    /**
     * Follows a link tapped on a page that shows over the open one: an entry opens in full, a trait's description
     * takes the place of what shows. The caller opens a link that leaves the app.
     */
    fun follow(link: String): LinkDestination {
        val destination = LinkDestination.of(link)
        when (destination) {
            is LinkDestination.Entry -> changePage { openLinked(destination.target) }
            // The trait shows where the page it is named on shows.
            is LinkDestination.Trait -> showTrait(destination.slug, peek.value?.place ?: PeekPlacement.Point(0, 0))
            is LinkDestination.Outside, LinkDestination.Ignored -> Unit
        }
        return destination
    }

    /**
     * Opens the entry that shows over the page in full, as its link asked for it. What shows over the page goes
     * at once, so a second tap on Open while the entry is read can't open it twice.
     */
    fun openPeek() {
        val link = peek.value?.link?.takeIf(String::isNotEmpty) ?: return
        closePeek()
        follow(link)
    }

    /**
     * Back like a browser's: to the entry left last, as it was, in its category's list. With none left, the page
     * closes, which on a phone shows the list again.
     */
    fun back() {
        changePage {
            val visit = navigator.goBack()
            val left = visit?.let { reader.lists(null) { catalog -> catalog.page(it.id) } }
            if (left != null) reveal(left)
            show(left?.let { opened(it, visit) })
        }
    }

    /** Turns the page that shows to one of its tabs. A creature's choice is kept for every creature. */
    fun showTab(tab: EntryTab) {
        val open = page.value?.takeIf { tab in it.tabs } ?: return
        if (PageTabs(open.page).areCreatures) choices.creatureTab = tab
        navigator.showTab(tab)
        mutablePage.value = open.copy(tab = tab, anchor = "", scroll = 0)
    }

    /** Notes how far the page that shows is scrolled, as its view counts it, so Back returns to it there. */
    fun scrolled(to: Int) = navigator.scrolled(to)

    fun closePeek() = peeks.close()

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
            val all = searches.everything(system)
            val groups = if (searchesText) {
                all.byIDs(reader.search(emptyList()) { it.rankedSearch(text, system) })
            } else {
                withContext(dispatchers.computing) { all.byName(text) }
            }
            mutableSearch.value = search.value.copy(groups = groups)
        }
    }

    override fun close() = reader.close()

    private fun changePage(change: suspend () -> Unit) {
        scope.launch { pageChanges.withLock { change() } }
    }

    /** Shows the entry chosen in a list or a search, from its top; false when there is no such entry. */
    private suspend fun choose(id: String): Boolean {
        val chosen = reader.lists(null) { it.page(id) } ?: return false
        navigator.choose(id)
        show(opened(chosen, EntryNavigator.Visit(id)))
        return true
    }

    /**
     * Shows a linked entry as if chosen in the sidebar: its category's list with it among the results, and its
     * page on the tab and at the heading the link names. Nothing changes when there is no such entry.
     */
    private suspend fun openLinked(target: EntryLink.Target) {
        val linked = reader.lists(null) { it.page(target.id) } ?: return
        reveal(linked)
        val tab = EntryTab.DETAILS.takeIf { target.isDetails && it in PageTabs(linked).tabs }
        val visit = EntryNavigator.Visit(target.id, tab, target.anchor)
        navigator.open(visit)
        closePeek()
        show(opened(linked, visit))
    }

    /**
     * `entry`'s page as `visit` has it: on its tab, or on its first without one, and where its reader was. A
     * creature's is on the side last chosen for any creature, whichever it was left on, as on the iPad.
     */
    private fun opened(entry: EntryPage, visit: EntryNavigator.Visit): OpenPage {
        val tabs = PageTabs(entry)
        val kept = choices.creatureTab.takeIf { tabs.areCreatures }
        // A reader who had scrolled returns to that place, not to the heading the page first opened at.
        val anchor = if (visit.scroll == 0) visit.anchor else ""
        return OpenPage(entry, tabs.tab(kept ?: visit.tab), anchor, visit.scroll)
    }

    /**
     * Shows the entry's category in place of the one that shows or of Search Everything, and drops a search or
     * filter that hides the entry. An entry of the other system, which no list here holds, changes nothing.
     */
    private suspend fun reveal(entry: EntryPage) {
        if (entry.system != browse.value.system) return
        val category = reader.lists(null) { it.category(entry.id) } ?: return
        mutableSearch.value = search.value.copy(isOpen = false)
        if (category != browse.value.category) {
            choices.category = category
            showCategory(category, EntryQuery())
        } else if (browse.value.results.none { it.id == entry.id }) {
            update(EntryQuery())
        }
    }

    private fun show(page: OpenPage?) {
        mutablePage.value = page
        mutableCanGoBack.value = navigator.canGoBack
        if (page != null) mutableBrowse.value = browse.value.copy(inView = page.page.id)
    }

    /** Shows a trait's description as its system has it: the system of the page the link is on. */
    private fun showTrait(slug: String, place: PeekPlacement.Point) {
        val system = (peek.value?.page ?: page.value?.page)?.system ?: browse.value.system
        peeks.show(slug, system, place)
    }

    /** Shows the query's results; a newer query's replace an older one's that is still being worked out. */
    private fun refreshResults() {
        resultsJob?.cancel()
        resultsJob = scope.launch { showResults() }
    }

    /** Applies the query to the category's entries, with the catalog's matches when it searches their text. */
    private suspend fun showResults() {
        val state = browse.value
        val matches = TextSearch.of(state)?.let { searches.matches(it) }
        val results = withContext(dispatchers.computing) { state.query.apply(state.entries, matches) }
        mutableBrowse.value = browse.value.copy(results = results)
    }

    companion object {
        /** How long a search of the entries' text waits for the next letter. */
        val TEXT_SEARCH_DELAY = 250.milliseconds
    }
}
