package io.github.scooper4711.fieldguide.lore

/** A labeled line of a deity's entry, such as "Edicts" and its text. */
data class StatLine(val label: String, val text: String)

/**
 * A deity's divine intercession: how it intervenes, then its boons and curses from minor to major.
 *
 * @property introduction the paragraphs before the boons and curses
 * @property effects the boons and curses, labeled "Minor Boon" to "Major Curse"
 */
data class Intercession(val introduction: List<String> = emptyList(), val effects: List<StatLine> = emptyList())

/**
 * What a deity's Lore tab shows, read from the user's books: its stat lines and its write-up.
 *
 * @property paragraphs the paragraphs of the write-up's introduction
 * @property intercessionNote set when the intercession was written for the rules before the remaster, to say so
 */
data class DeityLore(
    val statLines: List<StatLine> = emptyList(),
    val paragraphs: List<String> = emptyList(),
    val intercession: Intercession? = null,
    val intercessionNote: String? = null,
) : ShownLore {
    val isEmpty get() = statLines.isEmpty() && paragraphs.isEmpty() && intercession == null

    /** The stat lines the Lore tab shows, in its order. */
    internal val shownLines get() = shownLabels.mapNotNull { label -> statLines.firstOrNull { it.label == label } }

    /**
     * The lore as the Lore tab's HTML, laid out as an entry's page: the stat lines in the panel of an entry's
     * details, a rule, then the write-up and the divine intercession.
     */
    override val html: String
        get() {
            val text = HtmlText.paragraphs(paragraphs) + intercessionHtml()
            val description = if (text.isEmpty()) "" else "<section class=\"description\">$text</section>"
            val lines = panel(shownLines)
            return lines + (if (lines.isEmpty() || description.isEmpty()) "" else "<hr>") + description
        }

    /**
     * This lore with the stat lines `other` adds or replaces: a write-up's lines and a table's are merged so each
     * label appears once.
     */
    fun mergingStatLines(other: DeityLore): DeityLore {
        val merged = statLines.toMutableList()
        for (line in other.statLines) {
            val index = merged.indexOfFirst { it.label == line.label }
            if (index >= 0) merged[index] = line else merged.add(line)
        }
        return copy(statLines = merged)
    }

    private fun intercessionHtml(): String {
        if (intercession == null) return ""
        val note = intercessionNote?.let { "<p class=\"note\"><em>${HtmlText.escape(it)}</em></p>" }.orEmpty()
        return "<h3>Divine Intercession</h3>" + HtmlText.paragraphs(intercession.introduction) +
            panel(intercession.effects) + note
    }

    private fun panel(lines: List<StatLine>): String {
        if (lines.isEmpty()) return ""
        val rows = lines.joinToString("") {
            "<p><strong>${HtmlText.escape(it.label)}</strong> ${HtmlText.escape(it.text)}</p>"
        }
        return "<section class=\"details\">$rows</section>"
    }

    companion object {
        /**
         * The labels of the setting's stat lines, in the order they are shown. The rules lines (domains, divine
         * font, favored weapon and the like) are on the entry's own page and are left out.
         */
        val shownLabels = listOf(
            "Title", "Areas of Concern", "Edicts", "Anathema", "Religious Symbol", "Sacred Animal", "Sacred Colors",
        )
    }
}
