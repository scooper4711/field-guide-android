package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.Opened
import io.github.scooper4711.fieldguide.books.ReadingFormat
import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.tabletopkit.drive.DriveError
import io.github.scooper4711.tabletopkit.drive.DriveFolder
import io.github.scooper4711.tabletopkit.drive.DriveList
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * One exchange of lore with a folder in Drive: what is better there comes here, then what this device read itself goes
 * there, unless something as good is there already. A file is never changed or removed.
 *
 * It can be stopped between two files. A file that came is kept whole or not at all.
 *
 * @param refused the Drive IDs of files not to fetch again; those refused now are added
 */
internal class LoreExchange(
    private val lore: LoreFolder,
    private val folder: DriveFolder,
    private val list: DriveList,
    private val refused: MutableSet<String>,
) {
    private val there = ReadingsThere(list.files, refused)
    private var report = SyncReport(isFolderTooFull = !list.isWhole, hasLaterFormat = there.hasLaterFormat)

    suspend fun carryOut(): SyncReport {
        for (book in there.books.take(MOST_BOOKS)) receive(book)
        // What isn't in a list that was cut may be there all the same.
        if (list.isWhole) send()
        return report
    }

    /** Fetches the best reading of a book that is better than ours. After one that is refused comes the next best. */
    private suspend fun receive(book: String) {
        while (true) {
            currentCoroutineContext().ensureActive()
            val found = there.best(book) ?: return
            val held = lore.readings()[book]
            if (held != null && !found.name.replaces(held)) return
            if (isSettled(found)) return
            there.refuse(found)
        }
    }

    /** Fetches and keeps one file. False when it is no good, and another one may be. */
    private suspend fun isSettled(found: ReadingsThere.Found): Boolean {
        val bytes = fetched(found) ?: return false
        return when (val opened = lore.keepReceived(found.name, bytes)) {
            is Opened.Lore -> {
                report = report.copy(received = report.received + 1)
                true
            }
            is Opened.Refused -> isForLater(opened.reason)
        }
    }

    private suspend fun fetched(found: ReadingsThere.Found): ByteArray? = try {
        folder.read(found.file, ReadingFormat.MOST_PACKED.toLong())
    } catch (failure: DriveError) {
        // Gone since the list was made, or too big: then the next best is asked for.
        if (failure.code != DriveError.Code.NotThere && failure.code != DriveError.Code.TooLarge) throw failure
        null
    }

    /** Lore for a later version of the app isn't refused: it counts as there, so nothing is put beside it. */
    private fun isForLater(reason: Opened.Reason): Boolean {
        if (reason != Opened.Reason.FromNewerApp) return false
        report = report.copy(hasLaterFormat = true)
        return true
    }

    private suspend fun send() {
        for (name in lore.readHere().filter(::isMissingThere)) {
            currentCoroutineContext().ensureActive()
            val bytes = lore.bytes(name) ?: continue
            try {
                folder.add(name.fileName, bytes)
            } catch (failure: DriveError) {
                if (failure.code != DriveError.Code.Full) throw failure
                report = report.copy(isDriveFull = true)
                return
            }
            report = report.copy(sent = report.sent + 1)
        }
    }

    private fun isMissingThere(name: ReadingName): Boolean {
        val best = there.best(name.book) ?: return true
        return name.replaces(best.name)
    }

    companion object {
        /** More books than the user can have: a folder with more isn't one this app has filled. */
        const val MOST_BOOKS = 1_000
    }
}
