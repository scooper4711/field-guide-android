package io.github.scooper4711.fieldguide.lore

/**
 * Reads one deity's write-up from the lines after its heading. The lines before the first one in the body text's font
 * are its header: the title, any descriptor, the stat lines and the "Devotee Benefits" heading. The prose follows, up
 * to its first subheading.
 */
internal class WriteupReader(private val lines: List<TextLine>) {
    private val body = BodyFont.of(lines)

    /** For each line, the first one from there on that isn't prose; the number of lines when all are. */
    private val otherThanProse by lazy {
        IntArray(lines.size + 1) { lines.size }.also { next ->
            for (index in lines.indices.reversed()) next[index] = if (isProse(lines[index])) next[index + 1] else index
        }
    }

    /** A stat line being read, which wrapped lines may still continue. */
    private class OpenStatLine(val line: TextLine, val label: String, value: String) {
        val parts = mutableListOf(value)
    }

    fun read(): DeityLore {
        val headerEnd = headerEnd()
        val header = lines.take(headerEnd)
        // Prose set between the title and the stat lines, as Starfinder Player Core has, comes first.
        val descriptor = ParagraphReader(descriptor(header), body.size)
        val prose = ParagraphReader(lines.drop(headerEnd), body.size)
        return DeityLore(
            statLines = statLines(header),
            paragraphs = descriptor.paragraphs() + prose.paragraphs(),
            intercession = IntercessionReader(lines, body.size).read(),
        )
    }

    /**
     * Where the prose starts: the first line in the body font that doesn't continue a stat line and isn't followed by
     * more stat lines.
     */
    private fun headerEnd(): Int {
        var open: TextLine? = null
        var hasStatLines = false
        for ((index, line) in lines.withIndex()) {
            if (StatLineRules.read(line) != null) {
                open = line
                hasStatLines = true
            } else if (!StatLineRules.continues(line, open)) {
                if (isProse(line) && !precedesStatLines(index, isBeforeAll = !hasStatLines)) return index
                open = null
            }
        }
        return lines.size
    }

    /** The header's lines of prose that don't continue a stat line. */
    private fun descriptor(header: List<TextLine>): List<TextLine> {
        var open: TextLine? = null
        return header.filter { line ->
            val isStatLine = StatLineRules.read(line) != null
            val continues = !isStatLine && StatLineRules.continues(line, open)
            if (isStatLine) open = line else if (!continues) open = null
            !isStatLine && !continues && isProse(line)
        }
    }

    /**
     * True when a stat line follows within the next few lines. Before all the stat lines, also when only prose comes
     * before a known one: Starfinder Player Core sets up to 17 lines above them. Anything else in between, such as
     * another deity's name, starts something new, whose stat lines aren't this deity's.
     */
    internal fun precedesStatLines(index: Int, isBeforeAll: Boolean): Boolean {
        val following = lines.subList(index + 1, minOf(index + 1 + NEXT_LINES, lines.size))
        if (following.any { StatLineRules.read(it) != null }) return true
        val next = if (isBeforeAll) lines.getOrNull(otherThanProse[index + 1]) else null
        return next != null && !StatLineRules.read(next)?.label.isNullOrEmpty()
    }

    /** The header's title (its first line, when that is neither a stat line nor prose) and stat lines. */
    private fun statLines(header: List<TextLine>): List<StatLine> {
        val read = mutableListOf<OpenStatLine>()
        var open: OpenStatLine? = null
        for (line in header) {
            val stat = StatLineRules.read(line)
            if (stat != null) {
                open = OpenStatLine(line, stat.label, stat.text).also { read += it }
            } else if (StatLineRules.continues(line, open?.line)) {
                open?.parts?.add(line.text)
            } else {
                open = null
            }
        }
        val known = read.filter { it.label.isNotEmpty() }.map { StatLine(it.label, TextRepair.join(it.parts)) }
        return listOfNotNull(header.firstOrNull()?.let(::title)) + known
    }

    /** The title a header's first line gives: in title case when set in capitals, else with its case repaired. */
    private fun title(line: TextLine): StatLine? {
        if (StatLineRules.read(line) != null) return null
        val isCapitals = line.text == line.text.uppercase()
        if (!isCapitals && (line.startsBold || isProse(line))) return null
        return StatLine("Title", if (isCapitals) TextRepair.titleCase(line.text) else TextRepair.heading(line.text))
    }

    /**
     * True for a line of prose: in the body font and size, not starting with a label, and not the "Devotee Benefits"
     * heading set in the body font's small caps.
     */
    internal fun isProse(line: TextLine) = line.family == body.family && !line.startsBold &&
        line.size <= body.size * BODY_SIZES && TextRepair.matchKey(line.text) != "devoteebenefits"

    private companion object {
        const val NEXT_LINES = 4
        const val BODY_SIZES = 1.05
    }
}
