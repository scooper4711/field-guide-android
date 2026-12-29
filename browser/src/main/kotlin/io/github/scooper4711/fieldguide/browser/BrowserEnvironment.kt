package io.github.scooper4711.fieldguide.browser

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** The threads the catalog is read on and the lists are worked out on. A test passes its own. */
class BrowserDispatchers(
    val reading: CoroutineDispatcher = Dispatchers.IO,
    val computing: CoroutineDispatcher = Dispatchers.Default,
)

/**
 * What a browser is given: where the user's choices are kept, its threads, and `install`, which puts the catalog in
 * a file and gives its path. `install` runs once, off the caller's thread. `saved` is what `Browser.snapshot` gave
 * before the system closed the app, if it did. `lore` is what the user's own books add to the pages.
 */
class BrowserEnvironment(
    val choices: ChoiceStore = MemoryChoiceStore(),
    val dispatchers: BrowserDispatchers = BrowserDispatchers(),
    val saved: String? = null,
    val lore: PageLore = PageLore.NONE,
    val install: () -> String,
)
