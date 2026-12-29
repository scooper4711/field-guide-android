package io.github.scooper4711.fieldguide.lore

import java.text.Normalizer

/**
 * Repairs text read from a PDF: lines joined into paragraphs, and the case of headings set in Paizo's display fonts,
 * whose joined-letter glyphs read back as capitals ("MaMMon", "The ShADow War").
 */
object TextRepair {
    private const val SOFT_HYPHEN = "\u00AD"

    /** What a line can end in and be joined to the next without a space: a hyphen, an em dash, a soft hyphen. */
    private val joiners = listOf("-", "\u2014", SOFT_HYPHEN)

    /** The words a title leaves lowercase after its first word. */
    private val minorWords =
        setOf("a", "an", "and", "as", "at", "by", "for", "in", "of", "on", "or", "the", "to", "with")

    private val romanLengths = 2..4

    /** The kinds of number `Character.isLetterOrDigit` leaves out, such as "\u2163" and "\u00BD". */
    private val otherNumbers = setOf(Character.LETTER_NUMBER.toInt(), Character.OTHER_NUMBER.toInt())

    /**
     * The lines of one paragraph as one string. Paizo doesn't break words across lines, so a hyphen at a line's end
     * belongs to a compound ("self-" + "importance") and joins without a space; soft hyphens are dropped.
     */
    fun join(lines: List<String>): String {
        val result = StringBuilder()
        for (line in lines.map { it.trim() }.filter { it.isNotEmpty() }) {
            if (result.isNotEmpty() && joiners.none { result.endsWith(it) }) result.append(' ')
            result.append(line)
        }
        return result.toString().replace(SOFT_HYPHEN, "")
    }

    /**
     * A heading's words with their case repaired: the first letter is kept and the rest lowercased; roman numerals
     * are capitalized. A heading equal to one of `names` (ignoring case and accents) takes that spelling.
     */
    fun heading(text: String, names: List<String> = emptyList()): String {
        val key = matchKey(text)
        return names.firstOrNull { matchKey(it) == key } ?: text.split(" ").joinToString(" ", transform = ::word)
    }

    /** A line set in capitals in title case: "MASTER OF THE FIRST VAULT" becomes "Master of the First Vault". */
    fun titleCase(text: String): String =
        text.lowercase().split(" ").filter { it.isNotEmpty() }.mapIndexed { index, word ->
            when {
                index > 0 && word in minorWords -> word
                isRomanNumeral(word.uppercase()) -> word.uppercase()
                else -> word.split("-").joinToString("-") { it.take(1).uppercase() + it.drop(1) }
            }
        }.joinToString(" ")

    /** The form two names are compared in: lowercased, without accents, daggers, asterisks or punctuation. */
    fun matchKey(text: String): String {
        val folded = Normalizer.normalize(text, Normalizer.Form.NFD).lowercase()
        return buildString {
            var index = 0
            while (index < folded.length) {
                val point = folded.codePointAt(index)
                if (isLetterOrNumber(point)) appendCodePoint(point)
                index += Character.charCount(point)
            }
        }
    }

    private fun word(word: String): String =
        if (isRomanNumeral(word.filter { it.isLetter() }.uppercase())) word.uppercase()
        else word.take(1) + word.drop(1).lowercase()

    /** Two to four of I, V and X, such as "II" or "IV"; a lone "I" is the pronoun. */
    private fun isRomanNumeral(letters: String) = letters.length in romanLengths && letters.all { it in "IVX" }

    /** Letters and every kind of number, as Swift's `CharacterSet.alphanumerics` has them. */
    private fun isLetterOrNumber(point: Int) = Character.isLetterOrDigit(point) ||
        Character.getType(point) in otherNumbers
}

/**
 * How many characters a person sees: an accent set as a character of its own isn't counted. Swift's `count`, which
 * the limits of the reading rules are written for.
 */
internal fun String.characterCount(): Int {
    val composed = Normalizer.normalize(this, Normalizer.Form.NFC)
    return composed.codePointCount(0, composed.length)
}
