package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.os.OperationCanceledException
import android.provider.DocumentsContract.Document
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/** On the JDK every call into Android gives nothing, as an app does that can't find its file. */
class ResolverFilesTest {
    private val files = ResolverFiles(object : ContentResolver(null) {})

    @Test
    fun anAppThatGivesNothingHasNoFile() {
        for (ask in listOf(files::facts, files::stream, files::open)) {
            assertFailsWith<IOException> { ask("content://gone") }
        }
    }

    @Test
    fun whateverTheOtherAppThrowsIsAFileThatCannotBeOpened() {
        val failures = listOf(
            SecurityException("no permission"), IllegalArgumentException("Failed to determine"),
            IllegalStateException("closed"), UnsupportedOperationException("not here"), OperationCanceledException(),
        )
        for (failure in failures) {
            assertSame(failure, assertFailsWith<IOException> { provided<String> { throw failure } }.cause)
        }
        assertEquals("a file", provided { "a file" })
    }

    @Test
    fun theFactsAreTheSizeAndTheDateInAnyOrder() {
        val size = Document.COLUMN_SIZE
        val modified = Document.COLUMN_LAST_MODIFIED
        assertEquals(FileFacts(7, 8), factsIn(answer(listOf(size, modified), listOf(7L, 8L))))
        assertEquals(FileFacts(7, 8), factsIn(answer(listOf("document_id", modified, size), listOf("3", 8L, 7L))))
        assertEquals(FileFacts(7, 0), factsIn(answer(listOf(size), listOf(7L))))
        assertEquals(FileFacts(0, 0), factsIn(answer(listOf(size, modified), listOf(null, null))))
        assertFailsWith<IOException> { factsIn(answer(listOf(size, modified))) }
    }
}
