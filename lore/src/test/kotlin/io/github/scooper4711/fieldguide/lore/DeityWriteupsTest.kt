package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeityWriteupsTest {
    /** A major deity's write-up as Divine Mysteries sets it, then two minor deities' in smaller capitals. */
    private val pages = listOf(
        page(
            bold("Abadar", 80, 700, size = 34),
            bold("MASTER OF THE FIRST VAULT", 80, 660, size = 12),
            stat("Areas of Concern", "ladders, lamps, spare keys", 80, 648),
            stat("Edicts", "return what you borrow, and oil the hinges", 80, 636),
            text("before anyone asks", 89, 624),
            stat("Sacred Color", "brass, blue", 80, 612),
            text("Devotee Benefits", 80, 590, size = 14),
            stat("Divine Font", "harm or heal", 80, 576),
            text("The keeper counts the keys at dusk and again", 80, 550),
            text("at dawn.", 80, 538),
            text("Nobody has seen the two counts agree, which is", 89, 526),
            text("held to be the point.", 80, 514),
            text("12", 300, 20, size = 10),
            text("THE CHURCH", 80, 490, size = 14),
            text("The church is mostly cupboards.", 80, 476),
            text("DIVINE INTERCESSION", 80, 440, size = 14),
            text("Help arrives with a receipt.", 80, 426),
            stat("Minor Boon:", "A lost key turns up", 89, 414),
            text("in the other coat.", 80, 402),
            text("Major Curse: Every drawer sticks.", 89, 390),
            text("THE NEXT SECTION", 80, 360, size = 14),
            text("Not part of it.", 80, 346),
        ),
        page(
            bold("CHAVAZVUG", 80, 700, size = 14),
            text("Nobody invites the second one.", 80, 686),
            text("The followers bring their own chairs, and leave", 89, 674),
            text("them behind.", 80, 662),
            bold("CHAPTER 5", 575, 500, size = 8),
            bold("YAMASOTH", 80, 640, size = 14),
            text("The third one brings soup.", 80, 626),
        ),
    )
    private val writeups = DeityWriteups(listOf("Abadar", "Chavazvug", "Yamasoth")).inPages(pages)

    private fun saints(vararg lines: TextLine) =
        DeityWriteups(listOf("Saints")).inPages(listOf(page(bold("SAINTS", 80, 700, size = 14), *lines)))["Saints"]

    @Test
    fun readsAMajorDeitysStatLinesAndIntroduction() {
        assertEquals(
            DeityLore(
                statLines = listOf(
                    StatLine("Title", "Master of the First Vault"),
                    StatLine("Areas of Concern", "ladders, lamps, spare keys"),
                    StatLine("Edicts", "return what you borrow, and oil the hinges before anyone asks"),
                    StatLine("Sacred Colors", "brass, blue"),
                    StatLine("Divine Font", "harm or heal"),
                ),
                paragraphs = listOf(
                    "The keeper counts the keys at dusk and again at dawn.",
                    "Nobody has seen the two counts agree, which is held to be the point.",
                ),
                intercession = Intercession(
                    listOf("Help arrives with a receipt."),
                    listOf(
                        StatLine("Minor Boon", "A lost key turns up in the other coat."),
                        StatLine("Major Curse", "Every drawer sticks."),
                    ),
                ),
            ),
            writeups["Abadar"],
        )
    }

    @Test
    fun readsAMinorDeitysProseUpToTheNextDeity() {
        val chavazvug = listOf(
            "Nobody invites the second one.",
            "The followers bring their own chairs, and leave them behind.",
        )
        assertEquals(DeityLore(paragraphs = chavazvug), writeups["Chavazvug"])
        assertEquals(DeityLore(paragraphs = listOf("The third one brings soup.")), writeups["Yamasoth"])
    }

    /** Starfinder Player Core sets a deity's prose above its stat lines, up to 17 lines of it. */
    @Test
    fun readsStatLinesBelowALongIntroduction() {
        val prose = listOf(
            "The old ones are asked for help by people who", "have already tried the manual, and the other one",
            "in the drawer below it, and the neighbor who is", "said to know about such things. They answer when",
            "it suits them, and in an order of their own that", "nobody has worked out.",
            "Each has a day of the year, and on that day", "the lamps are left on.",
        )
        val lines = prose.mapIndexed { row, line -> text(line, if (row == 6) 89 else 80, 680 - row * 12) }
        val saints = saints(
            *lines.toTypedArray(),
            stat("Edicts", "read the manual first, and the other one as", 80, 580),
            text("well", 89, 568),
            stat("Anathema", "blame the lamp", 80, 556),
        )
        val stats = listOf(
            StatLine("Edicts", "read the manual first, and the other one as well"),
            StatLine("Anathema", "blame the lamp"),
        )
        val paragraphs = listOf(prose.take(6).joinToString(" "), prose.drop(6).joinToString(" "))
        assertEquals(DeityLore(stats, paragraphs), saints)
    }

    /** Starfinder GM Core names the next deity in bold in its first sentence. */
    @Test
    fun leavesANeighborsStatLinesAlone() {
        val prose = (0..5).map { row -> text("Row $row of what is said about the old ones", 80, 680 - row * 12) }
        val saints = saints(
            *prose.toTypedArray(),
            stat("Apna", "kept the lamps, not the keys.", 80, 600),
            stat("Edicts", "trim the wick", 80, 588),
        )
        assertEquals(emptyList(), saints?.statLines)
        assertTrue("Apna kept the lamps" in saints?.paragraphs.orEmpty().joinToString(" "))
    }

    @Test
    fun takesTheIntercessionsOfAnEntryWithoutAHeadingForThem() {
        val lines = page(
            text("Nivi", 80, 700, size = 16),
            text("Luck is a matter of pockets.", 80, 686),
            text("Minor Boon: You find a button.", 89, 674),
            text("Moderate Curse: It is not yours.", 89, 662),
        )
        val prose = listOf("Luck is a matter of pockets.")
        val effects =
            listOf(StatLine("Minor Boon", "You find a button."), StatLine("Moderate Curse", "It is not yours."))
        assertEquals(
            mapOf("Nivi Rhombodazzle" to DeityLore(paragraphs = prose, intercession = Intercession(prose, effects))),
            DeityWriteups(listOf("Nivi Rhombodazzle", "Abadar")).inPages(listOf(lines)),
        )
    }

    @Test
    fun matchesAHeadingToTheOneNameItShortensOrLengthens() {
        val writeups = DeityWriteups(listOf("Chaldira", "Nivi Rhombodazzle", "Apsu", "Apsus Herald", "Ra"))
        assertEquals("Chaldira", writeups.name("Chaldira Zuzaristan"))
        assertEquals("Nivi Rhombodazzle", writeups.name("NIVI"))
        assertEquals("Apsu", writeups.name("Apsu"))
        for (heading in listOf("Aps", "Apsus", "Rahadoum", "Lamps")) assertNull(writeups.name(heading), heading)
    }

    @Test
    fun theFirstWriteupOfADeityCounts() {
        val twice = page(
            bold("SAINTS", 80, 700, size = 14), bold("SAINTS", 80, 680, size = 14), text("The first.", 80, 660),
            bold("SAINTS", 80, 640, size = 14), text("The second.", 80, 620),
        )
        val saints = DeityWriteups(listOf("Saints")).inPages(listOf(twice))
        assertEquals(mapOf("Saints" to DeityLore(paragraphs = listOf("The first."))), saints)
        assertTrue(DeityWriteups(listOf("Saints")).inPages(emptyList()).isEmpty())
    }

    @Test
    fun readsTheLeftColumnThenTheRightBetweenLinesAcrossBoth() {
        val across = "A line that runs across the page from one side to the other, over both of its columns."
        val saints = saints(
            text("fourth", 330, 640), text("third", 330, 660), text("second", 80, 640), text("First", 80, 660),
            text(across, 80, 620), text("sixth", 330, 600), text("fifth", 80, 600),
        )
        assertEquals(listOf("First second third fourth $across fifth sixth"), saints?.paragraphs)
    }

    @Test
    fun aSectionEndsAtAHeadingAsLargeAsItsOwn() {
        val saints = saints(
            text("Theirs.", 80, 686), bold("Chapter Six", 80, 660, size = 14), text("Not theirs.", 80, 640),
        )
        assertEquals(DeityLore(paragraphs = listOf("Theirs.")), saints)
    }

    @Test
    fun aTitleIsTheFirstLineThatIsNeitherAStatLineNorProse() {
        fun title(first: TextLine) =
            saints(first, stat("Edicts", "knock", 80, 660), text("Prose.", 80, 640))?.statLines.orEmpty()
                .firstOrNull { it.label == "Title" }?.text
        assertEquals("Keeper of Lamps", title(text("KEEPER OF LAMPS", 80, 680)))
        assertEquals("The Lamp", title(text("The LaMP", 80, 680, font = "Display-SC")))
        assertNull(title(bold("The Lamp", 80, 680)))
        assertNull(title(text("They keep the lamps.", 80, 680)))
        assertNull(title(stat("Alignment", "LN", 80, 680)))
    }
}
