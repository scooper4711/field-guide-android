package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDFontFactory
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.DeityTable
import io.github.scooper4711.fieldguide.lore.StatLine
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookReaderTest {
    private val pages = mutableListOf<BookPage>()

    /** A book with one line on each page, 72 points from the left and 600 from the foot. */
    private fun book(vararg lines: String, prepare: (PDDocument) -> Unit = {}): ByteArray {
        val bytes = ByteArrayOutputStream()
        PDDocument().use { document ->
            for (line in lines) {
                val page = PDPage(PDRectangle(603f, 783f))
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA_BOLD, 9f)
                    content.newLineAtOffset(72f, 600f)
                    content.showText(line)
                    content.endText()
                }
            }
            prepare(document)
            document.save(bytes)
        }
        return bytes.toByteArray()
    }

    private fun read(
        bytes: ByteArray, file: MemoryFile = MemoryFile(bytes, atOnce = PAGE_BYTES), scratch: MemoryFile = MemoryFile(),
        sink: PageSink = PageSink { pages += it },
    ) = BookReader(file, scratch).read(sink)

    @Test
    fun readsEachPagesLinesFromTheFootUp() {
        assertEquals(Verdict.READ, read(book("The keeper", "oils the hinges")))
        assertEquals(listOf("The keeper", "oils the hinges"), pages.map { it.text.lines.single().text })
        assertEquals(listOf(1 to 2, 2 to 2), pages.map { it.number to it.count })
        val page = pages.first().text
        assertEquals(Box(0.0, 0.0, 603.0, 783.0), page.frame)
        val line = page.lines.single()
        assertEquals("Helvetica-Bold", line.runs.single().font)
        assertEquals(9.0, line.size)
        assertEquals(72.0, line.box.left, 0.01)
        assertTrue(line.box.bottom < 600 && line.box.top > 605, "${line.box}")
    }

    /** Drawn a cell at a time, the way a table is: the words keep their places all the way to the rules. */
    @Test
    fun aDeityTableIsReadFromItsWords() {
        val table = book { document ->
            val page = PDPage(PDRectangle(792f, 612f)).also(document::addPage)
            PDPageContentStream(document, page).use { content ->
                fun put(text: String, left: Float, baseline: Float, font: PDType1Font = PDType1Font.HELVETICA) {
                    content.beginText()
                    content.setFont(font, 8f)
                    content.newLineAtOffset(left, baseline)
                    content.showText(text)
                    content.endText()
                }
                for ((label, left) in listOf("DEITY" to 40f, "TITLE" to 130f, "EDICTS" to 270f)) {
                    put(label, left, 560f, PDType1Font.HELVETICA_BOLD)
                }
                put("Teapot*", 36f, 520f)
                put("Keeper of the Shelf", 110f, 520f)
                put("pour gently, never", 230f, 525f)
                put("rattle the lid", 230f, 515f)
            }
        }
        assertEquals(Verdict.READ, read(table))
        val rows = DeityTable(listOf("Teapot")).rows(pages.map { it.text })
        val edicts = StatLine("Edicts", "pour gently, never rattle the lid")
        val lines = listOf(StatLine("Title", "Keeper of the Shelf"), edicts)
        assertEquals(mapOf("Teapot" to lines), rows)
    }

    /** The library passes over a page with nothing drawn on it, without a word. */
    @Test
    fun aBookSaysWhenItWasLastChanged() {
        fun modified(date: String?): Instant? {
            val bytes = book("The keeper") { document ->
                date?.let { document.documentInformation.setCustomMetadataValue("ModDate", it) }
            }
            return BookReader(MemoryFile(bytes), MemoryFile()).also { assertEquals(Verdict.READ, it.read { }) }.modified
        }
        assertEquals(Instant.parse("2026-03-01T08:30:15Z"), modified("D:20260301103015+02'00'"))
        assertEquals(listOf(null, null), listOf(null, "last Tuesday").map(::modified))
    }

    @Test
    fun aBlankPageIsAPageToo() {
        val blanks = book("One", "Two") { document ->
            val (first, second) = document.pages.toList()
            document.pages.insertBefore(PDPage(PDRectangle(400f, 500f)), first)
            document.pages.insertBefore(PDPage(), second)
            document.addPage(PDPage())
        }
        assertEquals(Verdict.READ, read(blanks))
        assertEquals(listOf(null, "One", null, "Two", null), pages.map { it.text.lines.singleOrNull()?.text })
        assertEquals((1..5).map { it to 5 }, pages.map { it.number to it.count })
        assertEquals(Box(0.0, 0.0, 400.0, 500.0), pages.first().text.frame)
    }

    @Test
    fun aBookWithMorePagesThanItSaysIsBroken() {
        val lying = book("One", "Two") { it.pages.cosObject.setInt(COSName.COUNT, 1) }
        assertEquals(Verdict.BROKEN, read(lying))
        assertEquals(1, pages.size)
    }

    @Test
    fun aCropBoxMovesNoLetter() {
        val cropped = book("The lamp") { it.getPage(0).cropBox = PDRectangle(20f, 30f, 500f, 700f) }
        read(book("The lamp"))
        read(cropped)
        val (whole, cut) = pages.map { it.text }
        assertEquals(whole.frame, cut.frame)
        assertEquals(whole.lines.single().box.left, cut.lines.single().box.left, 0.01)
        assertEquals(whole.lines.single().box.bottom, cut.lines.single().box.bottom, 0.01)
    }

    /** A page drawn by `content`, in a font whose first sign is called "f_i" and nowhere said to mean "fi". */
    private fun drawn(content: String) = book("") { document ->
        val encoding = COSDictionary().apply {
            setItem(COSName.TYPE, COSName.ENCODING)
            setItem(COSName.DIFFERENCES, COSArray().apply {
                add(COSInteger.ONE)
                add(COSName.getPDFName("f_i"))
            })
        }
        val font = COSDictionary().apply {
            setItem(COSName.TYPE, COSName.FONT)
            setItem(COSName.SUBTYPE, COSName.TYPE1)
            setName(COSName.BASE_FONT, "Helvetica")
            setItem(COSName.ENCODING, encoding)
        }
        val page = document.getPage(0)
        page.resources.put(COSName.getPDFName("Named"), PDFontFactory.createFont(font))
        page.setContents(PDStream(document, content.byteInputStream()))
    }

    @Test
    fun joinedLettersAreKnownByTheirName() {
        read(drawn("BT /Named 9 Tf 72 600 Td (\u0001nd the lamp) Tj ET"))
        assertEquals("find the lamp", pages.single().text.lines.single().text)
    }

    @Test
    fun aSidewaysLetterIsALineOfItsOwn() {
        read(drawn("BT /Named 9 Tf 72 600 Td (level) Tj 0 1 -1 0 300 400 Tm (I) Tj ET"))
        val (level, sideways) = pages.single().text.lines
        assertEquals("level" to "I", level.text to sideways.text)
        assertEquals(9.0, sideways.box.width)
        assertEquals(300.0, sideways.box.left, 9.0)
    }

    @Test
    fun aBookWithAPasswordIsProtected() {
        val locked = book("Secret") { it.protect(StandardProtectionPolicy("owner", "reader", AccessPermission())) }
        assertEquals(Verdict.PROTECTED, read(locked))
        assertTrue(pages.isEmpty())
    }

    @Test
    fun aBookOnlyItsOwnerCanChangeIsRead() {
        val open = book("Not secret") { it.protect(StandardProtectionPolicy("owner", "", AccessPermission())) }
        assertEquals(Verdict.READ, read(open))
        assertEquals("Not secret", pages.single().text.lines.single().text)
    }

    @Test
    fun whatIsNoPdfIsBroken() {
        assertEquals(Verdict.BROKEN, read("Not a PDF at all".toByteArray()))
        assertEquals(Verdict.BROKEN, read(ByteArray(0)))
    }

    @Test
    fun aFailingDiskIsNeverTheBooksFault() {
        val bytes = book("The keeper")
        val gone = MemoryFile(bytes).apply { isBroken = true }
        assertEquals(Verdict.NOT_THIS_TIME, read(bytes, file = gone))
    }

    /**
     * The library mends a book whose table of contents it can't read, by searching the file for its parts: after a
     * moment without a disk it says that all is well.
     */
    @Test
    fun aDiskThatFailedForAMomentIsRememberedWhenTheLibraryMendsOverIt() {
        val bytes = book(*Array(40) { "The keeper counts to $it" })
        var mended = 0
        for (place in bytes.indices step PAGE_BYTES) {
            pages.clear()
            val away = MemoryFile(bytes, atOnce = PAGE_BYTES).apply { failsOnceAt = place.toLong() }
            assertEquals(Verdict.NOT_THIS_TIME, read(bytes, file = away), "at $place")
            if (pages.size == 40) mended++
        }
        assertTrue(mended > 0, "the library mended none, so this proves less than it says")
    }

    @Test
    fun aBookNobodyWantsAnymoreHasNoVerdictOfItsOwn() {
        assertEquals(Verdict.NOT_THIS_TIME, read(book("One", "Two")) { throw IOException("the pipe is closed") })
    }

    @Test
    fun runningOutOfMemoryIsNotTheBooksFault() {
        assertEquals(Verdict.NOT_THIS_TIME, read(book("One")) { throw OutOfMemoryError() })
    }
}
