package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.books.BookFile
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FolderWalkTest {
    /** Folders by their ID; one that isn't here can't be listed. */
    private val folders = mutableMapOf<String, List<Listed>>()
    private val asked = mutableListOf<String>()
    private val listing = object : FolderListing {
        override fun children(folder: String, most: Int): List<Listed> {
            asked += folder
            return folders[folder]?.take(most) ?: throw IOException("gone")
        }

        override fun address(id: String) = "content://$id"
    }

    private fun folder(id: String) = Listed(id, "Folder $id", Listed.Kind.FOLDER, FileFacts(0, 0))
    private fun pdf(id: String) = Listed(id, "$id.pdf", Listed.Kind.PDF, FileFacts(7, 8))
    private fun other(id: String) = Listed(id, "$id.jpg", Listed.Kind.OTHER, FileFacts(1, 1))
    private fun walk(limits: WalkLimits = WalkLimits()) = FolderWalk(listing, limits).pdfs("root", "Books")

    @Test
    fun findsThePdfsInEveryFolderBelow() {
        folders["root"] = listOf(pdf("a"), folder("1"), other("map"))
        folders["1"] = listOf(folder("2"))
        folders["2"] = listOf(pdf("b"))
        val expected = listOf(
            BookFile("content://a", "a.pdf", "Books", 7, 8), BookFile("content://b", "b.pdf", "Folder 2", 7, 8),
        )
        assertEquals(expected, walk())
    }

    @Test
    fun aFolderBelowThatCannotBeListedIsLeftOut() {
        folders["root"] = listOf(folder("closed"), pdf("a"))
        assertEquals(listOf("a.pdf"), walk().map { it.name })
    }

    @Test
    fun theChosenFolderItselfHasToBeThere() {
        assertFailsWith<IOException> { walk() }
        folders["root"] = emptyList()
        assertEquals(emptyList(), walk())
    }

    @Test
    fun foldersInACircleAreSeenOnce() {
        folders["root"] = listOf(folder("1"), folder("1"))
        folders["1"] = listOf(folder("root"), pdf("a"))
        assertEquals(1, walk().size)
        assertEquals(listOf("root", "1"), asked)
    }

    @Test
    fun tooMuchInAFolderEndsTheWalk() {
        folders["root"] = listOf(folder("1"), pdf("a"))
        folders["1"] = listOf(folder("2"), other("b"))
        folders["2"] = emptyList()
        val enough = WalkLimits(depth = 2, folders = 3, entries = 4)
        assertEquals(1, walk(enough).size)
        for (less in listOf(enough.copy(depth = 1), enough.copy(folders = 2), enough.copy(entries = 3))) {
            assertFailsWith<IOException>("$less") { walk(less) }
        }
    }

    /** It isn't left out as one that can't be listed: its books would be missing without a word. */
    @Test
    fun aFolderBelowWithTooMuchInItEndsTheWalkToo() {
        folders["root"] = listOf(folder("full"))
        folders["full"] = List(1_000) { pdf("$it") }
        assertEquals(1_000, walk(WalkLimits(entries = 1_001)).size)
        assertFailsWith<IOException> { walk(WalkLimits(entries = 1_000)) }
        assertFailsWith<IOException> { walk(WalkLimits(entries = 5)) }
    }
}
