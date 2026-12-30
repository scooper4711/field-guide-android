package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.MadeUpList.LAMP
import io.github.scooper4711.fieldguide.books.MadeUpList.LAMPS
import io.github.scooper4711.fieldguide.books.MadeUpList.SPOON
import io.github.scooper4711.fieldguide.books.MadeUpList.SUPPLEMENT
import io.github.scooper4711.fieldguide.books.MadeUpList.list
import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.DetailsSection
import io.github.scooper4711.fieldguide.lore.Intercession
import io.github.scooper4711.fieldguide.lore.StatLine
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoreShelfTest {
    private val root = Files.createTempDirectory("shelf").toFile()
    private val folder = File(root, "lore")
    private val indexFile = File(folder, "index.json")
    private val lore = LoreFolder(folder)
    private val shelf = LoreShelf(lore, list)
    private val mouse = EntryReference("Compendium.pf2e.kettle.Actor.mouse", "Tin Mouse", "Kettle Book")
    private val potter = EntryReference("Compendium.pf2e.classes.Item.potter", "Potter", LAMPS)

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private fun keep(book: BookLore) = assertTrue(lore.keepOwn(Samples.reading.copy(book = book)))

    private fun book(title: String) =
        Samples.book.copy(title = title, deities = emptyMap(), creatures = emptyMap(), details = emptyMap())

    private fun mouseIn(title: String) =
        book(title).copy(creatures = mapOf("tinmouse" to CreatureLore(listOf("From $title."))))

    private fun deityIn(title: String, id: String, deity: DeityLore) = book(title).copy(deities = mapOf(id to deity))

    private fun readerFindsMouse(on: LoreShelf = shelf) = on.creature(mouse)?.lore?.paragraphs?.single()

    private fun afterRestart() = LoreShelf(LoreFolder(folder), list)

    @Test
    fun aDeityTakesEachPartFromTheBookTheListNames() {
        val everything = DeityLore(listOf(StatLine("Edicts", "shine")), listOf("Wrong."), Intercession(listOf("Glow.")))
        keep(deityIn(SUPPLEMENT, LAMP, everything))
        keep(deityIn(LAMPS, LAMP, DeityLore(paragraphs = listOf("The lamp shines."))))
        assertEquals(listOf(SUPPLEMENT, LAMPS), shelf.deity(LAMP)?.books)
        assertEquals(DeityLore(everything.statLines, listOf("The lamp shines.")), shelf.deity(LAMP)?.lore)
        keep(deityIn("Old Lamps", LAMP, DeityLore(intercession = Intercession(listOf("Glow.")))))
        val lamp = checkNotNull(shelf.deity(LAMP))
        val note = "Intercession from Old Lamps, written for the rules before the remaster."
        assertEquals(note, lamp.lore.intercessionNote)
        assertEquals(listOf(SUPPLEMENT, LAMPS), lamp.books)
        assertNull(shelf.deity(SPOON))
    }

    @Test
    fun aBookWhoseStatLinesAreNotShownIsNotNamed() {
        keep(deityIn(SUPPLEMENT, LAMP, DeityLore(listOf(StatLine("Domains", "light")))))
        keep(deityIn(LAMPS, LAMP, DeityLore(paragraphs = listOf("The lamp shines."))))
        assertEquals(listOf(LAMPS), shelf.deity(LAMP)?.books)
    }

    @Test
    fun aSampleStandsInUntilARealBookIsRead() {
        val made = DeityLore(paragraphs = listOf("Made up."))
        val unlisted = "Compendium.pf2e.deities.Item.unlisted"
        val deities = mapOf(SPOON to made, unlisted to made)
        keep(book("Sample Teapots").copy(deities = deities, creatures = mouseIn("a sample").creatures))
        assertEquals(listOf("Sample Teapots"), shelf.deity(SPOON)?.books)
        assertEquals(made, shelf.deity(unlisted)?.lore)
        assertEquals("From a sample.", readerFindsMouse())
        assertNull(shelf.creature(mouse.copy(id = "Compendium.sf2e.kettle.Actor.mouse")))
        keep(deityIn(LAMPS, SPOON, DeityLore(paragraphs = listOf("Real."))))
        keep(mouseIn("Kettle Book"))
        assertEquals(listOf(LAMPS), shelf.deity(SPOON)?.books)
        assertEquals("From Kettle Book.", readerFindsMouse())
    }

    @Test
    fun theNewEditionWinsWhicheverIsReadFirst() {
        keep(mouseIn("Teapot Core"))
        keep(mouseIn("Kettle Book"))
        assertEquals("From Teapot Core.", readerFindsMouse())
        assertEquals("From Teapot Core.", LoreShelf(lore, list).creature(mouse)?.lore?.paragraphs?.single())
    }

    @Test
    fun anAdventuresCreatureTakesItsBestiaryCreaturesLoreElseItsOwnBooks() {
        val big = EntryReference("Compendium.pf2e.tea-party.Actor.big", "Big Mouse", "Tea Party #7")
        assertNull(shelf.creature(big))
        keep(book("Tea Party #7").copy(creatures = mapOf("bigmouse" to CreatureLore(listOf("It is big.")))))
        assertEquals(listOf("It is big."), shelf.creature(big)?.lore?.paragraphs)
        keep(mouseIn("Teapot Core"))
        assertEquals(listOf("Teapot Core"), shelf.creature(big)?.books)
        assertNull(shelf.creature(mouse.copy(name = "Lid", credited = "Tea Party #7")))
    }

    @Test
    fun aVariantIsFoundUnderTheNameTheBookPrints() {
        keep(mouseIn("Kettle Book"))
        val variant = shelf.creature(mouse.copy(name = "Tin Mouse (Old)"))
        assertEquals(listOf("From Kettle Book."), variant?.lore?.paragraphs)
    }

    @Test
    fun detailsComeFromTheBookFoundryCreditsElseTheSample() {
        fun details(text: String) =
            mapOf("potter" to DetailsLore(listOf(DetailsSection("", listOf(DetailsSection.Paragraph(text))))))
        keep(book("Sample Teapots").copy(details = details("Made up.")))
        assertEquals(listOf("Sample Teapots"), shelf.details(potter)?.books)
        keep(book(LAMPS).copy(details = details("Real.")))
        assertEquals(listOf(LAMPS), shelf.details(potter.copy(credited = "Lost Lids- Lamps & Spoons"))?.books)
        assertNull(shelf.details(potter.copy(name = "Baker")))
    }

    @Test
    fun anIndexThatIsWrongDamagedOrGoneIsMadeAgain() {
        keep(mouseIn("Kettle Book"))
        assertEquals("From Kettle Book.", readerFindsMouse())
        val right = indexFile.readText()
        val wrong = listOf(
            right.replace("\"version\":1", "\"version\":2"),
            right.replace("tinmouse", "x").replace("\"size\":", "\"size\":1"),
            """{"version":1,"files":{}}""", "broken",
        )
        for (text in wrong) {
            indexFile.writeText(text)
            assertEquals("From Kettle Book.", readerFindsMouse(afterRestart()), text)
            assertEquals(right, indexFile.readText())
        }
    }

    @Test
    fun aReadingWhoseIndexEntryWasNeverWrittenIsFoundAtTheNextStart() {
        keep(mouseIn("Kettle Book"))
        val before = indexFile.readText()
        keep(mouseIn("Teapot Core"))
        keep(mouseIn("Kettle Book").copy(readerVersion = 2))
        val after = indexFile.readText()
        indexFile.writeText(before)
        assertEquals("From Teapot Core.", readerFindsMouse(afterRestart()))
        assertEquals(Json.parseToJsonElement(after), Json.parseToJsonElement(indexFile.readText()))
    }

    @Test
    fun aBrokenBookMakesRoomForTheOlderReadingOfIt() {
        val older = Samples.reading.copy(book = mouseIn("Kettle Book"))
        val newer = older.copy(book = older.book.copy(readerVersion = 2))
        folder.mkdirs()
        File(folder, older.name.fileName).writeBytes(ReadingFormat.bytes(older))
        File(folder, newer.name.fileName).writeText("broken")
        assertEquals("From Kettle Book.", readerFindsMouse())
    }

    @Test
    fun aBookThatCannotBeOpenedRightNowIsTriedAgain() {
        keep(mouseIn("Kettle Book"))
        val file = File(folder, lore.readings().values.single().fileName)
        file.setReadable(false)
        assertNull(readerFindsMouse())
        file.setReadable(true)
        assertEquals("From Kettle Book.", readerFindsMouse())
    }

    /** The index is made while a reading is kept, so already the first page opens the one book it needs. */
    @Test
    fun onlyTheBookThatHasTheAnswerIsOpened() {
        keep(mouseIn("Kettle Book"))
        val other = Samples.reading.copy(book = book("Teapot Core"))
        lore.keepReceived(other.name, ReadingFormat.bytes(other))
        File(folder, other.name.fileName).run { writeBytes(ByteArray(length().toInt())) }
        for (reader in listOf(shelf, afterRestart())) assertEquals("From Kettle Book.", readerFindsMouse(reader))
        assertEquals(2, lore.readings().size)
    }

    @Test
    fun theIndexForgetsTheReadingThatWasReplaced() {
        keep(mouseIn("Kettle Book"))
        keep(mouseIn("Kettle Book").copy(readerVersion = 2))
        assertEquals(1, Regex("tinmouse").findAll(indexFile.readText()).count())
        assertEquals("From Kettle Book.", readerFindsMouse(afterRestart()))
        lore.removeAll()
        assertFalse(indexFile.exists())
    }

    /** Our reader writes none, but a reading can come from another one. */
    @Test
    fun loreWithoutAWordInItIsNone() {
        val nothing = mapOf("potter" to DetailsLore(listOf(DetailsSection("Empty"))))
        keep(book("Teapot Core").copy(creatures = mapOf("tinmouse" to CreatureLore(emptyList()))))
        keep(book(LAMPS).copy(details = nothing))
        assertNull(shelf.creature(mouse))
        assertNull(shelf.details(potter))
        keep(mouseIn("Kettle Book"))
        assertEquals("From Kettle Book.", readerFindsMouse())
    }

    @Test
    fun loreThatWasRemovedIsNotShownFromMemory() {
        keep(mouseIn("Kettle Book"))
        readerFindsMouse()
        lore.removeAll()
        assertNull(readerFindsMouse())
    }

    @Test
    fun anIndexThatCannotBeSavedIsNoError() {
        keep(mouseIn("Kettle Book"))
        File(indexFile, "in the way").mkdirs()
        assertEquals("From Kettle Book.", readerFindsMouse())
    }
}
