package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/**
 * Makes a page's lines from its letters, as Field Guide's rules expect them. A PDF reader often gives two columns as
 * one line. So a line is cut wherever a wide gap stands, and the pieces on one side of the columns' split are joined
 * again.
 *
 * Give it the letters in the reader's order, with [addSpace] and [endLine] where the reader sees a space and a line's
 * end. `frame` is the PDF's media box, in the letters' own coordinates.
 */
class PageLines(private val frame: Box) {
    private val pieces = mutableListOf<LinePiece>()
    private var open: LinePiece? = null
    private var last: Letter? = null
    private var line = 0

    /** The page's letters as they came, null for each space or line's end that the reader sees. */
    private val letters = mutableListOf<Letter?>()

    fun add(letter: Letter) {
        letters += letter
        val before = last
        val isBackward = before != null && letter.isBackwardFrom(before)
        if (isBackward || before != null && letter.gapFrom(before) > GAP * letter.run.size) open = null
        val piece = open ?: LinePiece(line, isBackward).also {
            pieces += it
            open = it
        }
        piece.add(letter)
        last = letter
    }

    /** The reader sees a space here that the PDF holds no letter for. */
    fun addSpace() {
        letters += null
        open?.addSpace()
    }

    fun endLine() {
        letters += null
        open = null
        last = null
        line++
    }

    /** The page, with the lines in the reader's order. */
    fun page(): TextPage {
        val cut = pieces.mapNotNull { piece -> piece.line()?.let { piece to it } }
        val split = ColumnOrder.split(cut.map { it.second }, frame.width)
        val lines = mutableListOf<TextLine>()
        var lineOfLast = -1
        for ((piece, text) in cut) {
            val before = lines.lastOrNull()
            val isSameLine = piece.line == lineOfLast && !piece.isBackward
            if (before != null && isSameLine && before.box.left < split == text.box.left < split) {
                lines[lines.lastIndex] = before.joinedTo(text)
            } else {
                lines += text
            }
            lineOfLast = piece.line
        }
        return TextPage(frame, lines, if (TableHeader.mayBeIn(lines)) tableWords() else emptyList())
    }

    /** The page's words when a table's header is among them. Many a page only has the word in a heading. */
    private fun tableWords(): List<TextLine> = words().takeIf { TableHeader.of(it) != null }.orEmpty()

    /** The letters between two spaces, each word a line of its own. */
    private fun words(): List<TextLine> {
        val words = mutableListOf<LinePiece>()
        var before: Letter? = null
        for (letter in letters) {
            if (letter != null && letter.run.text.isNotBlank()) {
                if (before == null || letter.startsWordAfter(before)) words += LinePiece(0, false)
                words.last().add(letter)
                before = letter
            } else {
                before = null
            }
        }
        return words.mapNotNull { it.line() }
    }

    private fun Letter.startsWordAfter(before: Letter) =
        isBackwardFrom(before) || gapFrom(before) > WORD_GAP * run.size ||
            abs(box.bottom - before.box.bottom) > run.size

    private fun Letter.gapFrom(before: Letter) = along.start - before.along.end

    private fun Letter.isBackwardFrom(before: Letter) =
        along.direction != before.along.direction || gapFrom(before) < -BACKWARD * run.size

    private companion object {
        /** The gap that cuts a line, and the step back that starts another, in sizes of the letter after it. */
        const val GAP = 0.8
        const val BACKWARD = 2.0

        /** The gap that ends a word, where the PDF holds no letter for the space. */
        const val WORD_GAP = 0.25
    }
}

/** A stretch of letters without a wide gap. `isBackward` when it starts left of where the letters before it ended. */
private class LinePiece(val line: Int, val isBackward: Boolean) {
    private class Run(val font: String, val size: Double) {
        val text = StringBuilder()
    }

    private val runs = mutableListOf<Run>()
    private var box: Box? = null

    fun add(letter: Letter) {
        val text = LetterSigns.plain(letter.run.text)
        if (text.isEmpty()) return
        val run = runs.lastOrNull()?.takeIf { it.font == letter.run.font && it.size == letter.run.size }
            ?: Run(letter.run.font, letter.run.size).also { runs += it }
        run.text.append(text)
        // A space is no part of the line's box: one at its end would move the edge between the columns.
        if (text.isNotBlank()) box = box?.around(letter.box) ?: letter.box
    }

    /** One space at the end, never a second one. */
    fun addSpace() {
        val text = runs.lastOrNull()?.text ?: return
        if (!text.endsWith(' ')) text.append(' ')
    }

    /** The piece as a line without the spaces around it, or null when it holds nothing but spaces. */
    fun line(): TextLine? {
        val place = box ?: return null
        val shown = runs.dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }
        val texts = shown.mapIndexed { index, run ->
            val text = if (index == 0) run.text.trimStart() else run.text
            TextRun((if (index == shown.lastIndex) text.trimEnd() else text).toString(), run.font, run.size)
        }
        return TextLine(texts, place)
    }
}
