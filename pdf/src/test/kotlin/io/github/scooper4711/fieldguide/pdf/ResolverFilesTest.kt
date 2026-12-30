package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.database.Cursor
import android.os.OperationCanceledException
import android.provider.DocumentsContract.Document
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/** On the JDK every call into Android gives nothing, as an app does that can't find its file. */
class ResolverFilesTest {
    private val files = ResolverFiles(object : ContentResolver(null) {})

    /** An answer of one row, or of none, with its columns in the order given. */
    private fun answer(vararg row: Pair<String, Long?>, hasRow: Boolean = true) = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(Cursor::class.java),
    ) { _, method, arguments ->
        when (method.name) {
            "moveToFirst" -> hasRow
            "getColumnIndex" -> row.indexOfFirst { it.first == arguments[0] }
            "isNull" -> row[arguments[0] as Int].second == null
            "getLong" -> row[arguments[0] as Int].second
            else -> error(method.name)
        }
    } as Cursor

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
        val size = Document.COLUMN_SIZE to 7L
        val modified = Document.COLUMN_LAST_MODIFIED to 8L
        assertEquals(FileFacts(7, 8), factsIn(answer(size, modified)))
        assertEquals(FileFacts(7, 8), factsIn(answer("document_id" to 3, modified, size)))
        assertEquals(FileFacts(7, 0), factsIn(answer(size)))
        assertEquals(FileFacts(0, 0), factsIn(answer(size.first to null, modified.first to null)))
        assertFailsWith<IOException> { factsIn(answer(size, modified, hasRow = false)) }
    }
}
