package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.tabletopkit.files.AtomicFile
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The file with this device's notes. One that can't be read, or that a later version wrote, is set aside under another
 * name and never written over. The app then goes on as if it knew nothing, which sends nothing and forgets no lore.
 */
internal class DeviceFile(private val file: File) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private var held: DeviceNotes? = null

    /** The notes. While a file that can't be read can't be renamed either, none, and saving fails. */
    fun load(): DeviceNotes = try {
        loadOrSetAside()
    } catch (_: IOException) {
        DeviceNotes()
    }

    @Throws(IOException::class)
    fun save(notes: DeviceNotes) {
        if (loadOrSetAside() == notes) return
        val fields = json.encodeToJsonElement(DeviceNotes.serializer(), notes).jsonObject
        val versioned = JsonObject(mapOf(VERSION_FIELD to JsonPrimitive(VERSION)) + fields)
        AtomicFile.write(file, versioned.toString().toByteArray())
        held = notes
    }

    /** Removes the notes that were set aside: they hold addresses of the user's files too. */
    @Throws(IOException::class)
    fun removeSetAside() = asideFiles().takeWhile { it.exists() }.forEach { Files.delete(it.toPath()) }

    private fun loadOrSetAside(): DeviceNotes = held ?: run {
        val stored = if (file.exists()) stored() ?: DeviceNotes().also { setAside() } else DeviceNotes()
        stored.also { held = it }
    }

    /** What the file holds, or null when it can't be understood. A file that can't be opened is an error. */
    private fun stored(): DeviceNotes? {
        val bytes = file.readBytes()
        return try {
            val root = json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject
            require(root[VERSION_FIELD]?.jsonPrimitive?.int == VERSION) { "Another version" }
            json.decodeFromJsonElement(DeviceNotes.serializer(), root)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private fun setAside() {
        Files.move(file.toPath(), asideFiles().first { !it.exists() }.toPath())
    }

    private fun asideFiles(): Sequence<File> = generateSequence(1) { it + 1 }
        .map { file.resolveSibling("${file.nameWithoutExtension}-unreadable-$it.${file.extension}") }

    private companion object {
        const val VERSION_FIELD = "version"
        const val VERSION = 1
    }
}
