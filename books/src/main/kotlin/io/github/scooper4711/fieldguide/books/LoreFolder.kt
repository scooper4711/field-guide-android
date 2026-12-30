package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * The lore this device has: for each book the best reading, a file each, and the device's own notes beside them.
 *
 * A reading's file is written first, then the note that it was read here, and only then is the reading it replaces
 * removed. So whenever the app is stopped, the lore is there; at worst it counts as from elsewhere and isn't sent, and
 * its PDF is looked at again.
 *
 * A PDF that isn't there, or can't be opened, changes nothing here: lore outlives its book. Only `removeAll` takes
 * lore away.
 *
 * There is one of these for each folder in the whole app: it keeps the notes in memory, and removes files that a
 * stopped app left half written, so a second one would undo the first one's work.
 */
class LoreFolder(private val folder: File) {
    private val device = DeviceFile(File(folder, DEVICE_FILE))
    private val indexFile = File(folder, INDEX_FILE)
    internal val index = LoreIndex(indexFile)

    /** Files that turned out broken. They don't count as there, so good lore can take their place. */
    private val broken = mutableSetOf<ReadingName>()

    /** The best reading of each book, by the book's key. Nothing is opened for it. */
    @Synchronized
    fun readings(): Map<String, ReadingName> = all().groupBy { it.book }.mapValues { it.value.max() }

    /** The size of each of those files. */
    @Synchronized
    internal fun sizes(): Map<ReadingName, Long> =
        readings().values.associateWith { File(folder, it.fileName).length() }

    /** The readings to send: those made on this device. */
    @Synchronized
    fun readHere(): List<ReadingName> {
        val here = device.load().readHere
        return readings().values.filter { it.fileName in here }
    }

    @Synchronized
    fun open(name: ReadingName): Opened {
        val opened = try {
            opened(name)
        } catch (_: IOException) {
            // Too many open files, for example. Counted as broken, a good file could be replaced by a worse one.
            return Opened.Refused(Opened.Reason.NotNow)
        }
        if (opened is Opened.Refused) broken += name
        return opened
    }

    /** A reading's file as it is sent, or null when it can't be opened, or isn't the lore its name says. */
    @Synchronized
    fun bytes(name: ReadingName): ByteArray? {
        if (open(name) !is Opened.Lore) return null
        return try {
            File(folder, name.fileName).readBytes()
        } catch (_: IOException) {
            null
        }
    }

    /** Keeps what this device read itself, unless what is here is as good. Says whether it was kept. */
    @Synchronized
    @Throws(LoreStorageError::class, TooMuchLore::class)
    fun keepOwn(reading: Reading): Boolean = storing("Saving lore") {
        val name = reading.name
        val held = readings()[name.book]
        val isKept = held == null || name.replaces(held)
        val bytes = if (isKept) ReadingFormat.bytes(reading) else null
        if (bytes != null) write(name, bytes)
        // The same lore read here after it came from elsewhere is this device's own as well.
        noteReadHere(if (isKept) name else held.takeIf(name::hasLoreOf))
        if (bytes != null) finish(name, reading.book, bytes)
        isKept
    }

    /**
     * Keeps a file that came from elsewhere, unless what is here is as good, and says what is in it. Its bytes are
     * kept as they came: they can hold fields that only a later version of the app knows, which would be lost for
     * good if this version wrote the file again under the same name.
     */
    @Synchronized
    @Throws(LoreStorageError::class)
    fun keepReceived(name: ReadingName, bytes: ByteArray): Opened = storing("Saving lore") {
        val opened = ReadingFormat.open(name, bytes)
        val held = readings()[name.book]
        if (opened is Opened.Lore && (held == null || name.replaces(held))) {
            write(name, bytes)
            finish(name, opened.reading.book, bytes)
        }
        opened
    }

    /** Removes all lore, and what is known of the books it came from. The chosen folder stays chosen. */
    @Synchronized
    @Throws(LoreStorageError::class)
    fun removeAll() = storing("Removing lore") {
        index.replace(emptyMap())
        (files() + unfinished() + indexFile).forEach { Files.deleteIfExists(it.toPath()) }
        broken.clear()
        device.save(DeviceNotes(folder = device.load().folder))
        device.removeSetAside()
    }

    @Synchronized
    fun notes(): DeviceNotes = device.load()

    /** The address of the folder with the user's books, or empty for none. Its lore stays when it changes. */
    @Synchronized
    @Throws(LoreStorageError::class)
    fun chooseFolder(address: String) = storing("Saving the books' folder") {
        device.save(device.load().copy(folder = address))
    }

    @Synchronized
    @Throws(LoreStorageError::class)
    fun noteLookedAt(address: String, looked: LookedAt) = storing("Saving what a book gave") {
        val notes = device.load()
        device.save(notes.copy(looked = notes.looked + (address to looked), tries = notes.tries - address))
    }

    /** Notes how often reading `address` was started without an answer; null for never. */
    @Synchronized
    @Throws(LoreStorageError::class)
    fun noteTries(address: String, tries: Tries?) = storing("Saving that a book is being read") {
        val notes = device.load()
        device.save(notes.copy(tries = if (tries == null) notes.tries - address else notes.tries + (address to tries)))
    }

    private fun opened(name: ReadingName): Opened {
        val file = File(folder, name.fileName)
        if (file.length() > ReadingFormat.MOST_PACKED) return Opened.Refused(Opened.Reason.TooBig)
        return ReadingFormat.open(name, file.readBytes())
    }

    private fun write(name: ReadingName, bytes: ByteArray) {
        AtomicFile.write(File(folder, name.fileName), bytes)
        broken -= name
    }

    private fun noteReadHere(name: ReadingName?) {
        if (name == null) return
        val notes = device.load()
        device.save(notes.copy(readHere = notes.readHere + name.fileName))
    }

    /** What comes after a reading is written: those it replaces go, and the index learns what is in it. */
    private fun finish(name: ReadingName, book: BookLore, bytes: ByteArray) {
        removeOthers(name)
        index.add(name, FileContents.of(book, bytes.size.toLong()), readings().values)
    }

    private fun removeOthers(kept: ReadingName) {
        val others = files().filter { file ->
            ReadingName.parse(file.name)?.let { it.book == kept.book && it != kept } == true
        }
        (others + unfinished()).forEach { Files.deleteIfExists(it.toPath()) }
        val notes = device.load()
        device.save(notes.copy(readHere = notes.readHere - others.map { it.name }.toSet()))
    }

    private fun all(): List<ReadingName> = files().mapNotNull { ReadingName.parse(it.name) } - broken

    /** Every lore file, also one of a later format. */
    private fun files(): List<File> =
        folder.listFiles { file -> file.name.startsWith(ReadingName.FAMILY) }.orEmpty().toList()

    /** What a write left behind when the app was stopped in the middle of it. */
    private fun unfinished(): List<File> =
        folder.listFiles { file -> file.name.startsWith("." + ReadingName.FAMILY) }.orEmpty().toList()

    private fun <T> storing(operation: String, action: () -> T): T = try {
        action()
    } catch (failure: IOException) {
        throw LoreStorageError(operation, StorageError.describe("the file can't be written", failure))
    }

    private companion object {
        const val DEVICE_FILE = "device.json"
        const val INDEX_FILE = "index.json"
    }
}
