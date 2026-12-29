package io.github.scooper4711.fieldguide.lore

/**
 * What a creature's Lore tab shows, read from the user's bestiary: the paragraphs about the creature, then those
 * introducing its family, as the books print them before its stat block.
 *
 * @property family the family's name as its heading prints it, such as "Serpentfolk"; empty for a creature without one
 */
data class CreatureLore(
    val paragraphs: List<String> = emptyList(),
    val family: String = "",
    val familyParagraphs: List<String> = emptyList(),
) : ShownLore {
    val isEmpty get() = paragraphs.isEmpty() && familyParagraphs.isEmpty()

    /** The lore as the Lore tab's HTML: the creature's paragraphs, then its family's under the family's name. */
    override val html: String
        get() {
            val own = HtmlText.paragraphs(paragraphs)
            val kin = familyHtml()
            val rule = if (own.isEmpty() || kin.isEmpty()) "" else "<hr>"
            return "<section class=\"description\">$own$rule$kin</section>"
        }

    private fun familyHtml(): String {
        if (familyParagraphs.isEmpty()) return ""
        val heading = if (family.isEmpty()) "" else "<h3>${HtmlText.escape(family)}</h3>"
        return heading + HtmlText.paragraphs(familyParagraphs)
    }

    companion object {
        /**
         * The match keys a book may print `name` under, best first: the name itself, then for a variant such as
         * "Adamantine Dragon (Adult, Spellcaster)" the stat block's own "Adult Adamantine Dragon", then the base name.
         */
        fun keys(name: String): List<String> {
            val open = name.lastIndexOf('(')
            if (open < 0 || !name.endsWith(")")) return listOf(TextRepair.matchKey(name))
            val base = name.take(open).trim()
            val qualifiers = name.substring(open + 1, name.length - 1).split(",").map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals("Spellcaster", ignoreCase = true) }
            return listOf(name, (qualifiers + base).joinToString(" "), base).map(TextRepair::matchKey).distinct()
        }
    }
}
