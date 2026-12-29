package io.github.scooper4711.fieldguide.lore

/**
 * Reads deities' write-ups from a book such as Divine Mysteries: the deity's name as a large heading, its title in
 * capitals, its stat lines ("Edicts", "Anathema"...), then its prose up to the next heading as large.
 *
 * `names` are the deities to look for, as the catalog spells them.
 *
 * The limits are Field Guide's: never tune them to what another PDF library measures.
 */
class DeityWriteups(names: List<String>) {
    private class Heading(val index: Int, val name: String)

    private val keys = names.map { it to TextRepair.matchKey(it) }

    /** The write-up of each deity found in a book, by its name as `names` spells it. */
    fun inPages(pages: List<TextPage>): Map<String, DeityLore> = inLines(pages.flatMap(::contentLines))

    /** The write-ups found in `lines`, a book's lines in reading order. */
    internal fun inLines(lines: List<TextLine>): Map<String, DeityLore> {
        val bodySize = BodyFont.of(lines).size
        val headings = headings(lines, bodySize)
        val writeups = LinkedHashMap<String, DeityLore>()
        for ((offset, heading) in headings.withIndex()) {
            if (heading.name in writeups) continue
            val next = headings.getOrNull(offset + 1)?.index ?: lines.size
            val lore = WriteupReader(section(lines.subList(heading.index, next), bodySize)).read()
            if (!lore.isEmpty) writeups[heading.name] = lore
        }
        return writeups
    }

    /**
     * The headings that name a deity: a major deity's name is set large, a minor one's in smaller capitals, both well
     * above the body text's size; Starfinder Player Core sets its deities' names in capitals only a little larger.
     */
    private fun headings(lines: List<TextLine>, bodySize: Double): List<Heading> =
        lines.mapIndexedNotNull { index, line ->
            val ratio = if (line.text == line.text.uppercase()) CAPITALS else HEADING
            if (line.size >= bodySize * ratio) name(line.text)?.let { Heading(index, it) } else null
        }

    /**
     * The deity a heading names: the name it spells, else the one name it shortens or lengthens ("Nivi" for "Nivi
     * Rhombodazzle", "Chaldira Zuzaristan" for "Chaldira").
     */
    internal fun name(heading: String): String? {
        val key = TextRepair.matchKey(heading)
        if (key.length < NAME_LETTERS) return null
        val same = keys.firstOrNull { (_, other) -> other == key } ?: keys.filter { (_, other) ->
            other.length >= NAME_LETTERS && (other.startsWith(key) || key.startsWith(other))
        }.singleOrNull()
        return same?.first
    }

    /**
     * The lines after the heading that opens `lines`, up to the next deity's (where `lines` ends) or the next heading
     * about as large, such as a chapter's: a major deity's section runs past its own subheadings.
     */
    private fun section(lines: List<TextLine>, bodySize: Double): List<TextLine> {
        val size = lines.first().size
        return lines.drop(1).takeWhile { it.size < size * AS_LARGE || it.size <= bodySize * ABOVE_BODY }
    }

    private companion object {
        const val SIDE_MARGIN = 0.1
        const val CAPITALS = 1.15
        const val HEADING = 1.4
        const val NAME_LETTERS = 4
        const val AS_LARGE = 0.9
        const val ABOVE_BODY = 1.1

        /** How much of the page's width a line has that stands across both columns. */
        const val ACROSS = 0.55

        /**
         * The page's lines in reading order: a line across both columns is a band of its own; between them, the left
         * column is read top to bottom, then the right.
         */
        fun contentLines(page: TextPage): List<TextLine> {
            val width = page.frame.width
            val ordered = mutableListOf<TextLine>()
            val band = mutableListOf<TextLine>()
            fun closeBand() {
                val (left, right) = band.partition { it.box.middleX < width / 2 }
                ordered += left + right
                band.clear()
            }
            for (line in PageContent.linesWithHeader(page, SIDE_MARGIN).sortedByDescending { it.box.top }) {
                if (line.box.width > width * ACROSS) {
                    closeBand()
                    ordered += line
                } else {
                    band += line
                }
            }
            closeBand()
            return ordered
        }
    }
}
