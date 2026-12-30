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
 * What every reading has lore for, by file name, so that a page opens only the books that have something for it. An
 * entry is made while its reading is in memory anyway; made for a page, it would keep that page waiting. It can always
 * be made again from the readings, so nothing that goes wrong with this file is an error.
 */
internal class LoreIndex(private val file: File) {
    @Serializable
    private class Record(val version: Int, val files: Map<String, FileContents>)

    private val files by lazy { load().toMutableMap() }

    @Synchronized
    operator fun get(name: ReadingName): FileContents? = files[name.fileName]

    /** Whether it knows each of `sizes`, and nothing else. */
    @Synchronized
    fun fits(sizes: Map<ReadingName, Long>): Boolean =
        files.mapValues { it.value.size } == sizes.mapKeys { it.key.fileName }

    /** Takes in what `name` holds. Only the readings in `kept` stay. */
    @Synchronized
    fun add(name: ReadingName, contents: FileContents, kept: Collection<ReadingName>) {
        files[name.fileName] = contents
        files.keys.retainAll(kept.map { it.fileName }.toSet())
        save()
    }

    @Synchronized
    fun replace(contents: Map<ReadingName, FileContents>) {
        val fitting = contents.mapKeys { it.key.fileName }
        if (files == fitting) return
        files.clear()
        files.putAll(fitting)
        save()
    }

    private fun load(): Map<String, FileContents> = try {
        val record = json.decodeFromString(Record.serializer(), file.readText())
        if (record.version == VERSION) record.files else emptyMap()
    } catch (_: IOException) {
        emptyMap()
    } catch (_: IllegalArgumentException) {
        emptyMap()
    }

    private fun save() {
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
