package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookTaskTest {
    private val sent = ByteArrayOutputStream()
    private val closed = CountDownLatch(1)

    private inner class Order(
        override val limitMillis: Long = 60_000, private val hasBook: Boolean = true,
    ) : ReaderOrder {
        override fun openPages() = object : OutputStream() {
            override fun write(byte: Int) = sent.write(byte)
            override fun close() = closed.countDown()
        }
        override fun openBook() = if (hasBook) MemoryFile(book()) else throw IOException("no file for book")
        override fun openScratch() = MemoryFile()
    }

    private fun book() = ByteArrayOutputStream().also { bytes ->
        PDDocument().use { document ->
            repeat(2) { document.addPage(PDPage()) }
            document.documentInformation.setCustomMetadataValue("ModDate", "D:20260301083015Z")
            document.save(bytes)
        }
    }.toByteArray()

    private fun reading() = PageReader(sent.toByteArray().inputStream()).reading { _, _ -> }

    @Test
    fun sendsThePagesTheVerdictAndTheDateAndClosesThePipe() {
        var deaths = 0
        BookTask(Order()) { deaths++ }.start()
        assertTrue(closed.await(30, TimeUnit.SECONDS))
        assertEquals(Verdict.READ to 2, reading().let { it.verdict to it.pages.size })
        assertEquals(Instant.parse("2026-03-01T08:30:15Z"), reading().modified)
        assertEquals(0, deaths)
    }

    @Test
    fun aFileThatIsNoneEndsInNoVerdict() {
        BookTask(Order(hasBook = false)) {}.read()
        assertEquals(0, closed.count)
        assertEquals(0, sent.size())
    }

    @Test
    fun diesAtTheLimit() {
        val died = CountDownLatch(1)
        BookTask(Order(limitMillis = 1)) { died.countDown() }.start()
        assertTrue(died.await(30, TimeUnit.SECONDS))
    }
}
