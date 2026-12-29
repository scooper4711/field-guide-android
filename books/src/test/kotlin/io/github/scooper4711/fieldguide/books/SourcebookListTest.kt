package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.MadeUpList.LAMP
import io.github.scooper4711.fieldguide.books.MadeUpList.LAMPS
import io.github.scooper4711.fieldguide.books.MadeUpList.SUPPLEMENT
import io.github.scooper4711.fieldguide.books.MadeUpList.list
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourcebookListTest {
    @Test
    fun aBookIsKnownByItsNameItsFoldersNameOrItsNumber() {
        val files = listOf(
            "Lamps & Spoons.pdf", "Lost Lids- Lamps & Spoons PDF - Single File.pdf",
            "PZO00002E Lost Lids: Lamps & Spoons.pdf", "PZO00002E whatever.pdf", "Lamps & Spoons Single-File.PDF",
        )
        for (file in files) assertEquals(LAMPS, list.named(file, "Downloads")?.title, file)
        assertEquals(LAMPS, list.named("chapter 1.pdf", "Lost Lids- Lamps & Spoons")?.title)
        for (other in listOf("PZO99999E Other.pdf", "notes.pdf", "PDF.pdf", "")) assertNull(list.named(other), other)
    }

    @Test
    fun ofTwoBooksWithOneNameTheFirstIsTaken() {
        val twins = SourcebookList(listOf(Sourcebook("First", aliases = listOf("Tea")), Sourcebook("Tea")))
        assertEquals("First", twins.named("Tea.pdf")?.title)
        assertEquals("Tea", twins.titleOf("Tea"))
    }

    @Test
    fun whatALaterVersionLooksForIsSkippedAndTheRestIsKept() {
        val lamps = checkNotNull(list.titled(LAMPS))
        assertEquals(setOf(Sourcebook.Supply.DeityLore, Sourcebook.Supply.DetailsLore), lamps.supplies)
        assertFalse(lamps.isLegacy)
        assertTrue(checkNotNull(list.titled("Old Lamps")).isLegacy)
        assertEquals("https://example.com/spoons.pdf", list.titled(SUPPLEMENT)?.downloadUrl)
    }

    @Test
    fun theNewEditionsComeFirstThenTheBookThenTheOtherBestiaries() {
        val new = listOf("Teapot Core", "Teapot Core 2")
        val (first, second, third) = listOf("Kettle Book", "Kettle Book 2", "Kettle Book 3")
        assertEquals(new + listOf(first, second, third), list.creatureBooks(new[0]))
        assertEquals(new + listOf(first, second, third), list.creatureBooks(new[1]))
        assertEquals(new + listOf(first, second, third), list.creatureBooks("The Old Kettle Book"))
        assertEquals(new + listOf(second, first, third), list.creatureBooks(second))
        assertEquals(listOf("Tea Party #7"), list.creatureBooks("Tea Party #7"))
    }

    @Test
    fun aCompilationHasTheLoreOfItsVolumes() {
        val books = list.creatureBooks("The Whole Tea Party")
        assertEquals(listOf("The Whole Tea Party", "Tea Party #1", "Tea Party #2"), books)
    }

    @Test
    fun aSampleIsForItsOwnGameOnly() {
        assertEquals("Sample Teapots", list.sampleFor(LAMP)?.title)
        assertEquals("Sample Rockets", list.sampleFor("Compendium.sf2e.deities.Item.lamp")?.title)
        for (id in listOf("Compendium.other.deities.Item.x", "Compendium.pf2e", "id.pf2e.x")) {
            assertNull(list.sampleFor(id), id)
        }
        assertTrue(list.isSample("Sample Rockets"))
        assertFalse(list.isSample(LAMPS))
        assertEquals("Sample Teapots", list.named("Sample Teapots.pdf")?.title)
    }

    @Test
    fun aDeitysBooksAreNamedOnce() {
        assertEquals(setOf("A"), LoreSources(stats = "A", prose = "A").books)
        assertEquals(emptySet(), LoreSources().books)
        assertEquals(setOf(LAMP), list.deitiesFrom(SUPPLEMENT).keys)
    }

    @Test
    fun aListWithoutTheLaterPartsIsRead() {
        val old = SourcebookList.parse("""{"books": [], "deities": {}}""")
        assertEquals(emptyList(), old.books)
        assertEquals(emptyList(), old.samples)
        assertEquals(emptyList(), old.bestiaries)
        assertEquals(listOf("Kettle Book"), old.creatureBooks("Kettle Book"))
        assertFailsWith<IllegalArgumentException> { SourcebookList.parse("{}") }
    }
}
