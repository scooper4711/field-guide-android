package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.lore.TextPage
import java.time.Instant

/** How reading a book ended. Only the first three are about the book itself, and stay true when it is read again. */
enum class Verdict {
    /** Every page was read. */
    READ,

    /** It wants a password or a certificate. */
    PROTECTED,

    /** It isn't a PDF, or too broken to read. */
    BROKEN,

    /** The device's fault, not the book's: no memory, a full disk, too slow, or the reader died. */
    NOT_THIS_TIME,

    /** There isn't room for the reader's scratch file, which grows bigger than the book. Nothing was read. */
    NO_ROOM,
}

/**
 * What came of reading a book. Unless the verdict is [Verdict.READ], it has no pages and no date: half a book is never
 * given.
 *
 * @property modified when the PDF was last changed, by its own word, or null when it doesn't say or can't be right
 */
class Reading(val verdict: Verdict, val pages: List<TextPage> = emptyList(), val modified: Instant? = null)
