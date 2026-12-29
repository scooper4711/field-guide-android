package io.github.scooper4711.fieldguide.lore

import java.text.Normalizer

/** Where a letter stands along the line it is written on: `direction` is the line's, in degrees. */
data class Stretch(val start: Double, val length: Double, val direction: Int = 0) {
    val end get() = start + length
}

/**
 * A letter as a PDF reader gives it, or the few letters one sign stands for.
 *
 * @property run the letter, its font without a subset's prefix, and its size
 * @property box its place on the page: as wide as the letter, as high as its font
 */
data class Letter(val run: TextRun, val box: Box, val along: Stretch)

/** Gives a PDF's letters the signs the rules look for. */
internal object LetterSigns {
    private const val PICTURE = '\uFFFC'
    private const val SOFT_HYPHEN = '\u00AD'
    private const val HYPHEN = '\u2010'
    private const val UNBROKEN_HYPHEN = '\u2011'
    private const val UNBROKEN_SPACE = '\u00A0'
    private val joinedLetters = '\uFB00'..'\uFB06'

    /**
     * The text with joined letters ("fi" as one sign) taken apart, one kind of hyphen and one kind of space, and
     * without pictures and control characters, which some fonts' action icons read back as. The soft hyphen stays: it
     * tells [TextRepair] that a word goes on.
     */
    fun plain(text: String): String =
        if (text.all { it in ' '..'~' }) text else text.map(::plain).joinToString("")

    private fun plain(sign: Char): String = when (sign) {
        in joinedLetters -> Normalizer.normalize(sign.toString(), Normalizer.Form.NFKC)
        HYPHEN, UNBROKEN_HYPHEN -> "-"
        UNBROKEN_SPACE -> " "
        SOFT_HYPHEN, '\t' -> sign.toString()
        PICTURE -> ""
        else -> if (sign.isISOControl() || sign.category == CharCategory.FORMAT) "" else sign.toString()
    }
}
