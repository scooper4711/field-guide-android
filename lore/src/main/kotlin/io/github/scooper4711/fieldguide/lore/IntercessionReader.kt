package io.github.scooper4711.fieldguide.lore

/**
 * Reads a deity's divine intercession from its section: in Divine Mysteries, the lines under its "Divine
 * Intercession" subheading; in the Gods & Magic Web Supplement, the whole entry, whose introduction opens it. Each
 * boon or curse starts with its bold label ("Minor Boon:") and runs to the next, or to the next subheading.
 */
internal class IntercessionReader(private val lines: List<TextLine>, private val bodySize: Double) {
    private class Effect(val label: String, val parts: MutableList<String>)

    fun read(): Intercession? {
        val start = lines.indexOfFirst { TextRepair.matchKey(it.text) == "divineintercession" } + 1
        val first = (start until lines.size).firstOrNull { label(lines[it]) != null } ?: return null
        val introduction = ParagraphReader(lines.subList(start, first), bodySize).paragraphs()
        return Intercession(introduction, effects(lines.drop(first)))
    }

    private fun effects(lines: List<TextLine>): List<StatLine> {
        val effects = mutableListOf<Effect>()
        for (line in lines) {
            val label = label(line)
            when {
                label != null -> effects.add(Effect(label.label, mutableListOf(label.text)))
                ParagraphReader.isSubheading(line, bodySize) -> break
                else -> effects.lastOrNull()?.parts?.add(ParagraphReader.text(line, bodySize))
            }
        }
        return effects.map { StatLine(it.label, TextRepair.join(it.parts)) }
    }

    companion object {
        private val labels =
            listOf("Minor Boon", "Moderate Boon", "Major Boon", "Minor Curse", "Moderate Curse", "Major Curse")

        /**
         * The boon's or curse's label and the text after it, when the line starts one. Divine Mysteries sets the
         * labels in bold; the Gods & Magic Web Supplement's read back in the body font, so the colon marks them.
         */
        fun label(line: TextLine): StatLine? =
            labels.firstOrNull { line.text.startsWith("$it:") }
                ?.let { StatLine(it, line.text.drop(it.length + 1).trim()) }
    }
}
