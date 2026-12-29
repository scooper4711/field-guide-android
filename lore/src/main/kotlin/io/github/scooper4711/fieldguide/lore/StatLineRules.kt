package io.github.scooper4711.fieldguide.lore

import kotlin.math.abs

/** Tells the stat lines of a deity's write-up: a bold label, then the value, whose wrapped lines are indented. */
internal object StatLineRules {
    /** How far right of its stat line a wrapped line starts. */
    private const val INDENT = 3.0
    private const val SIZES = 1.0

    /** The stat labels a write-up uses, as printed. */
    private val labels = listOf(
        "Areas of Concern", "Edicts", "Anathema", "Religious Symbol", "Sacred Animal", "Sacred Colors",
        "Divine Attribute", "Cleric Spells", "Divine Font", "Divine Sanctification", "Divine Skill", "Domains",
        "Alternate Domains", "Favored Weapon",
    ).associateWith { it } + mapOf("Sacred Animals" to "Sacred Animal", "Sacred Color" to "Sacred Colors")

    /**
     * The label and value of a stat line ("Edicts" and what they ask), or null for another line. A bold label that
     * isn't a known stat (such as the first edition's "Alignment") still makes a stat line, with an empty label.
     */
    fun read(line: TextLine): StatLine? {
        val index = line.runs.indexOfFirst { it.text.isNotBlank() }
        val first = line.runs.getOrNull(index)?.takeIf { it.isBold && line.runs.size > 1 } ?: return null
        val value = line.runs.drop(index + 1).joinToString("") { it.text }
        return StatLine(labels[first.text.trim()].orEmpty(), value.trim())
    }

    /**
     * True for the wrapped continuation of `statLine`: no label, indented from it, in its value's font or that font's
     * italic, which spells are set in.
     */
    fun continues(line: TextLine, statLine: TextLine?): Boolean {
        if (statLine == null || line.startsBold || line.box.left <= statLine.box.left + INDENT) return false
        val value = statLine.runs.lastOrNull { !it.isBold && it.text.isNotBlank() }
        return abs(line.size - statLine.size) < SIZES && (value == null || line.family == value.family)
    }
}
