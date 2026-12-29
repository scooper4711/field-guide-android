package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.Samples.packed
import io.github.scooper4711.fieldguide.books.Samples.reading
import io.github.scooper4711.fieldguide.books.Samples.unpacked
import io.github.scooper4711.fieldguide.lore.CreatureLore
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReadingFormatTest {
    private val name = reading.name
    private val text = unpacked(ReadingFormat.bytes(reading))

    private fun open(text: String) = ReadingFormat.open(name, packed(text))

    private fun assertRefused(reason: Opened.Reason, opened: Opened, what: String = "") =
        assertEquals(Opened.Refused(reason), opened, what)

    /** The file as the first release writes it. It must stay readable for good, and be written the same way. */
    @Test
    fun theFirstReleasesFileIsReadAndWrittenTheSame() {
        val stream = checkNotNull(javaClass.getResourceAsStream("/reading-1.json.gz")) { "No fixture" }
        val kept = stream.use { it.readBytes() }
        assertEquals(Opened.Lore(reading), ReadingFormat.open(name, kept))
        assertEquals(unpacked(kept), text)
    }

    @Test
    fun aBookWithoutADateHasNoneInTheFile() {
        val undated = reading.copy(book = Samples.book.copy(edition = Edition.undated))
        val bytes = ReadingFormat.bytes(undated)
        assertFalse("sourceDate" in unpacked(bytes))
        assertEquals(Opened.Lore(undated), ReadingFormat.open(undated.name, bytes))
    }

    @Test
    fun moreLoreThanABookCanHaveIsNotWritten() {
        fun with(introduction: String) = reading.copy(
            book = Samples.book.copy(
                creatures = (1..100).associate {
                    "mouse$it" to CreatureLore(family = "Mice", familyParagraphs = listOf(introduction))
                },
            ),
        )
        val most = with("x".repeat(80_000))
        assertEquals(Opened.Lore(most), ReadingFormat.open(most.name, ReadingFormat.bytes(most)))
        assertFailsWith<TooMuchLore> { ReadingFormat.bytes(with("x".repeat(84_000))) }
        val random = Random(1)
        fun noise(length: Int) = String(CharArray(length) { random.nextInt(0x20, 0x7F).toChar() })
        val unpackable = Samples.book.copy(creatures = mapOf("mouse" to CreatureLore(listOf(noise(6_500_000)))))
        assertFailsWith<TooMuchLore> { ReadingFormat.bytes(reading.copy(book = unpackable)) }
    }

    @Test
    fun aNoteUnderAnIntercessionIsNotKept() {
        val noted = Samples.book.deities.mapValues { it.value.copy(intercessionNote = "An old one") }
        assertEquals(text, unpacked(ReadingFormat.bytes(reading.copy(book = Samples.book.copy(deities = noted)))))
    }

    @Test
    fun fieldsFromALaterVersionAreSkipped() {
        val more = text.replaceFirst("{", """{"places":[{"page":"9"}],""")
            .replaceFirst("\"book\":{", "\"book\":{\"x\":1,")
        assertEquals(Opened.Lore(reading), open(more))
    }

    @Test
    fun aDeepFieldNobodyKnowsIsSkippedToo() {
        val deep = "[".repeat(100_000) + "]".repeat(100_000)
        assertEquals(Opened.Lore(reading), open(text.replaceFirst("{", """{"x":$deep,""")))
    }

    @Test
    fun aLaterFormatIsRefusedWhole() =
        assertRefused(Opened.Reason.FromNewerApp, open("""{"format":"field-guide-lore","version":2,"book":[]}"""))

    @Test
    fun aFileThatIsNotWhatItsNameSaysIsRefused() {
        for (other in listOf(name.copy(catalog = 751), name.copy(sourceDigest = Samples.secondPrinting))) {
            assertRefused(Opened.Reason.Damaged, ReadingFormat.open(other, ReadingFormat.bytes(reading)), "$other")
        }
    }

    @Test
    fun brokenFilesAreAReasonAndNeverACrash() {
        val broken = listOf(
            "", "[]", "{}", "null", "{", "7", """{"format":{},"version":1}""", """{"format":"field-guide-lore"}""",
            text.dropLast(5), text.replace("\"field-guide-lore\"", "\"another\""),
            text.replace("\"version\":1", "\"version\":\"x\""),
            text.replace("2026-12-29T15:00:00Z", "yesterday"), text.replace(Samples.firstPrinting, "../secrets"),
            text.replace("\"android\"", "\"An-droid\""), text.replace("\"deities\":{", "\"deities\":7,\"y\":{"),
            "[".repeat(100_000),
        )
        for (one in broken) assertRefused(Opened.Reason.Damaged, open(one), one.take(60))
        assertRefused(Opened.Reason.Damaged, ReadingFormat.open(name, ByteArray(0)))
        assertRefused(Opened.Reason.Damaged, ReadingFormat.open(name, text.toByteArray()))
        assertRefused(Opened.Reason.Damaged, ReadingFormat.open(name, ReadingFormat.bytes(reading).copyOf(200)))
    }

    @Test
    fun aFileThatUnpacksToMoreThanABookIsNotUnpackedToItsEnd() {
        val bomb = packed(" ".repeat(ReadingFormat.MOST_UNPACKED + 1))
        assertTrue(bomb.size < 50_000)
        assertRefused(Opened.Reason.TooBig, ReadingFormat.open(name, bomb))
        assertRefused(Opened.Reason.TooBig, ReadingFormat.open(name, ByteArray(ReadingFormat.MOST_PACKED + 1)))
    }

    @Test
    fun nothingOfTheDeviceIsInTheFile() {
        for (word in listOf("folder", "content:", "location", "path", "device")) assertFalse(word in text, word)
        assertIs<Opened.Lore>(open(text))
    }
}
