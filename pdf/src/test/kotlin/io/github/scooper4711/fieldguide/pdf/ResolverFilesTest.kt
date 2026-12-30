package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.database.Cursor
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** On the JDK every call into Android gives nothing, as an app does that can't find its file. */
class ResolverFilesTest {
    private val files = ResolverFiles(object : ContentResolver(null) {})

    private fun row(vararg values: Long?) = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(Cursor::class.java),
    ) { _, method, arguments ->
        when (method.name) {
            "moveToFirst" -> values.isNotEmpty()
            "isNull" -> values[arguments[0] as Int] == null
            "getLong" -> values[arguments[0] as Int]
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
    fun aPermissionThatIsGoneIsAFileThatCannotBeOpened() {
        val failure = assertFailsWith<IOException> { provided<String> { throw SecurityException("no") } }
        assertIs<SecurityException>(failure.cause)
        assertFailsWith<IllegalStateException>("a bug of ours") { provided<String> { error("a bug") } }
        assertEquals("a file", provided { "a file" })
    }

    @Test
    fun theFactsAreTheSizeAndTheDate() {
        assertEquals(FileFacts(7, 8), factsIn(row(7, 8)))
        assertEquals(FileFacts(0, 0), factsIn(row(null, null)))
        assertFailsWith<IOException> { factsIn(row()) }
    }
}
