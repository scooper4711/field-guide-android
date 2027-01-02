package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.BookLore
import io.github.scooper4711.fieldguide.books.Digest
import io.github.scooper4711.fieldguide.books.Edition
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.Reading
import io.github.scooper4711.fieldguide.books.ReadingFormat
import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.tabletopkit.drive.DriveFile
import io.github.scooper4711.tabletopkit.drive.DriveFolder
import io.github.scooper4711.tabletopkit.drive.DriveList
import io.github.scooper4711.tabletopkit.drive.DriveTokens
import io.github.scooper4711.tabletopkit.drive.MadeUpDrive
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlinx.coroutines.delay

/** A device with the app on it, for the made-up Drive it shares with others. No word here is from a real book. */
class MadeUpDevice(private val drive: MadeUpDrive) {
    private val root: File = Files.createTempDirectory("device").toFile()
    val note = File(root, "sync.json")
    val loreFolder = File(root, "lore")
    val lore = LoreFolder(loreFolder)
    var version = 1

    /** What the app gets to work with instead of the plain folder, and how often it asked for one. */
    var folder: (DriveFolder) -> DriveFolder = { it }

    /** What lets it into the Drive: set to another account's while a sync runs, it is as if the user had chosen one. */
    var token = "sample-token"
    var foldersMade = 0

    /** The app as it is after a start. */
    var sync = started()
        private set
    val titles get() = lore.readings().values.map { it.book }.toSet()

    fun restart() {
        sync = started()
    }

    fun cleanUp() = root.deleteRecursively()

    private fun started() = LoreSync(
        SyncTools(lore, note, version, { NOW }) {
            foldersMade += 1
            folder(SlowFolder(drive.folder(Tokens())))
        },
    )

    private inner class Tokens : DriveTokens {
        override suspend fun current(): String = token
        override suspend fun replacing(refused: String): String = token
    }

    companion object {
        val NOW: Instant = Instant.parse("2026-12-30T07:00:00Z")

        fun key(title: String): String = ReadingName.bookKey(title)

        private const val PRINTED = "2026-03-01T08:30:00Z"

        fun reading(title: String, rules: Int = 1, catalog: Int = 7): Reading {
            val book = BookLore(
                title, Digest.of(title), Edition.of(Instant.parse(PRINTED)), rules, NOW,
                creatures = mapOf("tinmouse" to CreatureLore(listOf("It squeaks."))),
            )
            return Reading(book, "android", ReadingName.key("mouse"), catalog)
        }

        fun MadeUpDrive.put(reading: Reading) = put(reading.name.fileName, ReadingFormat.bytes(reading))
    }
}

/** Every call takes its time, as over a network, so that others get their turn meanwhile. */
private class SlowFolder(private val real: DriveFolder) : DriveFolder {
    override suspend fun owner(): String = later { real.owner() }
    override suspend fun list(): DriveList = later { real.list() }
    override suspend fun named(name: String): List<DriveFile> = later { real.named(name) }
    override suspend fun has(file: DriveFile): Boolean = later { real.has(file) }
    override suspend fun read(file: DriveFile, maximumBytes: Long) = later { real.read(file, maximumBytes) }
    override suspend fun add(name: String, bytes: ByteArray): DriveFile = later { real.add(name, bytes) }
    override suspend fun remove(file: DriveFile) = later { real.remove(file) }

    private suspend fun <T> later(call: suspend () -> T): T {
        delay(1)
        return call()
    }
}
