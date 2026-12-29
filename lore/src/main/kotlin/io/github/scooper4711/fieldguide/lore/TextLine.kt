package io.github.scooper4711.fieldguide.lore

/** A place on a page in points, as a PDF counts them: from the page's lower left corner, y growing upward. */
data class Box(val left: Double, val bottom: Double, val width: Double, val height: Double) {
    val right get() = left + width
    val top get() = bottom + height
    val middleX get() = left + width / 2
    val middleY get() = bottom + height / 2

    /** The smallest box that holds this one and `other`. */
    internal fun around(other: Box): Box {
        val left = minOf(left, other.left)
        val bottom = minOf(bottom, other.bottom)
        return Box(left, bottom, maxOf(right, other.right) - left, maxOf(top, other.top) - bottom)
    }
}

/** A stretch of a line set in one font: `font` is its name in the PDF without a subset's prefix, "GoodOT-Bold". */
data class TextRun(val text: String, val font: String, val size: Double) {
    val isBold get() = font.contains("bold", ignoreCase = true)

    /** The font's name without its style: "SabonLTStd" for both "SabonLTStd-Roman" and "SabonLTStd-Italic". */
    val family get() = font.split("-").firstOrNull { it.isNotEmpty() } ?: font
}

/** One line of a page's text, and where it is on the page. */
data class TextLine(val runs: List<TextRun>, val box: Box) {
    val text = runs.joinToString("") { it.text }.trim()

    /** The size most of the line's letters are set in, the smaller of two that have as many. */
    val size = runs.groupBy { it.size }
        .mapValues { (_, runs) -> runs.sumOf { it.text.characterCount() } }.entries
        .sortedBy { it.key }.maxByOrNull { it.value }?.key ?: 0.0

    /** The family of the line's first letters' font, which an italic word at its start doesn't change. */
    val family get() = firstRun?.family.orEmpty()

    /** True when the line starts with a bold run, as a stat line's label does. */
    val startsBold get() = firstRun?.isBold ?: false

    /** This line and `next` as one, with a space between them. */
    internal fun joinedTo(next: TextLine): TextLine {
        val end = runs.last()
        return TextLine(runs.dropLast(1) + end.copy(text = end.text + " ") + next.runs, box.around(next.box))
    }

    private val firstRun get() = runs.firstOrNull { it.text.isNotBlank() }
}

/**
 * A page of a book: its frame (the PDF's media box) and its lines.
 *
 * @property words every word with its own place, only on a page that may hold a [DeityTable]; empty on any other, since
 *   a book has very many
 */
data class TextPage(val frame: Box, val lines: List<TextLine>, val words: List<TextLine> = emptyList())
