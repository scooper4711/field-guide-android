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
     * The columns. The border between two of them is drawn between their labels, in the middle of the widest strip
     * that the fewest of `words`, the rows' text, stand in: a wide column's text reaches past halfway to a narrow one.
     */
    fun columns(words: List<TextLine>): List<TableColumn> {
        val borders = labels.zipWithNext { label, next -> border(label.middle, next.middle, words) }
        val lefts = listOf(Double.NEGATIVE_INFINITY) + borders
        val rights = borders + Double.POSITIVE_INFINITY
        return labels.mapIndexed { index, label ->
            TableColumn(if (index == 0) "Deity" else title(label.text), lefts[index]..<rights[index])
        }
    }

    private fun border(from: Double, to: Double, words: List<TextLine>): Double {
        val between = words.map { it.box }.filter { it.left < to && it.right > from }
        val edges = (between.flatMap { listOf(it.left, it.right) }.filter { it in from..to } + from + to).sorted()
        val strips = edges.zipWithNext().filter { (left, right) -> right - left > THIN }
        fun crowd(strip: Pair<Double, Double>) = between.count { it.left < strip.second && it.right > strip.first }
        val emptiest = strips.minWithOrNull(compareBy(::crowd, { (left, right) -> left - right }))
        return emptiest?.let { (left, right) -> (left + right) / 2 } ?: ((from + to) / 2)
    }

    companion object {
        private const val FIRST = "DEITY"
        private const val SAME_LINE = 3.0
        private val BETWEEN_WORDS = -2.0..6.0

        /** How far above or below the first label's middle the others may stand. */
        private const val REACH = 12.0
        private const val MOST_LABELS = 40

        /** A strip this narrow is a gap between two words, or none at all. */
        private const val THIN = 2.0
        private val CAPITALS = Regex("""\b[A-Z][A-Z&]+\b""")

        /** Whether a page with these lines can have a header, so that others needn't have their words looked at. */
        fun mayBeIn(lines: List<TextLine>) = lines.any { FIRST in it.text }

        /**
         * The header among a page's words, or null on a page without one. A single label has no column to give, and no
         * table has more than [MOST_LABELS].
         */
        fun of(words: List<TextLine>): TableHeader? {
            val capitals = words.flatMap(::capitals)
            val deity = capitals.firstOrNull { it.text == FIRST } ?: return null
            val row = capitals.filter { abs(it.box.middleY - deity.box.middleY) <= REACH }
            val labels = mutableListOf<Label>()
            for (word in row.sortedBy { it.box.left }) {
                ReadingStopped.look()
                labels.lastOrNull { it.takes(word) }?.add(word) ?: labels.add(Label(word))
                if (labels.size > MOST_LABELS) return null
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
