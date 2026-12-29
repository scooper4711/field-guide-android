package io.github.scooper4711.fieldguide.lore

/** The part of a page a book's text stands in: without the page number, the running header and the chapter tabs. */
internal object PageContent {
    private const val FOOT = 32.0
    private const val HEAD = 0.05

    /** The page's lines in reading order, without its margins: `sideMargin` is each side's, as a part of the width. */
    fun lines(page: TextPage, sideMargin: Double): List<TextLine> {
        val frame = page.frame
        val margin = frame.width * sideMargin
        val across = frame.left + margin..<frame.right - margin
        val upward = frame.bottom + FOOT..<frame.top - frame.height * HEAD
        val lines = page.lines.filter { it.box.middleX in across && it.box.middleY in upward }
        return ColumnOrder.lines(lines, frame.width)
    }
}
