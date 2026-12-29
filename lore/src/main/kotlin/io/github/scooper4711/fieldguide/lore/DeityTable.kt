package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/**
 * Reads deities' stat lines from a table such as the Divine Mysteries Web Supplement's: a header row of labels in
 * capitals ("DEITY", "TITLE", "EDICTS") above a row for each deity, its name in the first column. Rows are as tall as
 * their longest cell and the name stands in the middle of its row, so each cell goes to the name nearest its middle.
 *
 * Field Guide's rules, on words instead of lines: a PDF reader makes one line of cells that stand close together.
 */
class DeityTable(names: List<String>) {
    private val spellings = names.asReversed().associateBy(TextRepair::matchKey)

    /** The stat lines of each deity found, by its name as `names` spells it. A deity on two pages keeps the first. */
    fun rows(pages: List<TextPage>): Map<String, List<StatLine>> =
        pages.asReversed().map(::rows).fold(emptyMap()) { later, earlier -> later + earlier }

    private fun rows(page: TextPage): Map<String, List<StatLine>> {
        val header = TableHeader.of(page.words) ?: return emptyMap()
        val words = page.words.filter { it.box.middleY < header.bottom && it.box.bottom > FOOT }
        val columns = header.columns(TableText.lines(words, TableText.GAP))
        val cells = columns.map { column -> cells(words.filter { it.box.middleX in column.span }) }
        val names = cells.first()
        val rows = mutableMapOf<String, MutableList<StatLine>>()
        for ((column, blocks) in columns.zip(cells).drop(1)) {
            for (block in blocks) {
                val nearest = names.minByOrNull { abs(middle(it) - middle(block)) } ?: continue
                val name = spellings[TextRepair.matchKey(text(nearest))] ?: continue
                rows.getOrPut(name, ::mutableListOf) += StatLine(column.label, text(block))
            }
        }
        return rows
    }

    /** A column's words as cells: a gap wider than a line's spacing starts another. Bold lines are headings. */
    private fun cells(words: List<TextLine>): List<List<TextLine>> {
        val cells = mutableListOf<MutableList<TextLine>>()
        for (line in TableText.lines(words).filterNot { it.startsBold }) {
            val above = cells.lastOrNull()?.last()
            if (above != null && above.box.bottom - line.box.bottom <= SPACING * line.size) cells.last() += line
            else cells += mutableListOf(line)
        }
        return cells
    }

    private fun middle(cell: List<TextLine>) = (cell.first().box.top + cell.last().box.bottom) / 2

    /** A cell's text, without the marks that point to Divine Mysteries. */
    private fun text(cell: List<TextLine>) =
        TextRepair.join(cell.map { it.text }).filterNot { it in MARKS }.trim()

    private companion object {
        /** Below it stands the page's footer. */
        const val FOOT = 20.0

        /** How far apart the lines of one cell stand, in sizes of their letters. */
        const val SPACING = 1.6
        const val MARKS = "\u2020*"
    }
}

/** Makes lines of words that stand on one baseline. */
internal object TableText {
    /** The gap, in sizes of the letters, that parts two columns. */
    const val GAP = 0.8

    /** How far apart two baselines may be and still be one, in sizes of the letters. */
    private const val LEVEL = 0.3

    /** The lines from top to bottom, cut where a gap is wider than `gap` sizes of the letters. */
    fun lines(words: List<TextLine>, gap: Double = Double.MAX_VALUE): List<TextLine> {
        val rows = mutableListOf<MutableList<TextLine>>()
        for (word in words.sortedByDescending { it.box.bottom }) {
            val row = rows.lastOrNull()?.takeIf { it.first().box.bottom - word.box.bottom <= LEVEL * word.size }
            if (row != null) row += word else rows += mutableListOf(word)
        }
        return rows.flatMap { row -> joined(row.sortedBy { it.box.left }, gap) }
    }

    private fun joined(row: List<TextLine>, gap: Double): List<TextLine> {
        val lines = mutableListOf<TextLine>()
        for (word in row) {
            val before = lines.lastOrNull()
            if (before != null && word.box.left - before.box.right <= gap * word.size) {
                lines[lines.lastIndex] = before.joinedTo(word)
            } else {
                lines += word
            }
        }
        return lines
    }
}
