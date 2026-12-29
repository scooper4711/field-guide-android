package io.github.scooper4711.fieldguide.lore

/**
 * Reads creatures' lore from a bestiary such as Monster Core or Alien Core, or an adventure's bestiary. Each
 * creature's stat block opens with its name in capitals and its level ("AAPOPH GRANITESCALE CREATURE 6"); the
 * paragraphs about it come before that, under its name as a heading. A creature in a family has a smaller heading than
 * the family's, whose heading and introduction come earlier ("Serpentfolk", then the history of the serpentfolk).
 */
object CreatureWriteups {
    private const val SIDE_MARGIN = 0.1
    private const val FOOT = 32.0
    private const val HEAD = 0.05

    /**
     * The lore of each creature found in a book, by the match key of its name (`TextRepair.matchKey`): the books a
     * creature's lore may come from (a bestiary and its remaster) are matched by name.
     */
    fun inPages(pages: List<TextPage>): Map<String, CreatureLore> = inLines(pages.flatMap(::contentLines))

    /** The lore of each creature found in `lines`, a book's lines in reading order. */
    internal fun inLines(lines: List<TextLine>): Map<String, CreatureLore> {
        val headings = StatHeading.all(lines)
        val section = CreatureSection(lines, BodyFont.of(lines).size, headings)
        val starts = headings.mapIndexed { offset, heading ->
            section.start(heading, earliest = if (offset > 0) headings[offset - 1].index + 1 else 0)
        }
        val named = starts.filterNotNull().filter { it.isNamed }
        val creatureHeight = CreatureSection.creatureHeight(named.map { lines[it.index].box.height })
        return firstNamed(headings.zip(starts)) { stat, start -> section.lore(start.index, stat.index, creatureHeight) }
    }

    /**
     * The lore `read` finds for each stat block, by the creature's key. A creature printed twice (as the introduction's
     * example, say) takes the stat block under its own heading.
     */
    private fun firstNamed(
        blocks: List<Pair<StatHeading, CreatureSection.Start?>>,
        read: (StatHeading, CreatureSection.Start) -> CreatureLore,
    ): Map<String, CreatureLore> {
        val writeups = LinkedHashMap<String, CreatureLore>()
        val settled = mutableSetOf<String>()
        for ((stat, start) in blocks) {
            val key = TextRepair.matchKey(stat.name)
            if (start == null || key in settled || key in writeups && !start.isNamed) continue
            val lore = read(stat, start)
            if (lore.isEmpty) continue
            writeups[key] = lore
            if (start.isNamed) settled.add(key)
        }
        return writeups
    }

    /**
     * The page's lines without its margins (the page number, the running header and the chapter tabs), in reading
     * order.
     */
    internal fun contentLines(page: TextPage): List<TextLine> {
        val frame = page.frame
        val margin = frame.width * SIDE_MARGIN
        val across = frame.left + margin..<frame.right - margin
        val upward = frame.bottom + FOOT..<frame.top - frame.height * HEAD
        val lines = page.lines.filter { it.box.middleX in across && it.box.middleY in upward }
        return ColumnOrder.lines(lines, frame.width)
    }
}
