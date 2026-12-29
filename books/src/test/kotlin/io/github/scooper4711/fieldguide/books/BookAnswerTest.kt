package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import io.github.scooper4711.fieldguide.lore.ReadingStopped
import io.github.scooper4711.fieldguide.lore.StatLine
import io.github.scooper4711.fieldguide.lore.TextPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BookAnswerTest {
    private val writeup = page(
        bold("Lamp", 80, 700, size = 34),
        bold("KEEPER OF THE WICK", 80, 660, size = 12),
        stat("Edicts", "trim the wick", 80, 648),
        text("The lamp is lit at dusk.", 80, 620),
        text("THE CHURCH", 80, 606, size = 14),
        *Array(3) { row -> text("The church is mostly cupboards.", 80, 594 - row * 12) },
        text("DIVINE INTERCESSION", 80, 560, size = 14),
        text("The light flickers.", 80, 546),
        stat("Minor Boon:", "Your tea stays hot.", 89, 534),
    )

    /** The words of a table: the lamp's title only. */
    private val table = page().copy(
        words = listOf(
            bold("DEITY", 40, 700), bold("TITLE", 120, 700), bold("EDICTS", 260, 700),
            text("Lamp", 40, 640), text("Lighthouse", 120, 640),
        ),
    )
    private val creature = page(
        bold("Tin Mouse", 60, 700, size = 17),
        text("It squeaks in the dark.", 60, 676),
        bold("TIN MOUSE CREATURE 1", 60, 650, size = 12),
        stat("Perception", "+7", 60, 636),
    )
    private val potter = page(
        bold("POTTER", 80, 700, size = 26),
        text("Potters arrive with wet hands.", 80, 670),
        bold("During combat encounters...", 80, 640, size = 13),
        text("You throw the pot.", 80, 624),
        bold("Class Features", 80, 590, size = 17),
        *Array(6) { row -> text("Plain words set the height of a line.", 80, 300 - row * 12) },
    )
    private val everything = DeityQuestion("Lamp", isAskedStats = true, isAskedProse = true, isAskedIntercession = true)

    private fun ask(
        vararg pages: TextPage, deities: Map<String, DeityQuestion> = emptyMap(),
        details: Map<String, String> = emptyMap(), wantsCreatures: Boolean = false,
    ) = BookAnswer.of(BookQuestions(deities, details, wantsCreatures), pages.toList())

    @Test
    fun aDeityGetsOnlyWhatTheBookIsAskedFor() {
        val nothing = everything.copy(isAskedStats = false, isAskedProse = false, isAskedIntercession = false)
        val answer = ask(
            writeup,
            deities = mapOf(
                "all" to everything, "stats" to nothing.copy(isAskedStats = true),
                "prose" to nothing.copy(isAskedProse = true), "help" to nothing.copy(isAskedIntercession = true),
                "none" to nothing, "absent" to everything.copy(name = "Spoon"),
            ),
        )
        val stats = listOf(StatLine("Title", "Keeper of the Wick"), StatLine("Edicts", "trim the wick"))
        val prose = listOf("The lamp is lit at dusk.")
        val help = assertNotNull(answer.deities["all"]?.intercession)
        assertEquals(listOf("The light flickers."), help.introduction)
        assertEquals(
            mapOf(
                "all" to DeityLore(stats, prose, help), "stats" to DeityLore(stats),
                "prose" to DeityLore(paragraphs = prose), "help" to DeityLore(intercession = help),
            ),
            answer.deities,
        )
        assertEquals(Verdict.GaveLore, answer.verdict)
    }

    @Test
    fun theTablesStatLinesComeBeforeAWriteups() {
        val answer = ask(writeup, table, deities = mapOf("lamp" to everything)).deities["lamp"]
        assertEquals(listOf(StatLine("Title", "Lighthouse")), answer?.statLines)
        assertEquals(listOf("The lamp is lit at dusk."), answer?.paragraphs)
        val prose = everything.copy(isAskedStats = false)
        assertEquals(emptyList(), ask(writeup, table, deities = mapOf("lamp" to prose)).deities["lamp"]?.statLines)
    }

    @Test
    fun creaturesAndDetailsAreKeptByTheirMatchKeys() {
        val answer = ask(creature, potter, details = mapOf("a" to "Potter", "b" to "Baker"), wantsCreatures = true)
        assertEquals(listOf("It squeaks in the dark."), answer.creatures.values.single().paragraphs)
        assertEquals(setOf("tinmouse"), answer.creatures.keys)
        assertEquals(setOf("potter"), answer.details.keys)
        assertTrue(ask(creature, potter, details = mapOf("a" to "Potter")).creatures.isEmpty())
    }

    @Test
    fun aBookWithoutLoreHasNone() {
        val asked = mapOf("lamp" to everything)
        assertEquals(BookAnswer(Verdict.HasNone), ask(potter, deities = asked, wantsCreatures = true))
        assertEquals(BookAnswer(Verdict.HasNone), ask())
        assertEquals(BookAnswer(Verdict.HasNone), ask(writeup, creature, potter))
    }

    @Test
    fun whateverFailsInARuleIsAboutTheBook() {
        for (failure in listOf(IllegalStateException("a rule"), StackOverflowError("a rule"))) {
            val broken = object : AbstractList<TextPage>() {
                override val size = 1
                override fun get(index: Int) = throw failure
            }
            val questions = BookQuestions(emptyMap(), emptyMap(), wantsCreatures = true)
            assertEquals(BookAnswer(Verdict.CannotBeRead), BookAnswer.of(questions, broken), "$failure")
        }
    }

    /** Which of the rules look, and how often, the worst books show. */
    @Test
    fun aStoppedReadingHasNoVerdictAndLeavesTheThreadAsItWas() {
        val asked = mapOf("lamp" to everything)
        Thread.currentThread().interrupt()
        assertFailsWith<ReadingStopped> { ask(writeup, deities = asked) }
        assertFalse(Thread.currentThread().isInterrupted)
        assertEquals(Verdict.GaveLore, ask(writeup, deities = asked).verdict)
    }
}
