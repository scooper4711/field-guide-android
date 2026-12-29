package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/**
 * Joins a write-up's prose lines into the paragraphs of its introduction, up to its first subheading (a larger or
 * wholly bold line): the sections after it ("The Church", "Aphorisms", "Divine Allies") mix in sidebars and stat
 * blocks. Paizo justifies its text, so a paragraph ends with a line that stops short of the column's right edge on a
 * sentence's end; where the left edge is steady, an indented line also starts one.
 *
 * The distances are Field Guide's: never tune them to what another PDF library measures.
 */
internal class ParagraphReader(private val lines: List<TextLine>, private val bodySize: Double) {
    fun paragraphs(): List<String> {
        val introduction = lines.takeWhile { !isSubheading(it, bodySize) && IntercessionReader.label(it) == null }
        val paragraphs = mutableListOf<MutableList<String>>()
        for ((index, line) in introduction.withIndex()) {
            ReadingStopped.look()
            val text = text(line, bodySize)
            if (text.isEmpty()) continue
            val isFirst = paragraphs.isEmpty() || startsParagraph(index, introduction)
            if (isFirst) paragraphs.add(mutableListOf(text)) else paragraphs.last().add(text)
        }
        return mendingSplits(paragraphs.map(TextRepair::join))
    }

    private fun startsParagraph(index: Int, lines: List<TextLine>): Boolean =
        index > 0 && (endsParagraph(lines[index - 1], lines) || isIndented(index, lines))

    /** True when `line` ends a sentence short of its column's right edge, which its neighbors in the column reach. */
    private fun endsParagraph(line: TextLine, lines: List<TextLine>): Boolean {
        if (!endsSentence(line.text)) return false
        val rightEdge = lines.filter { abs(it.box.middleY - line.box.middleY) < NEIGHBORS && sameColumn(it, line) }
            .maxOfOrNull { it.box.right } ?: line.box.right
        return line.box.right < rightEdge - SHORT_LINE
    }

    /** True when the line is indented from the steady left edge the lines before and after it share. */
    private fun isIndented(index: Int, lines: List<TextLine>): Boolean {
        if (index + 1 >= lines.size) return false
        val (previous, line, next) = lines.subList(index - 1, index + 2)
        return sameColumn(previous, line) && sameColumn(line, next) &&
            abs(previous.box.left - next.box.left) < STEADY_EDGE && line.box.left > previous.box.left + INDENT
    }

    companion object {
        private const val SUBHEADING = 1.15
        private const val SUPERSCRIPT = 0.7

        /** How far above and below a line its neighbors in the column stand, in points like the rest. */
        private const val NEIGHBORS = 60.0
        private const val SHORT_LINE = 10.0
        private const val STEADY_EDGE = 1.0
        private const val INDENT = 4.0
        private const val SENTENCE_ENDS = ".!?:\u201D\u2019\")"

        fun isSubheading(line: TextLine, bodySize: Double): Boolean =
            line.size > bodySize * SUBHEADING || line.runs.all { it.isBold || it.text.isBlank() }

        /** The line's text without superscripts: runs much smaller than the body text, such as 1e source tags. */
        fun text(line: TextLine, bodySize: Double): String =
            line.runs.filter { it.size >= bodySize * SUPERSCRIPT }.joinToString("") { it.text }.trim()

        /**
         * The paragraphs with any split mid-sentence joined again: one that doesn't end a sentence, followed by one
         * that starts in lowercase, as after a drop cap's indented lines.
         */
        fun mendingSplits(paragraphs: List<String>): List<String> {
            val mended = mutableListOf<String>()
            for (paragraph in paragraphs) {
                ReadingStopped.look()
                val last = mended.lastOrNull().orEmpty()
                if (last.isNotEmpty() && !endsSentence(last) && paragraph.firstOrNull()?.isLowerCase() == true) {
                    mended[mended.lastIndex] = TextRepair.join(listOf(last, paragraph))
                } else {
                    mended.add(paragraph)
                }
            }
            return mended
        }

        private fun endsSentence(text: String) = text.isNotEmpty() && text.last() in SENTENCE_ENDS

        private fun sameColumn(first: TextLine, second: TextLine) =
            first.box.left < second.box.right && second.box.left < first.box.right
    }
}
