package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/**
 * A deity table's header row: labels in capitals, some of them set over two lines ("DIVINE" above "FONT").
 *
 * @property bottom the lowest point of the header; the rows are below it
 */
internal class TableHeader private constructor(private val labels: List<Label>, val bottom: Double) {
    /** A column's label, from the words it is set in. */
    private class Label(first: TextLine) {
        private val words = mutableListOf(first)
        val middle get() = words.map { it.box }.reduce(Box::around).middleX

        /** The words from top to bottom, those on one line from left to right. */
        val text
            get() = words.sortedWith(compareBy({ -halfUp(it.box.middleY) }, { it.box.left }))
                .joinToString(" ") { it.text }

        fun add(word: TextLine) {
            words += word
        }

        /** Whether `word` belongs to the label: next to it on its line, or above or below it. */
        fun takes(word: TextLine) = words.any { other ->
            if (abs(other.box.middleY - word.box.middleY) < SAME_LINE) word.box.left - other.box.right in BETWEEN_WORDS
            else other.box.left < word.box.right && word.box.left < other.box.right
        }
    }

    /**
     * The columns. A column's text may begin left of its label, which is centered over it, but never left of the
     * middle between two labels. `lines` are the rows' text.
     */
    fun columns(lines: List<TextLine>): List<TableColumn> {
        val starts = lines.filter { it.box.width > SHORT }.groupBy(::nearestLabel) { halfUp(it.box.left) }
        val lefts = labels.indices.map { index ->
            if (index == 0) Double.NEGATIVE_INFINITY else left(index, starts[index].orEmpty())
        }
        return labels.mapIndexed { index, label ->
            val title = if (index == 0) "Deity" else title(label.text)
            TableColumn(title, lefts[index]..<(lefts.getOrNull(index + 1) ?: Double.POSITIVE_INFINITY))
        }
    }

    /** Where most of the column's lines start, or halfway between the labels when that is further left. */
    private fun left(index: Int, starts: List<Double>): Double {
        val between = (labels[index - 1].middle + labels[index].middle) / 2
        val common = starts.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: between
        return minOf(common, between) - 2
    }

    private fun nearestLabel(line: TextLine) = labels.indices.minBy { abs(labels[it].middle - line.box.middleX) }

    companion object {
        private const val FIRST = "DEITY"
        private const val SAME_LINE = 3.0
        private val BETWEEN_WORDS = -2.0..6.0

        /** How far above or below the first label's middle the others may stand. */
        private const val REACH = 12.0

        /** A line this narrow says little about where a column starts. */
        private const val SHORT = 20.0
        private val CAPITALS = Regex("""\b[A-Z][A-Z&]+\b""")

        /** Whether a page with these lines can have a header, so that others needn't have their words looked at. */
        fun mayBeIn(lines: List<TextLine>) = lines.any { FIRST in it.text }

        /** The header among a page's words, or null on a page without one. A single label has no column to give. */
        fun of(words: List<TextLine>): TableHeader? {
            val capitals = words.flatMap(::capitals)
            val deity = capitals.firstOrNull { it.text == FIRST } ?: return null
            val row = capitals.filter { abs(it.box.middleY - deity.box.middleY) <= REACH }
            val labels = mutableListOf<Label>()
            for (word in row.sortedBy { it.box.left }) {
                labels.lastOrNull { it.takes(word) }?.add(word) ?: labels.add(Label(word))
            }
            return if (labels.size > 1) TableHeader(labels, row.minOf { it.box.bottom }) else null
        }

        /** The capitals in a word, without a mark beside them such as "FONT*" has. */
        private fun capitals(word: TextLine): List<TextLine> = CAPITALS.findAll(word.text).toList().map { found ->
            word.copy(runs = listOf(word.runs.first().copy(text = found.value)))
        }

        /** A label as the stat lines spell it. What the table calls a holy symbol is the catalog's religious one. */
        fun title(label: String) = if (label == "HOLY SYMBOL") "Religious Symbol" else TextRepair.titleCase(label)
    }
}

/** A column of a deity table: its label, and from where to where it goes across the page. */
internal class TableColumn(val label: String, val span: OpenEndRange<Double>)
