package io.github.scooper4711.fieldguide.lore

import kotlin.math.floor

/**
 * Puts a page's lines in reading order when its two columns differ in width, as a bestiary's do: a wide column of
 * creatures beside a narrow one of sidebars, which changes sides from page to page. The columns are split where the
 * fewest lines cross; a line across the split is a band of its own, and between bands the left column is read top to
 * bottom, then the right.
 *
 * The distances are Field Guide's: never tune them to what another PDF library measures.
 */
internal object ColumnOrder {
    /** How far past the split a line reaches on both sides to stand across it. */
    private const val CROSSING = 4.0

    /** How far left of a line's start the columns may meet. */
    private const val GUTTER = 3.0

    /** Tops this close are one row. */
    private const val ROW = 2.0
    private const val MIDDLE_START = 0.3
    private const val MIDDLE_END = 0.7

    fun lines(lines: List<TextLine>, pageWidth: Double): List<TextLine> {
        val split = split(lines, pageWidth)
        val ordered = mutableListOf<TextLine>()
        val band = mutableListOf<TextLine>()
        fun closeBand() {
            val (left, right) = band.partition { it.box.left < split }
            ordered += rows(left) + rows(right)
            band.clear()
        }
        for (line in lines.sortedByDescending { it.box.top }) {
            if (line.crosses(split)) {
                closeBand()
                ordered += line
            } else {
                band += line
            }
        }
        closeBand()
        return ordered
    }

    /**
     * The x where the columns meet: of the places a line starts in the page's middle, the one the fewest lines
     * cross; the page's middle when no line starts there.
     */
    fun split(lines: List<TextLine>, pageWidth: Double): Double {
        val middle = pageWidth * MIDDLE_START..pageWidth * MIDDLE_END
        return lines.map { halfUp(it.box.left - GUTTER) }.filter { it in middle }.distinct().sorted()
            .minByOrNull { edge -> lines.count { it.crosses(edge) } } ?: (pageWidth / 2)
    }

    /**
     * A column's lines top to bottom; lines whose tops are within 2 points, as a bullet and its text are, form a row
     * read left to right.
     */
    private fun rows(column: List<TextLine>): List<TextLine> {
        val rows = mutableListOf<MutableList<TextLine>>()
        for (line in column.sortedByDescending { it.box.top }) {
            val row = rows.lastOrNull()?.takeIf { it.first().box.top - line.box.top <= ROW }
            if (row != null) row.add(line) else rows.add(mutableListOf(line))
        }
        return rows.flatMap { row -> row.sortedBy { it.box.left } }
    }

    private fun TextLine.crosses(edge: Double) = box.left < edge - CROSSING && box.right > edge + CROSSING
}

/** The nearest whole number, a half going up as Swift rounds it: Kotlin's own `round` takes 2.5 to 2. */
internal fun halfUp(value: Double): Double = floor(value + 0.5)
