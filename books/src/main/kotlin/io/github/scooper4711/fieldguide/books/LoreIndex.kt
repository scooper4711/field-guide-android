package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.tabletopkit.files.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What one reading's file has lore for, and how large the file was: another size means another file. */
@Serializable
internal data class FileContents(
    val size: Long,
    val deities: Set<String>,
    val creatures: Set<String>,
    val details: Set<String>,
) {
    companion object {
        fun of(book: BookLore, size: Long) =
            FileContents(size, book.deities.keys, book.creatures.keys, book.details.keys)
    }
}

/**
 * What every reading has lore for, by file name, so that a page opens only the books that have something for it. It is
 * made from the readings and can always be made again, so nothing that goes wrong with this file is an error.
 */
internal class LoreIndex(private val file: File) {
    @Serializable
    private class Record(val version: Int, val files: Map<String, FileContents>)

    fun load(): Map<String, FileContents> = try {
        val record = json.decodeFromString(Record.serializer(), file.readText())
        if (record.version == VERSION) record.files else emptyMap()
    } catch (_: IOException) {
        emptyMap()
    } catch (_: IllegalArgumentException) {
        emptyMap()
    }

    fun save(files: Map<String, FileContents>) {
        try {
            AtomicFile.write(file, json.encodeToString(Record.serializer(), Record(VERSION, files)).toByteArray())
        } catch (_: IOException) {
            // The next start makes it again.
        }
    }

    private companion object {
        const val VERSION = 1
        val json = Json { ignoreUnknownKeys = true }
    }
}
