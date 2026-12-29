package io.github.scooper4711.fieldguide.pdf

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ScratchFilesTest {
    private val folder = Files.createTempDirectory("scratch").toFile()
    private val disk = MemoryDisk()
    private val scratch = ScratchFiles(folder, disk)

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun aFileHasItsRoomAndNoName() {
        val file = scratch.make(500)
        assertEquals(500, disk.reserved)
        assertEquals(0, file.closings)
        assertEquals(emptyList(), folder.list().orEmpty().toList())
    }

    @Test
    fun aFileWithoutRoomIsClosedAndGone() {
        disk.refusal = IOException("the disk is full")
        assertFailsWith<IOException> { scratch.make(500) }
        assertEquals(1, disk.opened.single().closings)
        assertEquals(emptyList(), folder.list().orEmpty().toList())
    }

    @Test
    fun sweepsOnlyItsOwnLeftovers() {
        File(folder, "pdf-scratch-left-behind.tmp").writeText("An app that was killed")
        File(folder, "somebody-else").writeText("Stays")
        scratch.make(1)
        assertEquals(listOf("somebody-else"), folder.list().orEmpty().toList())
    }
}
