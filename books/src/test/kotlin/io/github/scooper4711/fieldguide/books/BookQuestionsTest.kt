package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.MadeUpList.LAMP
import io.github.scooper4711.fieldguide.books.MadeUpList.LAMPS
import io.github.scooper4711.fieldguide.books.MadeUpList.SPOON
import io.github.scooper4711.fieldguide.books.MadeUpList.SUPPLEMENT
import io.github.scooper4711.fieldguide.books.MadeUpList.list
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BookQuestionsTest {
    private val rocketLamp = "Compendium.sf2e.deities.Item.lamp"
    private val potter = EntryReference("Compendium.pf2e.classes.Item.potter", "Potter", LAMPS)
    private val pilot = EntryReference("Compendium.sf2e.classes.Item.pilot", "Pilot", "Rocket Core")
    private val subjects = LoreSubjects(
        mapOf(LAMP to "Lamp", SPOON to "Spoon", rocketLamp to "Lamp"), listOf(potter, pilot),
    )

    private fun questions(title: String, about: LoreSubjects = subjects, from: SourcebookList = list) =
        BookQuestions.of(checkNotNull(from.titled(title)), from, about)

    @Test
    fun aBookIsAskedForWhatTheListAssignsItAndTheCatalogHas() {
        val questions = questions(LAMPS)
        val prose = DeityQuestion("Lamp", isAskedStats = false, isAskedProse = true, isAskedIntercession = false)
        assertEquals(mapOf(LAMP to prose, SPOON to prose.copy(name = "Spoon")), questions.deities)
        assertEquals(mapOf(potter.id to "Potter"), questions.details)
        assertFalse(questions.wantsCreatures)
        assertEquals(BookQuestions(emptyMap(), emptyMap(), wantsCreatures = true), questions("Teapot Core"))
    }

    @Test
    fun aSampleIsAskedForEverythingOfItsGame() {
        val questions = questions("Sample Rockets")
        val all = DeityQuestion("Lamp", isAskedStats = true, isAskedProse = true, isAskedIntercession = true)
        assertEquals(mapOf(rocketLamp to all), questions.deities)
        assertEquals(mapOf(pilot.id to "Pilot"), questions.details)
        assertTrue(questions.wantsCreatures)
    }

    @Test
    fun otherQuestionsHaveAnotherDigestAndTheOrderDoesNotMatter() {
        val asked = questions(LAMPS).asked
        val turned = LoreSubjects(subjects.deityNames.toList().reversed().toMap(), subjects.details.reversed())
        assertEquals(asked, questions(LAMPS, turned).asked)
        val others = listOf(
            LoreSubjects(subjects.deityNames + (LAMP to "Lantern"), subjects.details),
            LoreSubjects(subjects.deityNames - SPOON, subjects.details),
            LoreSubjects(subjects.deityNames, listOf(pilot)),
            LoreSubjects(subjects.deityNames, listOf(potter.copy(name = "Baker"), pilot)),
        )
        for (other in others) assertNotEquals(asked, questions(LAMPS, other).asked, "$other")
        assertNotEquals(asked, questions(SUPPLEMENT).asked)
    }

    @Test
    fun whatAnotherBookIsAskedDoesNotCount() {
        val more = LoreSubjects(subjects.deityNames + ("Compendium.sf2e.deities.Item.new" to "New"), subjects.details)
        assertEquals(questions(LAMPS).asked, questions(LAMPS, more).asked)
    }

    /** Pinned: another digest for the same questions would have every book read again. */
    @Test
    fun theDigestStaysTheSame() {
        val question = DeityQuestion("Lamp", isAskedStats = true, isAskedProse = true, isAskedIntercession = false)
        val questions = BookQuestions(mapOf(LAMP to question), mapOf(potter.id to "Potter"), wantsCreatures = true)
        val lines = "creatures\ndeity\u001F$LAMP\u001FLamp\u001Fstats,prose\ndetails\u001F${potter.id}\u001FPotter"
        assertEquals(ReadingName.key(lines), questions.asked)
    }
}
