package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.LoreStorageError
import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What the note's file says. */
internal sealed interface Noted {
    /** There is none: sync was never turned on, or is off. */
    data object Nothing : Noted

    data class Known(val note: SyncNote) : Noted

    /** It can't be understood, or a later version of the app wrote it. */
    data object Unreadable : Noted
}

/**
 * The file with this device's note of the sync. One that can't be read stays where it is until the user decides what
 * now: moved away, it would look at the next start as if sync had been off.
 */
internal class SyncNoteFile(private val file: File) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Throws(LoreStorageError::class)
    fun load(): Noted = storing("Reading the note of the sync") {
        if (file.exists()) understood(file.readBytes()) else Noted.Nothing
    }

    @Throws(LoreStorageError::class)
    fun save(note: SyncNote) = storing("Saving the note of the sync") {
        val fields = json.encodeToJsonElement(SyncNote.serializer(), note).jsonObject
        val versioned = JsonObject(mapOf(VERSION_FIELD to JsonPrimitive(VERSION)) + fields)
        AtomicFile.write(file, versioned.toString().toByteArray())
    }

    @Throws(LoreStorageError::class)
    fun remove() {
        storing("Removing the note of the sync") { Files.deleteIfExists(file.toPath()) }
    }

    private fun understood(bytes: ByteArray): Noted = try {
        val root = json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject
        require(root[VERSION_FIELD]?.jsonPrimitive?.int == VERSION) { "Another version" }
        Noted.Known(json.decodeFromJsonElement(SyncNote.serializer(), root))
    } catch (_: IllegalArgumentException) {
        Noted.Unreadable
    } catch (_: CharacterCodingException) {
        Noted.Unreadable
    }

    private fun <T> storing(operation: String, action: () -> T): T = try {
        action()
    } catch (failure: IOException) {
        throw LoreStorageError(operation, StorageError.describe("the file can't be used", failure))
    }

    private companion object {
        const val VERSION_FIELD = "version"
        const val VERSION = 1
    }
}
