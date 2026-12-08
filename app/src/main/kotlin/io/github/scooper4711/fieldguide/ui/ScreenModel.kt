package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import io.github.scooper4711.fieldguide.browser.BrowseState
import io.github.scooper4711.fieldguide.browser.Browser
import io.github.scooper4711.fieldguide.browser.OpenPage
import io.github.scooper4711.fieldguide.browser.Peek
import io.github.scooper4711.fieldguide.browser.SearchState

/** The browser as the screens read it: its state as Compose state, so a screen redraws when what it reads changes. */
@Stable
class ScreenModel(val browser: Browser, states: States) {
    val browse by states.browse
    val page by states.page
    val canGoBack by states.canGoBack
    val peek by states.peek
    val search by states.search
    val failure by states.failure

    /** Where the link whose page shows over the open one was tapped: in the window, in pixels. */
    var linkPlace by mutableStateOf(IntOffset.Zero)

    private var listed: Pair<Any, LazyListState>? = null

    /**
     * How far the list of `browse`'s category is scrolled. It is kept here, not in the list's pane, so a phone's
     * list is where it was left when Back returns to it from a page. Another category or system starts at its
     * top, whatever was drawn in between.
     */
    fun listPlace(browse: BrowseState): LazyListState {
        val list = browse.system to browse.category
        val kept = listed?.takeIf { it.first == list } ?: (list to LazyListState())
        listed = kept
        return kept.second
    }

    class States(
        val browse: State<BrowseState>,
        val page: State<OpenPage?>,
        val canGoBack: State<Boolean>,
        val peek: State<Peek?>,
        val search: State<SearchState>,
        val failure: State<String?>,
    )
}

@Composable
fun rememberScreenModel(browser: Browser): ScreenModel {
    val states = ScreenModel.States(
        browse = browser.browse.collectAsState(),
        page = browser.page.collectAsState(),
        canGoBack = browser.canGoBack.collectAsState(),
        peek = browser.peek.collectAsState(),
        search = browser.search.collectAsState(),
        failure = browser.failure.collectAsState(),
    )
    return remember(browser) { ScreenModel(browser, states) }
}
