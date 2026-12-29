package io.github.scooper4711.fieldguide.pdf

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The two processes together, on a device: what `BookReaderTest` can't see on the JDK. */
@RunWith(AndroidJUnit4::class)
class BookOpenerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.filesDir, "test-book.pdf")
    private val heard = mutableListOf<Pair<Int, Int>>()

    private inner class Watch(private val cancelAt: Int = Int.MAX_VALUE) : ReadingWatch {
        override val isCanceled get() = heard.size >= cancelAt
        override fun onPage(number: Int, count: Int) {
            heard += number to count
        }
    }

    @AfterTest
    fun removeTheBook() {
        file.delete()
    }

    private fun makeBook(pages: Int, prepare: (PDDocument) -> Unit = {}) {
        PDFBoxResourceLoader.init(context)
        PDDocument().use { document ->
            repeat(pages) { index ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 9f)
                    content.newLineAtOffset(72f, 600f)
                    content.showText("The keeper counts to ${index + 1}")
                    content.endText()
                }
            }
            prepare(document)
            document.save(file)
        }
    }

    private fun read(limitMillis: Long = 60_000, watch: ReadingWatch = Watch()): Reading =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            .use { BookOpener(context, limitMillis).read(it, watch) }

    @Test
    fun readsABookInTheOtherProcess() {
        makeBook(pages = 3)
        val reading = read()
        assertEquals(Verdict.READ, reading.verdict)
        assertEquals(List(3) { "The keeper counts to ${it + 1}" }, reading.pages.map { it.lines.single().text })
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), heard)
    }

    @Test
    fun readsOneBookAfterAnother() {
        makeBook(pages = 1)
        repeat(3) { assertEquals(Verdict.READ, read().verdict) }
    }

    @Test
    fun tellsAProtectedBookFromABrokenOne() {
        makeBook(pages = 1) { it.protect(StandardProtectionPolicy("owner", "reader", AccessPermission())) }
        assertEquals(Verdict.PROTECTED, read().verdict)
        file.writeText("Not a PDF at all")
        assertEquals(Verdict.BROKEN, read().verdict)
    }

    @Test
    fun aReaderThatRunsOutOfTimeStopsAndTheNextOneWorks() {
        makeBook(pages = 300)
        val late = read(limitMillis = 1)
        assertEquals(Verdict.NOT_THIS_TIME, late.verdict)
        assertTrue(late.pages.isEmpty())
        assertEquals(Verdict.READ, read().verdict)
    }

    @Test
    fun aCanceledBookGivesNothing() {
        makeBook(pages = 300)
        val canceled = read(watch = Watch(cancelAt = 1))
        assertTrue(heard.isNotEmpty(), "canceled before it started")
        assertEquals(Verdict.NOT_THIS_TIME, canceled.verdict)
        assertTrue(canceled.pages.isEmpty())
    }

    @Test
    fun aPipeIsNoBook() {
        val (book, other) = ParcelFileDescriptor.createPipe()
        other.close()
        val reading = book.use { BookOpener(context, limitMillis = 60_000).read(it, Watch()) }
        assertEquals(Verdict.NOT_THIS_TIME, reading.verdict)
    }

    @Test
    fun leavesNoScratchFileBehind() {
        makeBook(pages = 1)
        File(context.cacheDir, "pdf-scratch-left-behind.tmp").writeText("An app that was killed")
        assertEquals(Verdict.READ, read().verdict)
        assertEquals(emptyList(), context.cacheDir.list().orEmpty().filter { it.startsWith("pdf-scratch") })
    }

    @Test
    fun theLibraryForCertificatesIsLeftOut() {
        assertFailsWith<ClassNotFoundException> { Class.forName("org.bouncycastle.jce.provider.BouncyCastleProvider") }
    }
}
