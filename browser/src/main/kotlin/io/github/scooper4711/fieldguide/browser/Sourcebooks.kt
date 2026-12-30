package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookResult
import io.github.scooper4711.fieldguide.books.BookRun
import io.github.scooper4711.fieldguide.books.BookStanding
import io.github.scooper4711.fieldguide.books.LoreStorageError
import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.fieldguide.books.RunResult
import io.github.scooper4711.fieldguide.books.RunWatch
import io.github.scooper4711.fieldguide.catalog.CatalogException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The user's books: what the Sourcebooks screen shows and what the user does there. The app has only one, which the
 * screen and the service that reads the books share. Reading takes minutes, so what the user asks for waits until
 * [work] gets to it: a PDF can be added while others are read. All but [cancel] can read or write files, so it is never
 * called on the main thread.
 */
class Sourcebooks(private val tools: BookTools) {
    private val lore = tools.lore
    private val mutableState = MutableStateFlow(SourcebooksState())
    val state = mutableState.asStateFlow()

    private val mutableLoreChanges = MutableStateFlow(0)

    /** Counts how often lore came or went: a page that is open has to be read again then. */
    val loreChanges = mutableLoreChanges.asStateFlow()

    private val knowledge by lazy { opened() }
    private val orders = OrderQueue { BookRun(lore, checkNotNull(knowledge).asking, tools.pages, tools.limit) }

    /** The folder's PDFs when it was looked at last. */
    private var files = emptyList<BookFile>()

    /** What the runs found out and don't remember. */
    private var results = emptyList<BookResult>()
    private var shownLore: Collection<ReadingName>? = null

    /** Looks at the folder and at what is remembered, and shows it. Opens no PDF. */
    fun refresh() {
        look()
        show()
    }

    /** Reads the books in the folder at `address`, now and at every [checkAgain]. */
    fun chooseFolder(address: String) {
        val before = lore.notes().folder
        if (!storing { lore.chooseFolder(address) }) return
        if (before != address) letGo(before)
        checkAgain()
    }

    /** Forgets the folder, and stops what is being read. The lore stays. */
    fun stopReadingFolder() {
        val folder = lore.notes().folder
        if (!storing { lore.chooseFolder("") }) return
        letGo(folder)
        // What the last run found was about this folder.
        mutableState.update { it.copy(message = null) }
        refresh()
    }

    /** Reads what is new in the folder. */
    fun checkAgain() = order(Order.Folder)

    /** Reads PDFs the user chose, also one that failed before. */
    fun add(files: List<BookFile>) = order(Order.Chosen(files))

    /** Stops the reading, and forgets what waits. What was read stays. */
    fun cancel() = orders.cancel()

    /** Stops the reading because Android's time for it is up, and says so: the user didn't ask for it. */
    fun stopForTime() {
        mutableState.update { if (it.progress == null) it else it.copy(message = RunMessage.TimeUp) }
        orders.cancel()
    }

    /**
     * Removes the lore of every book. Not while books are read, which would bring some of it back. Nor would it stay
     * away with sync on, so that is turned off first: when the app is stopped in between, the lore is still there.
     */
    fun removeLore() {
        if (!orders.isIdle || !storing(tools.turnSyncOff) || !storing(lore::removeAll)) return
        synchronized(this) { results = emptyList() }
        mutableState.update { it.copy(added = emptyList(), message = null) }
        show()
    }

    /**
     * Does what waits, until nothing does. The thread has to be the caller's alone, since stopping a run interrupts it.
     * Returns at once when another thread is at it.
     */
    fun work() {
        // Asked once: an order that comes now has a worker of its own, which finds the same.
        if (knowledge == null) orders.forget() else if (!orders.work(::carryOut)) return
        // An order may have come since, and another worker with it: then the progress is that one's.
        mutableState.update { if (orders.isIdle) it.copy(progress = null) else it }
        show()
    }

    private fun order(order: Order) {
        orders.add(order)
        mutableState.update { it.copy(progress = it.progress ?: RunProgress(), message = null) }
        tools.startWork()
    }

    private fun letGo(folder: String) {
        if (folder.isEmpty()) return
        orders.cancel()
        tools.folders.letGo(folder)
    }

    private fun carryOut(order: Order, run: BookRun) {
        mutableState.update { it.copy(progress = RunProgress()) }
        when (order) {
            Order.Folder ->
                if (look()) note(run.readFolder(synchronized(this) { files }, Watch()))
                else mutableState.update { it.copy(message = RunMessage.FolderGone) }
            is Order.Chosen -> {
                val result = run.readChosen(order.files, Watch())
                mutableState.update { it.copy(added = AddedPdf.of(result)) }
                note(result)
            }
        }
    }

    private fun note(result: RunResult) {
        synchronized(this) {
            val read = result.books.map { it.file }.toSet()
            results = results.filterNot { it.file in read } + result.books
        }
        // That Android stopped it matters more than how many books it was.
        val message = RunMessage.of(result)
        mutableState.update { if (it.message == RunMessage.TimeUp) it else it.copy(message = message ?: it.message) }
        // The next one would end in the same way.
        if (result.end == RunResult.End.StorageFailed || result.end == RunResult.End.Interrupted) orders.forget()
    }

    /** Lists the folder's PDFs; false when it can't be opened anymore. Without a folder there are none. */
    @Synchronized
    private fun look(): Boolean {
        val folder = lore.notes().folder
        val found = try {
            if (folder.isEmpty()) emptyList() else tools.folders.pdfs(folder)
        } catch (_: IOException) {
            null
        }
        files = found.orEmpty()
        val chosen = if (folder.isEmpty()) null else ChosenFolder(tools.folders.name(folder), found != null)
        mutableState.update { it.copy(folder = chosen) }
        return found != null
    }

    /** One at a time, so that what was true earlier never takes the place of what is true now. */
    @Synchronized
    private fun show() {
        val known = knowledge
        if (known == null) {
            mutableState.update { it.copy(isListBroken = true) }
            return
        }
        val rows = known.rows.of(BookStanding.all(files, known.asking, lore), results, state.value.progress?.title)
        mutableState.update { it.copy(rows = rows) }
        val now = lore.readings().values.toSet()
        if (shownLore != null && now != shownLore) mutableLoreChanges.update { it + 1 }
        shownLore = now
    }

    private fun storing(action: () -> Unit): Boolean = try {
        action()
        true
    } catch (_: LoreStorageError) {
        mutableState.update { it.copy(message = RunMessage.NotSaved) }
        false
    }

    private fun opened(): BookKnowledge? = try {
        tools.knowledge()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: CatalogException) {
        null
    }

    private inner class Watch : RunWatch {
        override fun onBook(title: String, number: Int, count: Int) {
            mutableState.update { it.copy(progress = RunProgress(title, number, count)) }
            // The book before this one may have given its lore.
            show()
        }

        override fun onPage(number: Int, count: Int) =
            mutableState.update { it.copy(progress = it.progress?.copy(page = number, pages = count)) }
    }
}
