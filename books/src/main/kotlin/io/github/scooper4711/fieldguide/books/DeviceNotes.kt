package io.github.scooper4711.fieldguide.books

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What this device knows about its own books. It never leaves the device: it holds where the user's files are.
 *
 * @property folder the address of the folder the user chose, as Android's file picker gave it; empty without one
 * @property readHere the names of the readings this device made itself. Any other one came from elsewhere, also when
 *   nothing is known about it, so that lore is never sent on by mistake
 * @property looked the PDFs the app has looked at, by address
 * @property tries the PDFs whose reading was started and gave no answer, by address
 */
@Serializable
data class DeviceNotes(
    val folder: String = "",
    val readHere: Set<String> = emptySet(),
    val looked: Map<String, LookedAt> = emptyMap(),
    val tries: Map<String, Tries> = emptyMap(),
)

/**
 * One PDF as it was when the app looked at it, and what came of it.
 *
 * @property size in bytes, as the picker says
 * @property modified when the file last changed, in milliseconds, as the picker says
 * @property sourceDigest the PDF's SHA-256
 * @property readerVersion of this app's rules
 * @property asked the digest of the names that were looked for
 */
@Serializable
data class LookedAt(
    val size: Long,
    val modified: Long,
    val sourceDigest: String,
    val readerVersion: Int,
    val asked: String,
    val verdict: Verdict,
) {
    fun isOf(file: BookFile): Boolean = size == file.size && modified == file.modified
}

/**
 * How often reading a PDF was started without coming to an answer. The app may have died of it, so it counts before the
 * reading starts. A changed file, new rules or new questions start from none.
 */
@Serializable
data class Tries(val size: Long, val modified: Long, val readerVersion: Int, val asked: String, val count: Int) {
    fun isOf(file: BookFile, asked: String): Boolean = size == file.size && modified == file.modified &&
        readerVersion == BookAnswer.RULES_VERSION && this.asked == asked

    companion object {
        /** After this many the app doesn't start it again by itself. */
        const val MOST = 2
    }
}

/** What a book answered. What went wrong only this time (no room, out of memory) isn't one: it is tried again. */
@Serializable
enum class Verdict {
    @SerialName("lore")
    GaveLore,

    @SerialName("empty")
    HasNone,

    @SerialName("protected")
    IsProtected,

    @SerialName("unreadable")
    CannotBeRead,
}
