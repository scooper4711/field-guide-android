package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeityLoreTest {
    private val weapon = StatLine("Favored Weapon", "crossbow")

    @Test
    fun showsTheSettingsStatLinesInOrderThenTheWriteUp() {
        val lore = DeityLore(
            statLines = listOf(
                StatLine("Edicts", "follow the rule of law"), weapon, StatLine("Title", "Master of the First Vault"),
            ),
            paragraphs = listOf("Abadar keeps the First Vault.", "Taxes & tithes <both>."),
        )
        assertEquals(
            "<section class=\"details\"><p><strong>Title</strong> Master of the First Vault</p>" +
                "<p><strong>Edicts</strong> follow the rule of law</p></section><hr>" +
                "<section class=\"description\"><p>Abadar keeps the First Vault.</p>" +
                "<p>Taxes &amp; tithes &lt;both&gt;.</p></section>",
            lore.html,
        )
    }

    @Test
    fun showsTheDivineIntercessionLastWithItsNote() {
        val lore = DeityLore(
            intercession = Intercession(listOf("Gifts of riches."), listOf(StatLine("Minor Boon", "Luck."))),
            intercessionNote = "From an older book.",
        )
        assertEquals(
            "<section class=\"description\"><h3>Divine Intercession</h3><p>Gifts of riches.</p>" +
                "<section class=\"details\"><p><strong>Minor Boon</strong> Luck.</p></section>" +
                "<p class=\"note\"><em>From an older book.</em></p></section>",
            lore.html,
        )
        assertFalse(lore.isEmpty)
        assertFalse("note" in lore.copy(intercessionNote = null).html)
    }

    @Test
    fun leavesOutAnEmptyPanelAndAnEmptyWriteUp() {
        assertEquals(
            "<section class=\"description\"><p>Prose.</p></section>",
            DeityLore(listOf(weapon), listOf("Prose.")).html,
        )
        assertEquals(
            "<section class=\"details\"><p><strong>Title</strong> T</p></section>",
            DeityLore(listOf(StatLine("Title", "T"))).html,
        )
    }

    @Test
    fun isEmptyWithoutStatLinesOrProse() {
        assertTrue(DeityLore().isEmpty)
        assertFalse(DeityLore(paragraphs = listOf("Prose.")).isEmpty)
        assertFalse(DeityLore(listOf(StatLine("Edicts", "x"))).isEmpty)
    }

    @Test
    fun mergesAnotherSourcesStatLinesLabelByLabel() {
        val writeup = DeityLore(listOf(StatLine("Edicts", "old"), StatLine("Title", "T")), listOf("Prose."))
        val table = DeityLore(listOf(StatLine("Edicts", "new"), StatLine("Anathema", "none")))
        val merged = writeup.mergingStatLines(table)
        assertEquals(
            listOf(StatLine("Edicts", "new"), StatLine("Title", "T"), StatLine("Anathema", "none")),
            merged.statLines,
        )
        assertEquals(listOf("Prose."), merged.paragraphs)
    }
}
