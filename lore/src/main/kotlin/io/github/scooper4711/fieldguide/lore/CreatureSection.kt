package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs
import kotlin.math.max

/**
 * Reads one creature's lore from the lines before its stat block. Headings are told apart by their lines' heights
 * rather than their fonts' sizes: some books' display fonts read back at the body text's size.
 *
 * The limits are Field Guide's: never tune them to what another PDF library measures.
 */
internal class CreatureSection(
    private val lines: List<TextLine>,
    private val bodySize: Double,
    statHeadings: List<StatHeading>,
) {
    /** Where a creature's prose starts: its heading, and whether the heading names it. */
    data class Start(val index: Int, val isNamed: Boolean)

    private val statIndices = statHeadings.map { it.index }.toSet()

    /**
     * The paragraphs read so far, by their heading: what many creatures share is one text and not a copy for each. A
     * creature's own end at the first stat block after its heading, and a family's at the next heading.
     */
    private val ownParagraphs = mutableMapOf<Int, List<String>>()
    private val familyParagraphs = mutableMapOf<Int, List<String>>()

    /** The font families the stat blocks' headings are set in. */
    private val statFamilies = statIndices.map { lines[it].family }.toSet()

    /** The height of a line of body text. */
    val bodyHeight = lines.filter(::isBodySize).map { it.box.height }.sorted()
        .let { heights -> heights.getOrNull(heights.size / 2) } ?: bodySize

    /**
     * The creature's paragraphs, from its heading at `start` to its stat block at `end`, and its family's introduction
     * when its heading is a creature's (`creatureHeight` tall) rather than a family's.
     */
    fun lore(start: Int, end: Int, creatureHeight: Double): CreatureLore {
        ReadingStopped.look()
        val own = CreatureLore(ownParagraphs.getOrPut(start) { paragraphs(start, end) })
        val family = familyHeading(start, creatureHeight) ?: return own
        val introduction = familyParagraphs.getOrPut(family) {
            val close = (family + 1 until lines.size).firstOrNull { isHeading(lines[it]) } ?: start
            paragraphs(family, max(close, family + 1))
        }
        return own.copy(family = headingText(lines[family]), familyParagraphs = introduction)
    }

    /**
     * The heading naming the creature closest above its stat block ("Cassisian (Archive Angel)" names the cassisian);
     * failing that, the nearest heading between `earliest` and the stat block, for a creature whose heading names it
     * differently or names its kind ("Adamantine Dragon" for the young adamantine dragon). A creature without a
     * heading of its own, such as an adult dragon after the young one, shares the one above.
     */
    fun start(stat: StatHeading, earliest: Int): Start? {
        if (earliest >= stat.index) return null
        val key = TextRepair.matchKey(stat.name)
        val candidates = (earliest until stat.index).filter(::isProseHeading)
        candidates.lastOrNull { headingKey(lines[it].text) == key }?.let { return Start(it, isNamed = true) }
        val nearest = candidates.lastOrNull()
            ?: (earliest - 1 downTo max(0, earliest - SHARED_HEADING_LINES)).firstOrNull(::isProseHeading)
        return nearest?.let { Start(it, isNamed = false) }
    }

    /**
     * The nearest heading above `start` taller than a creature's, but not as tall as a chapter's: its family's. A
     * creature whose own heading is that tall stands alone or opens its family. Looks back a few pages at most.
     */
    fun familyHeading(start: Int, creatureHeight: Double): Int? {
        val family = creatureHeight + FAMILY_STEP..creatureHeight * FAMILY_LIMIT
        // A book with no headings naming creatures has no creature height to compare with.
        if (family.isEmpty() || rounded(lines[start].box.height) >= family.start) return null
        return (start - 1 downTo max(0, start - FAMILY_LINES))
            .firstOrNull { isHeading(lines[it]) && rounded(lines[it].box.height) in family }
    }

    /**
     * The paragraphs after the heading at `start`, up to `end`, a stat block's heading or a line opening with a bold
     * label ("Perception +12"): prose never does, so a stat block the page's order put here ends it, and so does a
     * sidebar's heading.
     */
    private fun paragraphs(start: Int, end: Int): List<String> {
        val prose = (start + 1 until end).takeWhile { it !in statIndices && !isLabel(lines[it]) }
            .map { lines[it] }.filter(::isBodySize)
        return ParagraphReader(prose, bodySize).paragraphs()
    }

    /**
     * True for a line opening with a bold label, or for a sidebar's heading, set in the stat blocks' font family. An
     * adventure sets the headings in its prose, such as "Campaign Role", in a bold font of another family.
     */
    private fun isLabel(line: TextLine) =
        line.startsBold && (!isHeading(line) || statFamilies.isEmpty() || line.family in statFamilies)

    private fun isProseHeading(index: Int) = isHeading(lines[index]) && index !in statIndices

    /** True for a heading: a short line much taller than the body text's. */
    private fun isHeading(line: TextLine) = line.box.height >= bodyHeight * HEADING &&
        line.text.characterCount() <= HEADING_LETTERS && line.text.any { it.isLetter() }

    private fun isBodySize(line: TextLine) = abs(line.size - bodySize) < BODY_SIZES

    companion object {
        private const val HEADING = 1.35
        private const val HEADING_LETTERS = 60
        private const val BODY_SIZES = 0.6

        /** How much taller than a creature's heading its family's is: from this many points to this many times. */
        private const val FAMILY_STEP = 0.75
        private const val FAMILY_LIMIT = 1.4

        /** How many lines back a shared heading and a family's are looked for. */
        private const val SHARED_HEADING_LINES = 400
        private const val FAMILY_LINES = 1_000

        /** The height of creatures' headings: the one most headings naming creatures share, the lower of two. */
        fun creatureHeight(headingHeights: List<Double>): Double =
            headingHeights.groupingBy(::rounded).eachCount().entries.sortedBy { it.key }
                .maxByOrNull { it.value }?.key ?: 0.0

        /** A heading's match key without a parenthetical at its end, such as "(Archive Angel)". */
        fun headingKey(text: String): String {
            val heading = text.trimEnd()
            val open = if (heading.endsWith(")")) heading.indexOf('(', heading.dropLast(1).lastIndexOf(')') + 1) else -1
            return TextRepair.matchKey(if (open >= 0) heading.take(open) else heading)
        }

        /** A heading's text, its case repaired when it is set in capitals or a display font. */
        private fun headingText(line: TextLine): String =
            if (line.text == line.text.uppercase()) TextRepair.titleCase(line.text) else TextRepair.heading(line.text)

        /** A height to the nearest half point, so headings set alike compare equal. */
        private fun rounded(height: Double) = halfUp(height * 2) / 2
    }
}
