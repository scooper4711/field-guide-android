package io.github.scooper4711.fieldguide.lore

/**
 * Splits a section's lines into paragraphs: a bullet starts an item, a line opening in bold starts a labeled paragraph,
 * and `ParagraphReader` splits the rest where paragraphs end.
 */
internal class DetailsParagraphs(private val lines: List<TextLine>, private val bodySize: Double) {
    private class Chunk(val label: String = "", val isBullet: Boolean = false) {
        val lines = mutableListOf<TextLine>()
    }

    fun read(): List<DetailsSection.Paragraph> = chunks().flatMap(::paragraphs)

    private fun paragraphs(chunk: Chunk): List<DetailsSection.Paragraph> {
        val texts = if (chunk.isBullet) listOf(TextRepair.join(chunk.lines.map { it.text }))
        else ParagraphReader(chunk.lines, bodySize).paragraphs()
        return texts.mapIndexed { index, text ->
            DetailsSection.Paragraph(text, if (index == 0) chunk.label else "", chunk.isBullet)
        }.filter { it.text.isNotEmpty() }
    }

    private fun chunks(): List<Chunk> {
        val chunks = mutableListOf<Chunk>()
        for (line in lines) {
            val label = label(line)
            val rest = when {
                line.text.startsWith(BULLET) -> {
                    chunks += Chunk(isBullet = true)
                    withoutBullet(line)
                }
                label.isNotEmpty() -> {
                    chunks += Chunk(label)
                    line.copy(runs = line.runs.drop(boldRuns(line).size))
                }
                else -> line
            }
            if (chunks.isEmpty()) chunks += Chunk()
            if (rest.text.isNotEmpty()) chunks.last().lines += rest
        }
        return chunks
    }

    private fun withoutBullet(line: TextLine): TextLine {
        val text = line.text.removePrefix(BULLET).trim()
        return line.copy(runs = listOf(TextRun(text, line.runs.first().font, line.size)))
    }

    /** The bold label a line opens with ("Popular Edicts", "Sample Names:"), without its colon; empty without one. */
    private fun label(line: TextLine): String =
        if (line.startsBold) boldRuns(line).joinToString("") { it.text }.trim().trim(':') else ""

    private fun boldRuns(line: TextLine) = line.runs.takeWhile { it.isBold || it.text.isBlank() }

    private companion object {
        const val BULLET = "\u2022"
    }
}
