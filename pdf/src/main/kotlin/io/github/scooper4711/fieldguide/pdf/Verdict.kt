package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.lore.TextPage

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

    /** There isn't room for the reader's scratch file, which grows about as big as the book. Nothing was read. */
    NO_ROOM,
}

/** What came of reading a book. `pages` is empty unless the verdict is [Verdict.READ]: half a book is never given. */
class Reading(val verdict: Verdict, val pages: List<TextPage> = emptyList())
