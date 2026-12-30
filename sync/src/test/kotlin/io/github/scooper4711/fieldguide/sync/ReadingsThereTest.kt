package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.tabletopkit.drive.DriveFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingsThereTest {
    private val old = MadeUpDevice.reading("Teapot").name
    private val new = MadeUpDevice.reading("Teapot", rules = 2).name

    private fun there(vararg files: Pair<String, ReadingName>) =
        ReadingsThere(files.map { DriveFile(it.first, it.second.fileName) }, mutableSetOf())

    @Test
    fun theBestNameComesFirstAndOfTwoAlikeTheLowerId() {
        val there = there("a" to old, "c" to new, "b" to new)
        val order = generateSequence { there.best(old.book)?.also(there::refuse)?.file?.id }.toList()
        assertEquals(listOf("b", "c", "a"), order)
        assertNull(there.best(old.book))
    }

    @Test
    fun otherFilesAreNoReadings() {
        val names = listOf("fg-folder-1.json", "fg-art-1-teapot", "${old.fileName}.part", "fg-lore-0-x", "")
        val there = ReadingsThere(names.map { DriveFile(it, it) }, mutableSetOf())
        assertEquals(emptyList(), there.books)
        assertFalse(there.hasLaterFormat)
    }

    @Test
    fun aLaterFormatIsNoticedByItsName() {
        for (format in listOf("2", "10", "99999999999")) {
            val file = DriveFile("a", "fg-lore-$format-anything")
            assertTrue(ReadingsThere(listOf(file), mutableSetOf()).hasLaterFormat, format)
        }
    }
}
