package io.github.scooper4711.fieldguide.lore

/**
 * Reads ancestries' and classes' Details from a book such as Player Core: the name as a chapter-sized heading ("ELF",
 * "FIGHTER"), an introduction, then sections under smaller headings ("Society", "You might...", "During combat
 * encounters..."), up to the next section-sized heading ("Elf Heritages", "Class Features"), where the rules begin.
 * Boxes of rules set under headings in capitals ("KEY ATTRIBUTE", "INITIAL PROFICIENCIES") are left out: the entry's
 * overview shows them.
 *
 * `names` are the ancestries and classes to look for, as the catalog spells them.
 */
class DetailsWriteups(private val names: List<String>) {
    /** The Details of each ancestry or class found in a book, by its name as `names` spells it. */
    fun inPages(pages: List<TextPage>): Map<String, DetailsLore> =
        inLines(pages.flatMap { PageContent.lines(it, SIDE_MARGIN) })

    /** The Details found in `lines`, a book's lines in reading order. */
    internal fun inLines(lines: List<TextLine>): Map<String, DetailsLore> {
        val reader = DetailsSectionReader(lines)
        val writeups = LinkedHashMap<String, DetailsLore>()
        for (name in names) {
            ReadingStopped.look()
            // Of the titles naming it (a book may also have a creature of that name), the one with most sections of the
            // Details' own, then the tallest.
            val best = reader.titles(name).map { Candidate(lines[it].box.height, reader.lore(name, it)) }
                .maxWithOrNull(compareBy({ loreSectionCount(it.lore) }, { it.titleHeight }))
            if (best != null && !best.lore.isEmpty) writeups[name] = best.lore
        }
        return writeups
    }

    private class Candidate(val titleHeight: Double, val lore: DetailsLore)

    private fun loreSectionCount(lore: DetailsLore) = lore.sections.count { DetailsHeadings.isLore(it.heading) }

    private companion object {
        /** Player Core sets its chapter tabs a little further in than the bestiaries do. */
        const val SIDE_MARGIN = 0.12
    }
}
