package io.github.scooper4711.fieldguide.books

/**
 * How a book of the list stands on this device.
 *
 * @property file its PDF in the user's folder, the largest when there are several; null without one
 */
data class BookStanding(val book: Sourcebook, val file: BookFile?, val standing: Standing) {
    companion object {
        /** Every book of the list, in the list's order, going by the PDFs in the user's folder. Opens none of them. */
        fun all(files: List<BookFile>, asking: Asking, lore: LoreFolder): List<BookStanding> =
            BookPlan(asking, lore).standings(files)
    }
}

/** What is remembered of a book. */
sealed interface Standing {
    /** Its lore is here, whoever read it, or its PDF answered that there is none. */
    data class Answered(val verdict: Verdict) : Standing

    data object Unread : Standing

    /** It couldn't be read, and the next run tries once more. */
    data object Failed : Standing

    /** It is read again only when the user asks for it. */
    data object Parked : Standing
}
