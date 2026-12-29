package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a creature's Lore tab and a Details tab show, and the books named under them. */
class ShownLoreTest {
    @Test
    fun aVariantsKeysNameTheStatBlockItsBookPrints() {
        assertEquals(
            listOf("horneddragonadultspellcaster", "adulthorneddragon", "horneddragon"),
            CreatureLore.keys("Horned Dragon (Adult, Spellcaster)"),
        )
        assertEquals(listOf("goblinwarrior"), CreatureLore.keys("Goblin Warrior"))
        assertEquals(listOf("goblinraider"), CreatureLore.keys("Goblin (Raider"))
    }

    @Test
    fun showsTheCreaturesParagraphsThenItsFamilys() {
        val lore = CreatureLore(listOf("Fights <loudly>."), "Goblin", listOf("Small & loud."))
        assertEquals(
            "<section class=\"description\"><p>Fights &lt;loudly&gt;.</p><hr><h3>Goblin</h3>" +
                "<p>Small &amp; loud.</p></section>",
            lore.html,
        )
        assertEquals(
            "<section class=\"description\"><p>Alone.</p></section>",
            CreatureLore(listOf("Alone.")).html,
        )
        assertEquals(
            "<section class=\"description\"><p>Kin.</p></section>",
            CreatureLore(familyParagraphs = listOf("Kin.")).html,
        )
        assertTrue(CreatureLore().isEmpty)
        assertFalse(lore.isEmpty)
    }

    @Test
    fun showsDetailsWithTheirHeadingsLabelsAndLists() {
        fun item(text: String) = DetailsSection.Paragraph(text, isBullet = true)
        val lore = DetailsLore(
            listOf(
                DetailsSection(paragraphs = listOf(DetailsSection.Paragraph("Short & stout."))),
                DetailsSection("Left <out>"),
                DetailsSection(
                    "Society",
                    listOf(item("Sing"), item("Dance"), DetailsSection.Paragraph("fire", label = "Popular Edicts")),
                ),
                DetailsSection("You Might...", listOf(item("Bake"))),
            ),
        )
        assertEquals(
            "<p>Short &amp; stout.</p><h2>Society</h2><ul><li>Sing</li><li>Dance</li></ul>" +
                "<p><strong>Popular Edicts</strong> fire</p><h2>You Might...</h2><ul><li>Bake</li></ul>",
            lore.html,
        )
        assertFalse(lore.isEmpty)
        assertTrue(DetailsLore(listOf(DetailsSection("Heading"))).isEmpty)
    }

    @Test
    fun endsWithEachBookOnce() {
        val lore = CreatureLore(listOf("Prose."))
        val footers = mapOf(
            emptyList<String>() to "",
            listOf("Gods & Temples") to "<footer class=\"source\">From Gods &amp; Temples</footer>",
            listOf("A", "B", "A") to "<footer class=\"source\">From A and B</footer>",
            listOf("A", "B", "C") to "<footer class=\"source\">From A, B, and C</footer>",
        )
        for ((books, footer) in footers) assertEquals(lore.html + footer, SourcedLore(lore, books).html)
    }
}
