package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.Samples.reading
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoreFolderTest {
    private val root = Files.createTempDirectory("lore").toFile()
    private val folder = File(root, "lore")
    private val device = File(folder, "device.json")
    private val address = "content://sample/document/books%2FTeapot.pdf"
    private val looked = LookedAt(12, 34, Samples.firstPrinting, 1, Samples.asked, Verdict.GaveLore)
    private val better = reading.copy(book = Samples.book.copy(readerVersion = 2))
    private val other = reading.copy(book = Samples.book.copy(title = "The Lamp's Guide"))

    /** A folder as the app finds it at its next start. */
    private fun lore() = LoreFolder(folder)

    private fun LoreFolder.receive(reading: Reading) =
        assertEquals(Opened.Lore(reading), keepReceived(reading.name, ReadingFormat.bytes(reading)))

    /** Without the index, which is `LoreShelfTest`'s. */
    private fun files() = (folder.list().orEmpty().toList() - "index.json").sorted()

    @AfterTest
    fun cleanUp() {
        folder.setWritable(true)
        root.deleteRecursively()
    }

    @Test
    fun whatWasKeptIsThereAtTheNextStart() {
        assertTrue(lore().keepOwn(reading))
        lore().receive(other)
        val next = lore()
        assertEquals(setOf(reading.name, other.name), next.readings().values.toSet())
        assertEquals(Opened.Lore(reading), next.open(reading.name))
        assertEquals(listOf(reading.name), next.readHere())
    }

    @Test
    fun anEmptyFolderHasNoLore() {
        assertEquals(emptyMap(), lore().readings())
        assertEquals(DeviceNotes(), lore().notes())
        assertFalse(folder.exists())
    }

    @Test
    fun aBetterReadingTakesTheOldOnesPlaceAndAWorseOneDoesNot() {
        val lore = lore()
        lore.keepOwn(reading)
        lore.receive(better)
        assertFalse(lore.keepOwn(reading))
        assertEquals(listOf(better.name.fileName, "device.json").sorted(), files())
        assertEquals(emptyList(), lore.readHere())
        assertEquals(emptySet(), lore.notes().readHere)
    }

    /** Else two devices with two printings would replace each other's lore at every sync. */
    @Test
    fun anOlderEditionReadHereGivesWayToANewerOneFromElsewhere() {
        val reissue = Samples.book.copy(
            sourceDigest = Samples.secondPrinting, edition = Edition.of(Instant.parse("2027-01-01T00:00:00Z")),
        )
        val lore = lore()
        lore.receive(reading.copy(book = reissue))
        assertFalse(lore.keepOwn(better))
        assertEquals(reissue.sourceDigest, lore.readings().values.single().sourceDigest)
        assertEquals(emptyList(), lore.readHere())
    }

    @Test
    fun loreThatCameFromElsewhereIsThisDevicesOwnOnceItReadTheBookItself() {
        val lore = lore()
        lore.receive(reading)
        assertEquals(emptyList(), lore.readHere())
        assertFalse(lore.keepOwn(reading.copy(catalog = 751)))
        assertEquals(listOf(reading.name), lore.readHere())
    }

    /** Else a phone updated late would lose a new field for good: it has the name, so it never asks again. */
    @Test
    fun aReceivedFileIsKeptToTheByteWithFieldsThisVersionDoesNotKnow() {
        val text = Samples.unpacked(ReadingFormat.bytes(reading))
        val bytes = Samples.packed(text.replaceFirst("{", """{"places":[{"page":"9"}],"""))
        assertEquals(Opened.Lore(reading), lore().keepReceived(reading.name, bytes))
        assertFalse(lore().keepOwn(reading))
        assertContentEquals(bytes, File(folder, reading.name.fileName).readBytes())
    }

    @Test
    fun onlyAFileThatIsWhatItsNameSaysIsSent() {
        val lore = lore()
        lore.keepOwn(reading)
        assertContentEquals(ReadingFormat.bytes(reading), lore.bytes(reading.name))
        assertNull(lore.bytes(better.name))
        File(folder, reading.name.fileName).writeText("broken")
        assertNull(lore.bytes(reading.name))
    }

    @Test
    fun aReceivedFileThatIsBrokenOrNoBetterChangesNothing() {
        val lore = lore()
        lore.keepOwn(better)
        val before = files()
        assertEquals(Opened.Refused(Opened.Reason.Damaged), lore.keepReceived(other.name, byteArrayOf(1, 2)))
        lore.receive(reading)
        assertEquals(before, files())
        assertEquals(listOf(better.name), lore.readHere())
    }

    /** Stopped after the lore was written, before the note about it: shown, not sent, its PDF looked at again. */
    @Test
    fun loreWithoutANoteIsShownButCountsAsFromElsewhere() {
        folder.mkdirs()
        File(folder, reading.name.fileName).writeBytes(ReadingFormat.bytes(reading))
        val next = lore()
        assertEquals(Opened.Lore(reading), next.open(next.readings().values.single()))
        assertEquals(emptyList(), next.readHere())
        assertEquals(emptyMap(), next.notes().looked)
        next.keepOwn(reading)
        assertEquals(listOf(reading.name), next.readHere())
    }

    /** The same moment, made by a disk that takes the lore but not the note. */
    @Test
    fun theLoreIsWrittenBeforeTheNote() {
        device.mkdirs()
        File(device, "in the way").writeText("")
        assertFailsWith<LoreStorageError> { lore().keepOwn(reading) }
        assertEquals(Opened.Lore(reading), lore().open(reading.name))
    }

    @Test
    fun aBrokenFileMakesRoomForAGoodOne() {
        folder.mkdirs()
        File(folder, better.name.fileName).writeText("broken")
        val lore = lore()
        assertEquals(Opened.Refused(Opened.Reason.Damaged), lore.open(better.name))
        assertEquals(emptyMap(), lore.readings())
        assertTrue(lore.keepOwn(reading))
        assertTrue(lore.keepOwn(better))
        assertEquals(Opened.Lore(better), lore.open(better.name))
        assertEquals(better.name, lore.readings().values.single())
    }

    /** Else a worse reading would take the good file's place, only because too many files were open for a moment. */
    @Test
    fun aFileThatCannotBeReadRightNowStillCountsAsThere() {
        val lore = lore()
        lore.keepOwn(better)
        val file = File(folder, better.name.fileName)
        file.setReadable(false)
        assertEquals(Opened.Refused(Opened.Reason.NotNow), lore.open(better.name))
        assertFalse(lore.keepOwn(reading))
        file.setReadable(true)
        assertEquals(Opened.Lore(better), lore.open(better.name))
    }

    @Test
    fun aFileThatIsGoneOrTooBigIsAReason() {
        val lore = lore()
        assertEquals(Opened.Refused(Opened.Reason.NotNow), lore.open(reading.name))
        folder.mkdirs()
        File(folder, reading.name.fileName).writeBytes(ByteArray(ReadingFormat.MOST_PACKED + 1))
        assertEquals(Opened.Refused(Opened.Reason.TooBig), lore.open(reading.name))
    }

    @Test
    fun theFolderAndWhatBooksAnsweredAreRemembered() {
        lore().chooseFolder("content://sample/tree/books")
        lore().noteLookedAt(address, looked)
        val notes = lore().notes()
        assertEquals("content://sample/tree/books", notes.folder)
        assertEquals(mapOf(address to looked), notes.looked)
        for (verdict in Verdict.entries) lore().noteLookedAt(address, looked.copy(verdict = verdict))
        assertEquals(Verdict.entries.last(), lore().notes().looked.getValue(address).verdict)
    }

    @Test
    fun removingAllLoreForgetsWhatBooksAnsweredButNotTheFolder() {
        val lore = lore()
        lore.chooseFolder("content://sample/tree/books")
        lore.keepOwn(reading)
        lore.noteLookedAt(address, looked)
        File(folder, "fg-lore-2-of-a-later-version.json.gz").writeText("later")
        File(folder, ".fg-lore-1-half.json.gz123.tmp").writeText("half")
        File(folder, "index.json").writeText("names")
        File(folder, "device-unreadable-1.json").writeText("an address")
        lore.removeAll()
        assertEquals(listOf("device.json"), files())
        assertEquals(DeviceNotes(folder = "content://sample/tree/books"), lore().notes())
        assertEquals(emptyMap(), lore.readings())
    }

    @Test
    fun keepingABookLeavesALaterVersionsFilesAlone() {
        folder.mkdirs()
        File(folder, "fg-lore-2-of-a-later-version.json.gz").writeText("later")
        lore().keepOwn(reading)
        assertTrue("fg-lore-2-of-a-later-version.json.gz" in files())
    }

    @Test
    fun notesThatCannotBeReadAreSetAsideAndTheLoreStays() {
        lore().keepOwn(reading)
        val later = """{"version":2,"folder":"x"}"""
        for ((index, text) in listOf(later, "{", "[]", """{"folder":"x"}""").withIndex()) {
            device.writeText(text)
            val next = lore()
            assertEquals(DeviceNotes(), next.notes(), text)
            assertEquals(emptyList(), next.readHere())
            assertEquals(reading.name, next.readings().values.single())
            next.chooseFolder("content://sample/$index")
            assertEquals(text, File(folder, "device-unreadable-${index + 1}.json").readText())
        }
        device.writeBytes(byteArrayOf(-1, -2))
        assertEquals(DeviceNotes(), lore().notes())
        assertTrue(File(folder, "device-unreadable-5.json").exists())
    }

    @Test
    fun aFolderThatCannotBeWrittenIsSaidWithoutItsPath() {
        folder.mkdirs()
        folder.setWritable(false)
        val failure = assertFailsWith<LoreStorageError> { lore().keepOwn(reading) }
        assertEquals("Saving lore failed: the file can't be written (AccessDeniedException)", failure.message)
        assertFailsWith<LoreStorageError> { lore().chooseFolder("content://sample") }
    }
}
