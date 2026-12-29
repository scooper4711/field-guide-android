package io.github.scooper4711.fieldguide.books

import java.time.DateTimeException

/**
 * The name of a reading's file, on the device and in the user's Drive. The same name always means the same lore, and
 * the name alone says which of a book's readings to use, so nothing has to be opened to choose.
 *
 * Android takes names of at most 255 bytes, and a file being written has a longer one for a moment. So of the three
 * digests only the PDF's is whole.
 */
data class ReadingName(
    val book: String,
    val sourceDigest: String,
    val edition: Edition,
    val reader: String,
    val readerVersion: Int,
    val asked: String,
    val catalog: Int,
) : Comparable<ReadingName> {
    init {
        require(KEY.matches(book) && KEY.matches(asked)) { "A reading's name holds keys" }
        require(DIGEST.matches(sourceDigest)) { "A reading's name holds the PDF's digest" }
        require(READER.matches(reader) && readerVersion in NUMBERS && catalog in NUMBERS) { "A reader has a version" }
    }

    val fileName: String
        get() = PREFIX + listOf(book, sourceDigest, edition.key, reader, readerVersion, asked, catalog)
            .joinToString("-") + SUFFIX

    /**
     * Which of two readings of one book is better: the later edition, then the newer reader, then the newer catalog.
     * The rest only makes every device choose the same one. Two programs' versions say nothing about each other, so
     * between them the name decides.
     */
    override fun compareTo(other: ReadingName): Int = ORDER.compare(this, other)

    /** Whether this reading should take `other`'s place: it is better, and not the same lore from a newer catalog. */
    fun replaces(other: ReadingName): Boolean = this > other && !hasLoreOf(other)

    /** Whether both came from the same PDF, by the same rules, asked for the same names. */
    fun hasLoreOf(other: ReadingName): Boolean = book == other.book && sourceDigest == other.sourceDigest &&
        reader == other.reader && readerVersion == other.readerVersion && asked == other.asked

    companion object {
        /** The names every version of this format starts with; the number is the format's. */
        const val FAMILY = "fg-lore-"
        const val FORMAT = 1
        private const val PREFIX = "$FAMILY$FORMAT-"
        private const val SUFFIX = ".json.gz"
        private const val KEY_LENGTH = 32
        private val NUMBERS = 0..999_999_999
        private val KEY = Regex("[0-9a-f]{$KEY_LENGTH}")
        private val DIGEST = Regex("[0-9a-f]{64}")
        private val READER = Regex("[a-z]{1,16}")
        private val ORDER = compareBy<ReadingName>(
            { it.edition }, { it.reader }, { it.readerVersion }, { it.catalog }, { it.sourceDigest }, { it.asked },
            { it.book },
        )

        /** A book's part of the name: a digest, so that any title makes a valid name. */
        fun bookKey(title: String): String = key(title)

        /** The first half of the text's SHA-256: enough to tell a few thousand texts apart. */
        fun key(text: String): String = Digest.of(text).take(KEY_LENGTH)

        /** The reading `fileName` names, or null for any other file, also one of a later format. */
        fun parse(fileName: String): ReadingName? {
            if (!fileName.startsWith(PREFIX) || !fileName.endsWith(SUFFIX)) return null
            val parts = fileName.removePrefix(PREFIX).removeSuffix(SUFFIX).split("-")
            val name = try {
                named(parts)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: DateTimeException) {
                null
            }
            // Only the one spelling this app writes: "01" for a version would be a second name for the same lore.
            return name?.takeIf { it.fileName == fileName }
        }

        private fun named(parts: List<String>): ReadingName {
            require(parts.size == PARTS) { "A reading's name has $PARTS parts" }
            val (book, sourceDigest, edition, reader, readerVersion) = parts
            val (asked, catalog) = parts.drop(PARTS - 2)
            return ReadingName(
                book, sourceDigest, Edition.parse(edition), reader, readerVersion.toInt(), asked, catalog.toInt(),
            )
        }

        private const val PARTS = 7
    }
}
