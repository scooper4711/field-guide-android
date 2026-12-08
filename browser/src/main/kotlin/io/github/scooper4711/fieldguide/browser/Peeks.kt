package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryLink
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Reads the page a link leads to and shows it over the open page. The link tapped last wins. */
internal class Peeks(private val scope: CoroutineScope, private val reader: CatalogReader) {
    private val mutableShown = MutableStateFlow<Peek?>(null)
    val shown = mutableShown.asStateFlow()
    private var job: Job? = null

    /** Shows the entry `link` leads to, for a tap at `place`; nothing when there is no such entry. */
    fun show(target: EntryLink.Target, link: String, place: PeekPlacement.Point) {
        show {
            val linked = reader.lists(null) { it.page(target.id) }
            linked?.let { Peek(it, html(it, target), target.anchor, link, place) }
        }
    }

    /** Shows a trait's description as `system` has it, for a tap at `place`; nothing when it has none. */
    fun show(slug: String, system: GameSystem, place: PeekPlacement.Point) {
        show { reader.lists(null) { it.trait(slug, system) }?.let { Peek(it, it.html, place = place) } }
    }

    fun close() {
        job?.cancel()
        mutableShown.value = null
    }

    private fun show(read: suspend () -> Peek?) {
        job?.cancel()
        job = scope.launch { mutableShown.value = read() }
    }

    /** The page as Open shows it, but whole: its Details for a link to them, else all of it, lore and all. */
    private fun html(page: EntryPage, target: EntryLink.Target): String {
        val tabs = PageTabs(page)
        return if (target.isDetails && EntryTab.DETAILS in tabs.tabs) tabs.html(EntryTab.DETAILS) else page.html
    }
}
