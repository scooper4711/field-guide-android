package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.ReadingStopped
import io.github.scooper4711.fieldguide.lore.TextPage
import io.github.scooper4711.fieldguide.lore.TextRepair

/**
 * Knows a book whose file has another name by its own copyright line, "Lamps & Spoons © 2026, Paizo Inc.": the last
 * one in the book's closing pages that names a book of the list, since the lines before it credit other books. A sample
 * credits the real book last and has no line of its own, so a book whose closing pages name a sample is that sample.
 */
object BookNotice {
    private const val CLOSING_PAGES = 8
    private const val SIGN = '\u00A9'
    private val holder = Regex("""\s*\d{4},?\s*Paizo""")
    private val spaces = Regex("""\s+""")

    fun book(pages: List<TextPage>, list: SourcebookList): Sourcebook? {
        val closing = pages.takeLast(CLOSING_PAGES).joinToString("\n") { page ->
            page.lines.joinToString("\n") { it.text }
        }
        return sample(closing, list) ?: names(closing).mapNotNull(list::named).lastOrNull()
    }

    /** The sample `text` names, wherever its lines break. */
    private fun sample(text: String, list: SourcebookList): Sourcebook? {
        val key = TextRepair.matchKey(text)
        return list.samples.map { it.book }.firstOrNull { TextRepair.matchKey(it.title) in key }
    }

    /** What stands before each copyright of Paizo's, back to the line's start or to the copyright before it. */
    private fun names(text: String): List<String> {
        var from = 0
        return text.indices.filter { text[it] == SIGN }.mapNotNull { sign ->
            ReadingStopped.look()
            val name = text.substring(from, sign).trimEnd().substringAfterLast('\n')
            val end = holder.matchAt(text, sign + 1)?.range?.last
            from = (end ?: sign) + 1
            // Thousands of spaces in a row would keep the patterns for a book's name busy for hours.
            name.takeIf { end != null }?.replace(spaces, " ")
        }
    }
}
