package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/**
 * Reads one ancestry's or class's Details from a book's lines. Headings are told by their lines' heights, relative to
 * the body text's: a chapter title is at least 1.6 times as tall, a section heading at least 1.47 times, a subheading
 * at least 1.2 times.
 *
 * The limits are Field Guide's: never tune them to what another PDF library measures.
 */
internal class DetailsSectionReader(private val lines: List<TextLine>) {
    private val bodySize = BodyFont.of(lines).size
    private val bodyHeight = CreatureSection(lines, bodySize, emptyList()).bodyHeight

    /** A section as it is read; one over a box of rules is read but dropped. */
    private class Part(val section: DetailsSection, val isRules: Boolean)

    /**
     * The chapter-sized headings naming `name`; failing those, the section-sized ones, as a book that introduces one
     * ancestry sets its title ("Jotunborn" in Battlecry!).
     */
    fun titles(name: String): List<Int> {
        val key = TextRepair.matchKey(name)
        val named = lines.indices.filter { index ->
            isHeading(lines[index], SECTION) && CreatureSection.headingKey(lines[index].text) == key
        }
        return named.filter { ratio(lines[it]) >= TITLE }.ifEmpty { named }
    }

    /** The Details of `name` from the title at `start` to where its rules begin. */
    fun lore(name: String, start: Int): DetailsLore {
        val parts = mutableListOf<Part>()
        var heading = ""
        var isRules = false
        val prose = mutableListOf<TextLine>()
        fun close() {
            parts += Part(DetailsSection(heading, DetailsParagraphs(prose.toList(), bodySize).read()), isRules)
            prose.clear()
        }
        for (line in lines.subList(start + 1, end(name, start))) {
            if (isHeading(line, SUBHEADING)) {
                close()
                heading = DetailsHeadings.shown(line.text)
                isRules = DetailsHeadings.isRulesBox(line.text)
            } else if (abs(line.size - bodySize) < BODY_SIZES && !DetailsHeadings.isCapitals(line.text)) {
                prose += line
            }
        }
        close()
        return DetailsLore(loreSections(parts))
    }

    /**
     * The sections that are lore: not boxes of rules, and none after the last one with a heading the Details use, where
     * a book that sets no section-sized heading before its rules begins them ("Rarity", "Hit Points").
     */
    private fun loreSections(parts: List<Part>): List<DetailsSection> {
        val last = parts.indexOfLast { it.section.heading.isEmpty() || DetailsHeadings.isLore(it.section.heading) }
        return parts.take(last + 1).filter { !it.isRules && it.section.paragraphs.isNotEmpty() }.map { it.section }
    }

    /**
     * Where the rules begin: the first heading, at any size, that names a part of the rules ("Elf Heritages", "Class
     * Features", "Ancestry Feats"), a section-sized heading naming the entry, or a heading about as tall as the entry's
     * own title; failing those, the first section-sized heading that isn't one of the Details' own.
     */
    private fun end(name: String, start: Int): Int {
        val key = TextRepair.matchKey(name)
        val titleHeight = lines[start].box.height * AS_TALL
        val headings = (start + 1 until lines.size).asSequence().filter { isHeading(lines[it], SUBHEADING) }
        val rules = headings.firstOrNull { index ->
            val line = lines[index]
            line.box.height >= titleHeight || DetailsHeadings.namesRules(line.text) ||
                ratio(line) >= SECTION && key in TextRepair.matchKey(line.text)
        }
        return rules ?: headings.firstOrNull { ratio(lines[it]) >= SECTION && !DetailsHeadings.isLore(lines[it].text) }
            ?: lines.size
    }

    private fun ratio(line: TextLine) = if (bodyHeight > 0) line.box.height / bodyHeight else 0.0

    /**
     * True for a line at least `ratio` times as tall as the body text's that may be a heading: short, with letters, and
     * not ending a sentence (the last line of an introduction set large is short too); a heading may trail off ("You
     * might...").
     */
    private fun isHeading(line: TextLine, ratio: Double) = ratio(line) >= ratio &&
        line.text.characterCount() <= HEADING_LETTERS && line.text.any { it.isLetter() } && !endsSentence(line.text)

    private fun endsSentence(text: String) =
        text.endsWith(".") && !text.endsWith("...") || text.endsWith(",") || text.endsWith(";")

    private companion object {
        const val TITLE = 1.6
        const val SECTION = 1.47
        const val SUBHEADING = 1.2

        /** Headings are short; a taller line of a long sentence is an introduction set large. */
        const val HEADING_LETTERS = 40
        const val BODY_SIZES = 0.6

        /** How much of the title's height a heading has that opens the next chapter. */
        const val AS_TALL = 0.9
    }
}
