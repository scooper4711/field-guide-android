package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.TextOrder

/** The letters a list shows for an entry without a picture. */
object Initials {
    /** How many words of a name give a letter. */
    private const val LIMIT = 2

    /**
     * The first letter or digit of each of the name's first two words, in capitals: "AG" for "Aapoph Granitescale",
     * "ZF" for "'Zombie' Flesh Golem", "B" for "Beluthus". Quotation marks and other signs are skipped, and so is
     * a word without a letter or digit.
     */
    fun of(name: String): String =
        TextOrder.unquoted(name).split(Regex("\\s+"))
            .mapNotNull(::initial)
            .take(LIMIT)
            .joinToString("")

    /** The word's first letter or digit as text, whole even when it takes two `Char`s; null when it has none. */
    private fun initial(word: String): String? {
        var index = 0
        while (index < word.length) {
            val point = word.codePointAt(index)
            if (Character.isLetterOrDigit(point)) return String(Character.toChars(point)).uppercase()
            index += Character.charCount(point)
        }
        return null
    }
}
