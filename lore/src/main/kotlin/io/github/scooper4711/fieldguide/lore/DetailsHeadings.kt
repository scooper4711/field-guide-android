package io.github.scooper4711.fieldguide.lore

/** Tells the headings of the Details' own sections from those of the rules, by their words. */
internal object DetailsHeadings {
    /**
     * The headings of the Details' sections, as Paizo's books name them; a heading in capitals is one of these or a
     * box of rules.
     */
    private val lore = listOf(
        "you might", "others (probably|might)", "physical description", "society", "(sample )?names", "beliefs",
        "adventurers", "alignments? and religion", "ethnicities", "roleplaying .*", "during (combat|social) encounters",
        "while exploring", "in downtime", ".+ origins", ".+ of the inner sea",
    ).joinToString("|", prefix = "^(", postfix = ")(\\.\\.\\.|\u2026)?$").toRegex(RegexOption.IGNORE_CASE)

    private val rules = Regex("class features|heritages|ancestry feats", RegexOption.IGNORE_CASE)

    fun isLore(heading: String) = lore.containsMatchIn(heading.trim())

    /** True for a heading, at any size, that names a part of the rules ("Elf Heritages", "Class Features"). */
    fun namesRules(heading: String) = rules.containsMatchIn(heading)

    /**
     * A heading over a box of rules: one in capitals ("KEY ATTRIBUTE", "INITIAL PROFICIENCIES") that isn't one of the
     * Details' own, which Starfinder Player Core sets in capitals ("PHYSICAL DESCRIPTION").
     */
    fun isRulesBox(heading: String) = isUppercase(heading) && heading.any { it.isLetter() } && !isLore(heading)

    /** A line all in capitals, as a box of rules sets its entries ("SIZE: TINY"); prose never is. */
    fun isCapitals(text: String) = isUppercase(text) && text.count { it.isLetter() } > 1

    /** A heading's text, a heading in capitals in title case. */
    fun shown(heading: String) = if (isUppercase(heading)) TextRepair.titleCase(heading) else heading

    private fun isUppercase(text: String) = text == text.uppercase()
}
