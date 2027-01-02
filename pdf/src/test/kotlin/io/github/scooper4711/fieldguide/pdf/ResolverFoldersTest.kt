package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.provider.DocumentsContract.Document
import io.github.scooper4711.fieldguide.books.BookFile
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** On the JDK every call into Android gives nothing, as an app does that can't find its folder. */
class ResolverFoldersTest {
    private val folders = ResolverFolders(object : ContentResolver(null) {})
    private val columns = listOf(
        Document.COLUMN_LAST_MODIFIED, Document.COLUMN_MIME_TYPE, Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE,
    )

    private fun kind(name: String, type: String?) =
        listedIn(answer(columns, listOf(8L, type, "1", name, 7L)), most = 9).single().kind

    @Test
    fun aFolderThatIsGoneCannotBeListedAndHasNoName() {
        assertFailsWith<IOException> { folders.pdfs("content://gone") }
        assertNull(folders.name("content://gone"))
        folders.letGo("content://gone")
    }

    @Test
    fun aPdfIsOneByItsTypeOrByItsName() {
        assertEquals(Listed.Kind.PDF, kind("Kettle Book", "application/pdf"))
        assertEquals(Listed.Kind.PDF, kind("Kettle Book.PDF", "application/octet-stream"))
        assertEquals(Listed.Kind.PDF, kind("Kettle Book.pdf", null))
        assertEquals(Listed.Kind.OTHER, kind("Kettle Map.jpg", "image/jpeg"))
        assertEquals(Listed.Kind.FOLDER, kind("Kettles.pdf", Document.MIME_TYPE_DIR))
    }

    @Test
    fun oneWithoutAnIdOrANameIsNoPdf() {
        val rows = answer(columns, listOf(8L, null, null, "No ID.pdf", 7L), listOf(null, null, "2", null, null))
        val expected = listOf(
            Listed("", "No ID.pdf", Listed.Kind.OTHER, FileFacts(7, 8)),
            Listed("2", "", Listed.Kind.OTHER, FileFacts(0, 0)),
        )
        assertEquals(expected, listedIn(rows, most = 9))
        val nothing = answer(listOf("else"), listOf("a"))
        assertEquals(listOf(Listed("", "", Listed.Kind.OTHER, FileFacts(0, 0))), listedIn(nothing, most = 9))
    }

    @Test
    fun aPickedPdfKeepsItsAddressAndIsRefusedWhenItIsGone() {
        val listed = listedIn(answer(columns, listOf(8L, "application/pdf", "1", "Kettle Book.pdf", 7L)), most = 1)
        val book = BookFile("content://kettle", "Kettle Book.pdf", size = 7, modified = 8)
        assertEquals(book, pickedIn(listed, "content://kettle"))
        assertFailsWith<IOException> { folders.file("content://gone") }
    }

    @Test
    fun aDeletedFolderIsNotAnEmptyOne() {
        val folder = Listed("1", "Books", Listed.Kind.FOLDER, FileFacts(0, 8))
        assertEquals(folder, folderIn(listOf(folder)))
        for (gone in listOf(emptyList(), listOf(folder.copy(kind = Listed.Kind.OTHER)))) {
            assertFailsWith<IOException> { folderIn(gone) }
        }
    }

    @Test
    fun noMoreRowsAreReadThanAskedFor() {
        val rows = List(5) { listOf(8L, null, null, "$it.pdf", 7L) }.toTypedArray()
        assertEquals(listOf("0.pdf", "1.pdf"), listedIn(answer(columns, *rows), most = 2).map { it.name })
        assertEquals(5, listedIn(answer(columns, *rows), most = 5).size)
    }

    /** Or every book would look changed right after it was read. */
    @Test
    fun aListedFileHasTheFactsItHasWhenAskedForAlone() {
        for (row in listOf(listOf(8L, null, "1", "a.pdf", 7L), listOf(null, null, "1", "a.pdf", null))) {
            assertEquals(factsIn(answer(columns, row)), listedIn(answer(columns, row), most = 1).single().facts)
        }
    }
}
