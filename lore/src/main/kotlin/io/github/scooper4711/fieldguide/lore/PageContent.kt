package io.github.scooper4711.fieldguide.lore

/** The part of a page a book's text stands in: without the page number, the running header and the chapter tabs. */
internal object PageContent {
    private const val FOOT = 32.0
    private const val HEAD = 0.05

    /**
     * The page's lines in reading order, without its margins and its running header: `sideMargin` is each side's, as a
     * part of the width.
     */
    fun lines(page: TextPage, sideMargin: Double): List<TextLine> {
        val top = page.frame.top - page.frame.height * HEAD
        val lines = linesWithHeader(page, sideMargin).filter { it.box.middleY < top }
        return ColumnOrder.lines(lines, page.frame.width)
    }

    /** The page's lines as they come, without its foot and its sides. */
    fun linesWithHeader(page: TextPage, sideMargin: Double): List<TextLine> {
        val frame = page.frame
        val margin = frame.width * sideMargin
        val across = frame.left + margin..<frame.right - margin
        val upward = frame.bottom + FOOT..<frame.top
        return page.lines.filter { it.box.middleX in across && it.box.middleY in upward }
    }
}
