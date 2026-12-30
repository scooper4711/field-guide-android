package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.provider.DocumentsContract.Document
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
        listedIn(answer(columns, listOf(8L, type, "1", name, 7L))).single().kind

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
    fun whatTheOtherAppDoesNotSayIsLeftOut() {
        val rows = answer(columns, listOf(8L, null, null, "No ID.pdf", 7L), listOf(null, null, "2", null, null))
        assertEquals(listOf(Listed("2", "", Listed.Kind.OTHER, FileFacts(0, 0))), listedIn(rows))
        assertEquals(emptyList(), listedIn(answer(listOf("else"), listOf("a"))))
    }

    /** Or every book would look changed right after it was read. */
    @Test
    fun aListedFileHasTheFactsItHasWhenAskedForAlone() {
        for (row in listOf(listOf(8L, null, "1", "a.pdf", 7L), listOf(null, null, "1", "a.pdf", null))) {
            assertEquals(factsIn(answer(columns, row)), listedIn(answer(columns, row)).single().facts)
        }
    }
}
