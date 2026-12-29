package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.catalog.CatalogException
import io.github.scooper4711.fieldguide.catalog.EntryPage
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * The installed catalog, read on `dispatcher`, and why it can't be read when it can't. Its pages come with what
 * `lore` adds to them.
 */
internal class CatalogReader(
    private val dispatcher: CoroutineDispatcher,
    private val lore: PageLore = PageLore.NONE,
) : AutoCloseable {
    private val mutableFailure = MutableStateFlow<String?>(null)

    /** Why the catalog can't be read, for the user; null while it can. */
    val failure = mutableFailure.asStateFlow()

    private var catalogs: OpenCatalogs? = null
    val isOpen: Boolean get() = catalogs != null

    /** Opens the catalog at the path `install` gives; false, with `failure` set, when that can't be done. */
    suspend fun open(install: () -> String): Boolean {
        catalogs = withContext(dispatcher) { opened(install) }
        return isOpen
    }

    /** The page of the entry `id`, with the lore of the user's books in it; null when there is no such entry. */
    suspend fun page(id: String): EntryPage? {
        val page = lists(null) { it.page(id) } ?: return null
        return withContext(dispatcher) { lore.adding(page) }
    }

    /** What `block` reads for a list or a page; `fallback`, with `failure` set, when it can't. */
    suspend fun <Result> lists(fallback: Result, block: (Catalog) -> Result): Result =
        reading(catalogs?.lists, fallback, block)

    /** The same for a search of the entries' text, which can take long and has a connection of its own. */
    suspend fun <Result> search(fallback: Result, block: (Catalog) -> Result): Result =
        reading(catalogs?.search, fallback, block)

    override fun close() {
        catalogs?.close()
        catalogs = null
    }

    private fun opened(install: () -> String): OpenCatalogs? = try {
        val path = install()
        OpenCatalogs(lists = Catalog(path), search = Catalog(path))
    } catch (problem: IOException) {
        mutableFailure.value = "Field Guide couldn't unpack its catalog: ${problem.message}"
        null
    } catch (problem: CatalogException) {
        mutableFailure.value = problem.message
        null
    }

    private suspend fun <Result> reading(source: Catalog?, fallback: Result, block: (Catalog) -> Result): Result {
        if (source == null) return fallback
        return withContext(dispatcher) {
            try {
                block(source)
            } catch (problem: CatalogException) {
                mutableFailure.value = problem.message
                fallback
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
