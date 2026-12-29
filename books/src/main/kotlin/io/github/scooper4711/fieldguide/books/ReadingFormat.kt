package io.github.scooper4711.fieldguide.books

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.DateTimeException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream

/** What came of opening a reading's file. */
sealed interface Opened {
    data class Lore(val reading: Reading) : Opened

    data class Refused(val reason: Reason) : Opened

    enum class Reason {
        /** A later version of the app wrote it: updating this one helps. */
        FromNewerApp,

        /** Larger than any book's lore. */
        TooBig,

        /** The file can't be read right now. It may be fine: nothing is concluded from it. */
        NotNow,

        /** Not a reading's file, or a broken one, or not the lore its name says. */
        Damaged,
    }
}

/** A book gave more lore than any book has. That is about the book, and not about the device's storage. */
class TooMuchLore : Exception("packing lore: more than a book can have")

/**
 * A reading as the bytes of its file: packed JSON, the same on the device and in Drive, with Field Guide's own names
 * for a book's fields. Every file is opened as something a stranger may have written.
 */
object ReadingFormat {
    private const val FORMAT = "field-guide-lore"

    /** The most a file may hold, packed: what the kit's Drive folder takes. */
    const val MOST_PACKED = 4_990_000

    /** The most it may unpack to. The whole text of a large bestiary is about 2 MB. */
    const val MOST_UNPACKED = 8 * 1024 * 1024

    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    /** The bytes to keep. Lore that would be too much to open again stops here, before all of it is in memory. */
    @OptIn(ExperimentalSerializationApi::class)
    @Throws(TooMuchLore::class)
    fun bytes(reading: Reading): ByteArray {
        val packed = ByteArrayOutputStream()
        GZIPOutputStream(packed).use { pack ->
            json.encodeToStream(ReadingRecord.serializer(), ReadingRecord.of(reading, FORMAT), CountedStream(pack))
        }
        if (packed.size() > MOST_PACKED) throw TooMuchLore()
        return packed.toByteArray()
    }

    private class CountedStream(private val stream: OutputStream) : OutputStream() {
        private var count = 0L

        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()))

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            count += length
            if (count > MOST_UNPACKED) throw TooMuchLore()
            stream.write(bytes, offset, length)
        }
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
        val text = GZIPInputStream(bytes.inputStream()).use(::unpacked)?.decodeToString(throwOnInvalidSequence = true)
            ?: return Opened.Refused(Opened.Reason.TooBig)
        // Read twice rather than into a tree first, which would take many times the text's own memory.
        val head = json.decodeFromString(HeadRecord.serializer(), text)
        require(head.format == FORMAT) { "Another kind of file" }
        if (head.version > ReadingName.FORMAT) return Opened.Refused(Opened.Reason.FromNewerApp)
        val reading = json.decodeFromString(ReadingRecord.serializer(), text).reading()
        return if (reading.name == name) Opened.Lore(reading) else damaged
    }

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
