package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.DetailsSection.Paragraph
import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DetailsWriteupsTest {
    private val filler = (0..5).map { row ->
        text("Plain words set the height that headings are measured by.", 80, 200 - row * 12)
    }

    /**
     * Player Core's ancestry: a title, an introduction, a box of rules in capitals, sections with bullets (each bullet
     * a point below its text) and labels, then its heritages.
     */
    private val elf = listOf(
        bold("ELF", 80, 700, size = 26),
        text("Elves arrive early and leave late.", 80, 670),
        bold("KEY ATTRIBUTE", 80, 640, size = 13),
        text("Patience", 80, 624),
        bold("You might...", 80, 600, size = 13),
        text("\u2022", 80, 583),
        text("Water the lamps and light the", 90, 584),
        text("ferns.", 90, 572),
        text("\u2022", 80, 559),
        text("Apologize to a door.", 90, 560),
        bold("Beliefs", 80, 536, size = 13),
        text("Every ladder has a top rung.", 80, 520),
        stat("Popular Edicts", "return the ladder", 80, 508),
        text("SIZE: LADDER", 80, 496),
        bold("Elf Heritages", 80, 480, size = 17),
        bold("Attic Elf", 80, 456, size = 13),
        text("You know where the ladder is.", 80, 440),
    )

    /** A class with its description set large, ending in a short line, before its roleplaying sections. */
    private val fighter = listOf(
        bold("FIGHTER", 80, 700, size = 26),
        text("Some doors open when asked, and some need asking twice,", 80, 670, size = 13),
        text("which is your trade.", 80, 654, size = 13),
        bold("During combat encounters...", 80, 620, size = 13),
        text("You ask the second time.", 80, 604),
        bold("Class Features", 80, 570, size = 17),
    )

    /** Starfinder Player Core's ancestry: sections headed in capitals, a tall box of rules before them. */
    private val android = listOf(
        bold("ANDROID", 80, 700, size = 26),
        bold("LOW-LIGHT VISION", 80, 670, size = 17),
        text("Lamps are a courtesy to others.", 80, 654),
        bold("PHYSICAL DESCRIPTION", 80, 630, size = 13),
        text("No two hum the same note.", 80, 614),
        bold("ANDROID HERITAGES", 80, 580, size = 17),
    )

    /** Howl of the Wild's ancestry: its rules start under a heading no larger than its sections'. */
    private val centaur = listOf(
        bold("CENTAUR", 80, 700, size = 26),
        bold("Society", 80, 670, size = 13),
        text("Stairs are discussed at length.", 80, 654),
        bold("Centaur Heritages", 80, 630, size = 13),
        text("Pick a staircase.", 80, 614),
    )

    private fun writeup(name: String, vararg pages: List<TextLine>) =
        DetailsWriteups(listOf(name)).inPages(pages.map { page(*(it + filler).toTypedArray()) })[name]

    private fun headings(lore: DetailsLore?) = lore?.sections?.map { it.heading }

    @Test
    fun readsAnAncestrysSectionsUpToItsHeritages() {
        assertEquals(
            DetailsLore(
                listOf(
                    DetailsSection(paragraphs = listOf(Paragraph("Elves arrive early and leave late."))),
                    DetailsSection(
                        "You might...",
                        listOf(
                            Paragraph("Water the lamps and light the ferns.", isBullet = true),
                            Paragraph("Apologize to a door.", isBullet = true),
                        ),
                    ),
                    DetailsSection(
                        "Beliefs",
                        listOf(
                            Paragraph("Every ladder has a top rung."),
                            Paragraph("return the ladder", label = "Popular Edicts"),
                        ),
                    ),
                ),
            ),
            writeup("Elf", elf, fighter, android, centaur),
        )
    }

    @Test
    fun readsAClassesRoleplayingPastItsDescription() {
        val fighter = writeup("Fighter", elf, fighter, android, centaur)
        assertEquals(listOf("During combat encounters..."), headings(fighter))
    }

    @Test
    fun readsSectionsHeadedInCapitalsAndSkipsTallBoxesOfRules() {
        val section = DetailsSection("Physical Description", listOf(Paragraph("No two hum the same note.")))
        assertEquals(DetailsLore(listOf(section)), writeup("Android", elf, fighter, android, centaur))
    }

    @Test
    fun stopsAtHeritagesSetAsASection() {
        assertEquals(listOf("Society"), headings(writeup("Centaur", elf, fighter, android, centaur)))
    }

    @Test
    fun findsNothingForAnEntryTheBookDoesntIntroduce() {
        assertEquals(null, writeup("Goblin", elf, fighter, android, centaur))
        assertTrue(DetailsWriteups(listOf("Elf")).inPages(emptyList()).isEmpty())
        assertEquals(
            null,
            writeup("Elf", listOf(bold("ELF", 80, 700, size = 26), bold("Elf Heritages", 80, 660, size = 17))),
        )
    }

    @Test
    fun takesTheTitleWithMostOfTheDetailsOwnSections() {
        val creature = listOf(bold("Elf", 80, 700, size = 30), text("An elf with a stat block.", 80, 670))
        assertEquals(headings(writeup("Elf", elf)), headings(writeup("Elf", creature, elf)))
    }

    @Test
    fun ofTwoTitlesAlikeTheTallerWins() {
        fun title(size: Int, prose: String) =
            listOf(bold("Elf", 80, 700, size), text(prose, 80, 660), bold("Elf Heritages", 80, 640, size = 13))
        val best = writeup("Elf", title(20, "The short one."), title(26, "The tall one."), title(20, "The last one."))
        assertEquals(listOf(Paragraph("The tall one.")), best?.sections?.first()?.paragraphs)
    }

    @Test
    fun aBookOfOneAncestryTitlesItAsASection() {
        val lines = listOf(
            bold("Jotunborn", 80, 700, size = 14),
            text("Tall, and tired of hearing it.", 80, 680),
            bold("Names", 80, 650, size = 12),
            text("Long ones.", 80, 634),
            bold("Rarity", 80, 610, size = 12),
            text("Uncommon.", 80, 594),
        )
        assertEquals(listOf("", "Names"), headings(writeup("Jotunborn", lines)))
    }

    @Test
    fun endsAtASectionThatIsntTheDetailsOwnOrNamesTheEntry() {
        fun ending(heading: String) = listOf(
            bold("ELF", 80, 700, size = 26),
            bold("Society", 80, 670, size = 14),
            text("They queue.", 80, 654),
            bold(heading, 80, 630, size = 14),
            bold("Names", 80, 600, size = 12),
            text("Short ones.", 80, 584),
        )
        for (heading in listOf("Hit Points", "Elf Weapons")) {
            assertEquals(listOf("Society"), headings(writeup("Elf", ending(heading))), heading)
        }
    }

    @Test
    fun startsAParagraphAtABoldLabelOnly() {
        fun read(vararg lines: TextLine) = DetailsParagraphs(lines.toList(), 9.0).read()
        assertEquals(listOf(Paragraph("Oak", "Sample Names")), read(stat("Sample Names:", "Oak", 80, 500)))
        assertEquals(
            listOf(Paragraph("Oak, Elm", "Names")),
            read(bold("Names", 80, 500), text("Oak, Elm", 80, 488)),
        )
        assertEquals(emptyList(), read(bold("Names", 80, 500), text("\u2022", 80, 488)))
        assertEquals(emptyList(), read(bold(":", 80, 500)))
    }

    @Test
    fun knowsTheDetailsOwnHeadings() {
        val own = listOf(
            "You Might...", "OTHERS PROBABLY\u2026", "Physical Description", "Roleplaying the Fighter",
            "Elves of the Inner Sea", "Alignment and Religion",
        )
        for (heading in own) assertTrue(DetailsHeadings.isLore(heading), heading)
        for (heading in listOf("Hit Points", "Societyless")) assertTrue(!DetailsHeadings.isLore(heading), heading)
    }

    @Test
    fun aHeadingIsShortAndEndsNoSentence() {
        fun society(heading: String): List<String>? {
            val title = bold("ELF", 80, 700, size = 26)
            return headings(writeup("Elf", listOf(title, bold(heading, 80, 670, size = 13), text("Yes.", 80, 654))))
        }
        assertEquals(listOf("Society"), society("Society"))
        for (line in listOf("A society.", "A society,", "A society;", "12", "Society " + "and more ".repeat(5))) {
            assertEquals(listOf(""), society(line), line)
        }
    }
}
