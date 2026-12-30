package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.LoreStorageError
import io.github.scooper4711.tabletopkit.drive.DriveError
import io.github.scooper4711.tabletopkit.drive.DriveFolder
import io.github.scooper4711.tabletopkit.drive.Opening
import io.github.scooper4711.tabletopkit.drive.Pause
import io.github.scooper4711.tabletopkit.drive.Removal
import io.github.scooper4711.tabletopkit.drive.SharedFolder
import java.io.File
import java.time.DateTimeException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the sync is given.
 *
 * @property note the file for this device's note. It must lie where Android's backup doesn't take it
 * @property version the app's version code
 * @property folder makes the user's folder in Drive. It isn't called while sync is off
 */
class SyncTools(
    val lore: LoreFolder,
    val note: File,
    val version: Int,
    val now: () -> Instant = Instant::now,
    val folder: () -> DriveFolder,
)

/**
 * Keeps the lore of the user's devices in step through a hidden folder in their own Google Drive. The app has only one
 * of these. One thing at a time is done; what is asked for meanwhile waits. All of it reads or writes files, so none is
 * called on the main thread.
 *
 * Sync starts only when the user turns it on, and nothing that happens in Drive ever removes lore here.
 */
class LoreSync(private val tools: SyncTools) {
    private val file = SyncNoteFile(tools.note)
    private val turn = Mutex()

    @Volatile private var running: Job? = null

    /** How many wait to turn the sync off: it doesn't begin or go on then. */
    private val stops = AtomicInteger()

    /** How the sync stands. */
    @Throws(LoreStorageError::class)
    fun standing(): SyncStanding = when (val noted = file.load()) {
        Noted.Nothing -> SyncStanding.Off
        Noted.Unreadable -> SyncStanding.Unknown
        is Noted.Known -> when (noted.note.state) {
            SyncNote.State.On -> SyncStanding.On(instant(noted.note.syncedAt))
            SyncNote.State.Removing -> SyncStanding.Removing
        }
    }

    /**
     * Turns sync on for the account the user has chosen, and syncs. Also how the user goes on after a pause, or when
     * the note can't be read. A removal that isn't done is finished first. When that leaves files in Drive, sync stays
     * off and the end says so, since the user has to hear it: turning it on once more then works.
     */
    suspend fun turnOn(): SyncEnd = stoppable {
        val removed = unfinishedRemoval()
        if (removed == null || removed.how == Removal.Done) start() else removed
    }

    private suspend fun unfinishedRemoval(): SyncEnd.Removed? {
        val noted = file.load()
        if (noted !is Noted.Known || noted.note.state != SyncNote.State.Removing) return null
        return finishRemoval(noted.note)
    }

    private suspend fun start(): SyncEnd {
        val folder = tools.folder()
        val known = SharedFolder(folder, PREFIX).start()
        val note = SyncNote(SyncNote.State.On, known.owner, known.mark)
        file.save(note)
        return exchange(folder, note)
    }

    /** Fetches and sends what is new, or goes on with a removal that isn't done. */
    suspend fun sync(): SyncEnd = stoppable {
        when (val noted = file.load()) {
            Noted.Nothing -> SyncEnd.Off
            Noted.Unreadable -> SyncEnd.Unknown
            is Noted.Known -> when (noted.note.state) {
                SyncNote.State.On -> syncWith(noted.note)
                SyncNote.State.Removing -> finishRemoval(noted.note)
            }
        }
    }

    /**
     * Turns sync off. It stops a sync that runs, and returns only when that has ended, so nothing comes in anymore.
     * The files stay in Drive. A removal that isn't done stays to be done, and a note that can't be read stays too:
     * with either, nothing is fetched.
     */
    @Throws(LoreStorageError::class)
    suspend fun turnOff() = stopped {
        val noted = file.load()
        if (noted is Noted.Known && noted.note.state == SyncNote.State.On) file.remove()
    }

    /**
     * Turns sync off, and removes the app's files from Drive for all the user's devices. When it can't finish, [sync]
     * goes on with it. Without a note that can be read it is a new removal, from the account the user has chosen now:
     * there is no known folder to hold it to.
     */
    suspend fun removeFromDrive(): SyncEnd {
        try {
            stopped { noteRemoval() }
        } catch (_: LoreStorageError) {
            return SyncEnd.NotSaved
        }
        return stoppable { finishRemoval(removal()) }
    }

    /** From here on no sync begins, also when the app is stopped before Drive is asked. */
    private fun noteRemoval() {
        val noted = file.load()
        if (noted is Noted.Known) file.save(noted.note.copy(state = SyncNote.State.Removing))
    }

    private suspend fun removal(): SyncNote {
        val noted = file.load()
        if (noted is Noted.Known) return noted.note
        val known = SharedFolder(tools.folder(), PREFIX).start()
        return SyncNote(SyncNote.State.Removing, known.owner, known.mark).also(file::save)
    }

    private suspend fun syncWith(note: SyncNote): SyncEnd {
        val folder = tools.folder()
        return when (val opening = SharedFolder(folder, PREFIX).open(note.known)) {
            is Opening.Paused -> SyncEnd.Paused(opening.why)
            is Opening.Ready -> exchange(folder, note.copy(mark = opening.known.mark))
        }
    }

    private suspend fun exchange(folder: DriveFolder, note: SyncNote): SyncEnd {
        val list = folder.list()
        val refused = note.refusedFor(tools.version).toMutableSet()
        // Of a list that was cut, a file that isn't in it may still be there.
        if (list.isWhole) refused.retainAll(list.files.map { it.id }.toSet())
        fun noted() = note.copy(refused = refused.toSet(), refusedBy = tools.version)
        val report = try {
            LoreExchange(tools.lore, folder, list, refused).carryOut()
        } catch (failure: DriveError) {
            file.save(noted())
            throw failure
        }
        file.save(noted().copy(syncedAt = tools.now().toString()))
        return SyncEnd.Done(report)
    }

    private suspend fun finishRemoval(note: SyncNote): SyncEnd.Removed {
        val how = remove(note)
        file.remove()
        return SyncEnd.Removed(how)
    }

    /** When the account changes on the way, that is said at once and not only by the next try. */
    private suspend fun remove(note: SyncNote): Removal = try {
        SharedFolder(tools.folder(), PREFIX).remove(note.known)
    } catch (failure: DriveError) {
        if (failure.code != DriveError.Code.OtherAccount) throw failure
        Removal.OtherAccount
    }

    /** Does `action` when it is its turn, as something that [stopped] can stop. */
    private suspend fun stoppable(action: suspend () -> SyncEnd): SyncEnd = turn.withLock {
        coroutineScope {
            val work = async { ended(action) }
            running = work
            // Looked at after `running` is set, and `stopped` does it the other way around: one of them sees the other.
            if (stops.get() > 0) work.cancel()
            try {
                work.await()
            } catch (_: CancellationException) {
                // The sync was turned off. When it is the caller that was canceled, `coroutineScope` ends that way too.
                SyncEnd.Stopped
            } finally {
                running = null
            }
        }
    }

    private suspend fun ended(action: suspend () -> SyncEnd): SyncEnd = try {
        action()
    } catch (failure: DriveError) {
        // The next sync would pause for the user, so this one does too: trying again doesn't help.
        if (failure.code == DriveError.Code.OtherAccount) SyncEnd.Paused(Pause.OtherAccount)
        else SyncEnd.Failed(failure.code)
    } catch (_: LoreStorageError) {
        SyncEnd.NotSaved
    }

    /** Stops what runs, waits for its end, and does `action`. */
    private suspend fun stopped(action: () -> Unit) {
        stops.incrementAndGet()
        try {
            running?.cancel()
            turn.withLock { action() }
        } finally {
            stops.decrementAndGet()
        }
    }

    private fun instant(text: String): Instant? = try {
        Instant.parse(text)
    } catch (_: DateTimeException) {
        null
    }

    private companion object {
        /** What the names of all of the app's files in Drive start with, as `ReadingName.FAMILY` does. */
        const val PREFIX = "fg"
    }
}
