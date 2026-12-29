package io.github.scooper4711.fieldguide.lore

/**
 * What the user's books give an entry, with the books it was read from, to name them under it.
 *
 * @param from the books' titles, in the order the page shows what they gave
 */
class SourcedLore<out Lore : ShownLore>(val lore: Lore, from: List<String>) : ShownLore {
    /** The books' titles, each once. */
    val books = from.distinct()

    /** The lore, then the books it is from, as an entry's page ends with its own. */
    override val html get() = lore.html + source()

    private fun source(): String =
        if (books.isEmpty()) "" else "<footer class=\"source\">From ${HtmlText.escape(titles())}</footer>"

    /** "A", "A and B", or "A, B, and C". */
    private fun titles(): String = when (books.size) {
        1 -> books.single()
        2 -> books.joinToString(" and ")
        else -> books.dropLast(1).joinToString(", ") + ", and " + books.last()
    }
}
