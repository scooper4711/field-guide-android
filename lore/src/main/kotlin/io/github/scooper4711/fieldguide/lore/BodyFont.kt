package io.github.scooper4711.fieldguide.lore

/** The font family and size a book's or a section's text is set in. */
internal data class BodyFont(val family: String, val size: Double) {
    companion object {
        private const val USUAL_SIZE = 9.0

        /**
         * The family and size most of the letters are set in, bold ones not counted: roman and italic letters are
         * one text. Of two with as many letters, the one that comes first: Field Guide leaves that to chance.
         */
        fun of(lines: List<TextLine>): BodyFont {
            val counts = LinkedHashMap<BodyFont, Int>()
            for (run in lines.flatMap { it.runs }.filter { !it.isBold }) {
                val face = BodyFont(run.family, run.size)
                counts[face] = (counts[face] ?: 0) + run.text.characterCount()
            }
            return counts.entries.maxByOrNull { it.value }?.key ?: BodyFont("", USUAL_SIZE)
        }
    }
}
