package io.github.scooper4711.fieldguide.books

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.DateTimeException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What came of opening a reading's file. */
sealed interface Opened {
    data class Lore(val reading: Reading) : Opened

    data class Refused(val reason: Reason) : Opened

    enum class Reason {
        /** A later version of the app wrote it: updating this one helps. */
        FromNewerApp,

        /** Larger than any book's lore. */
        TooBig,

        /** Not a reading's file, or a broken one, or not the lore its name says. */
        Damaged,
    }
}

/**
 * A reading as the bytes of its file: packed JSON, the same on the device and in Drive, with Field Guide's own names
 * for a book's fields. Every file is opened as something a stranger may have written.
 */
object ReadingFormat {
    private const val FORMAT = "field-guide-lore"

    /** The most a file may hold, packed: what Drive takes in one request with the file's name. */
    const val MOST_PACKED = 5 * 1024 * 1024

    /** The most it may unpack to. The whole text of a large bestiary is about 2 MB. */
    const val MOST_UNPACKED = 8 * 1024 * 1024

    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun bytes(reading: Reading): ByteArray {
        val text = json.encodeToString(ReadingRecord.serializer(), ReadingRecord.of(reading, FORMAT))
        val packed = ByteArrayOutputStream()
        GZIPOutputStream(packed).use { it.write(text.toByteArray()) }
        return packed.toByteArray()
    }

    /** The reading in `bytes`, the file called `name`. */
    fun open(name: ReadingName, bytes: ByteArray): Opened {
        if (bytes.size > MOST_PACKED) return Opened.Refused(Opened.Reason.TooBig)
        return try {
            opened(name, bytes)
        } catch (_: IOException) {
            damaged
        } catch (_: IllegalArgumentException) {
            damaged
        } catch (_: DateTimeException) {
            damaged
        }
    }

    private fun opened(name: ReadingName, bytes: ByteArray): Opened {
        val text = GZIPInputStream(bytes.inputStream()).use(::unpacked)
            ?: return Opened.Refused(Opened.Reason.TooBig)
        val root = json.parseToJsonElement(text.decodeToString(throwOnInvalidSequence = true))
        require(field(root, "format").content == FORMAT) { "Another kind of file" }
        if (field(root, "version").int > ReadingName.FORMAT) return Opened.Refused(Opened.Reason.FromNewerApp)
        val reading = json.decodeFromJsonElement(ReadingRecord.serializer(), root).reading()
        return if (reading.name == name) Opened.Lore(reading) else damaged
    }

    private fun field(root: JsonElement, name: String) =
        requireNotNull(root.jsonObject[name]) { "No $name" }.jsonPrimitive

    /** All of `stream`, or null when it is more than a book's lore can be. */
    private fun unpacked(stream: InputStream): ByteArray? {
        val bytes = ByteArrayOutputStream()
        val piece = ByteArray(1 shl 16)
        while (true) {
            val count = stream.read(piece)
            if (count < 0) return bytes.toByteArray()
            if (bytes.size() + count > MOST_UNPACKED) return null
            bytes.write(piece, 0, count)
        }
    }

    private val damaged = Opened.Refused(Opened.Reason.Damaged)
}
