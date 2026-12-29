package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.books.Samples.reading
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingNameTest {
    private val name = reading.name
    private val later = Edition.of(Instant.parse("2027-01-01T00:00:00Z"))

    @Test
    fun aFileNameReadsBackAsItself() {
        assertEquals(name, ReadingName.parse(name.fileName))
        val undated = name.copy(edition = Edition.undated)
        assertEquals(undated, ReadingName.parse(undated.fileName))
    }

    @Test
    fun theLongestNameLeavesRoomForTheOneItHasWhileItIsWritten() {
        val longest = name.copy(reader = "a".repeat(16), readerVersion = 999_999_999, catalog = 999_999_999)
        // AtomicFile puts a dot, up to 20 digits and ".tmp" around it, and Android takes 255 bytes.
        assertTrue(longest.fileName.length + 25 <= 255, "${longest.fileName.length}")
    }

    @Test
    fun otherFilesAreNoReadings() {
        val good = name.fileName
        val others = listOf(
            "device.json", good.removeSuffix(".gz"), good.replace("fg-lore-1-", "fg-lore-2-"), "x$good",
            good.replace("-android-", "-Android-"), good.replace("-android-1-", "-android-01-"),
            good.replace("-android-1-", "-android-one-"), good.replace("-android-1-", "-android--1-"),
            good.replace("20260301", "20260231"), good.replace(name.asked, "../../etc"),
            good.replace(name.sourceDigest, name.sourceDigest.uppercase()), good.replace("-750.", "-99999999999."),
        )
        for (other in others) assertNull(ReadingName.parse(other), other)
    }

    @Test
    fun theLaterEditionWinsThenTheNewerReaderThenTheNewerCatalog() {
        val best = listOf(
            name.copy(edition = later, sourceDigest = Samples.secondPrinting),
            name.copy(readerVersion = 2),
            name.copy(catalog = 751, asked = ReadingName.key("Teapot, Lamp, Spoon")),
            name,
            name.copy(edition = Edition.undated, readerVersion = 9, catalog = 999),
        )
        assertEquals(best, best.reversed().sortedDescending())
        for ((better, worse) in best.zipWithNext()) {
            assertTrue(better.replaces(worse))
            assertFalse(worse.replaces(better))
        }
    }

    @Test
    fun aNewerCatalogThatAskedNothingElseReplacesNothing() {
        val again = name.copy(catalog = 751)
        assertTrue(again.hasLoreOf(name))
        assertFalse(again.replaces(name))
        assertFalse(name.replaces(again))
    }

    @Test
    fun lorePartsFromAnyOtherReading() {
        val others = listOf(
            name.copy(book = ReadingName.bookKey("Another Guide")), name.copy(sourceDigest = Samples.secondPrinting),
            name.copy(reader = "apple"), name.copy(readerVersion = 2), name.copy(asked = ReadingName.key("Spoon")),
        )
        for (other in others) assertFalse(name.hasLoreOf(other), "$other")
    }

    @Test
    fun everyDeviceChoosesTheSameOfTwoEquals() {
        val other = name.copy(sourceDigest = Samples.secondPrinting)
        assertNotEquals(0, name.compareTo(other))
        assertEquals(maxOf(name, other), maxOf(other, name))
    }
}
