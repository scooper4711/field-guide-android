package io.github.scooper4711.fieldguide.lore

/** A creature's stat block heading: the name it prints, and which of the book's lines it is. */
internal data class StatHeading(val index: Int, val name: String) {
    companion object {
        /** A level's end of a heading: "CREATURE 6", "NPC –1". */
        private val level = Regex("(?<![\\p{L}\\p{N}_])(CREATURE|NPC)[\\s\\p{Z}]+[\u2013\u2014-]?\\d+$")

        /** The book's stat block headings. The level may be set on the line after the name. */
        fun all(lines: List<TextLine>): List<StatHeading> =
            lines.indices.mapNotNull { index -> name(index, lines)?.let { StatHeading(index, it) } }

        /** The name a stat block heading prints at `index`, or null when the line isn't one. */
        fun name(index: Int, lines: List<TextLine>): String? {
            val text = lines[index].text
            val match = level.find(text) ?: return null
            val name = text.take(match.range.first).trim()
            if (name.isNotEmpty()) return name.takeIf(::isCapitals)
            return lines.getOrNull(index - 1)?.text?.takeIf { isCapitals(it) && it.any(Char::isLetter) }
        }

        private fun isCapitals(text: String) = text == text.uppercase()
    }
}
