package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import io.github.scooper4711.fieldguide.lore.ReadingStopped
import io.github.scooper4711.fieldguide.lore.TextLine
import io.github.scooper4711.fieldguide.lore.TextPage
import java.util.Timer
import kotlin.concurrent.schedule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Books made to keep a rule busy, as large as the page stream lets through: each can be stopped at any time. */
class WorstBooksTest {
    private val everything = DeityQuestion("Lamp", isAskedStats = true, isAskedProse = true, isAskedIntercession = true)
    private val questions = BookQuestions(
        deities = (1..478).associate { "deity$it" to everything.copy(name = "Teapot Number $it") } +
            ("lamp" to everything),
        details = (1..150).associate { "class$it" to "Potter $it" } + ("potter" to "Potter"),
        wantsCreatures = true,
    )

    private fun row(line: Int) = 700 - line % PAGE_LINES * 0.1

    private fun book(lines: List<TextLine>) =
        lines.chunked(PAGE_LINES).map { TextPage(Box(0.0, 0.0, 612.0, 792.0), it) }

    private fun lines(make: (Int) -> TextLine) = book(List(LINES, make))

    private fun family(introduction: List<String>, creatures: Int): List<TextPage> {
        val prose = introduction.mapIndexed { line, words -> text(words, 80, row(line + 1)) }
        val mice = List(creatures) { mouse ->
            val line = prose.size + 1 + mouse * 2
            val name = "Tin Mouse$mouse"
            // Below the prose and as tall as each other: a page is read by the lines' tops.
            listOf(
                bold(name, 80, row(line) - 10, 13), bold("${name.uppercase()} CREATURE 1", 80, row(line + 1) - 10, 13),
            )
        }
        return book(listOf(bold("Mice", 80, row(0), 17)) + prose + mice.flatten())
    }

    /** Labels far apart above words that leave a gap between any two, `rows` lines of them. */
    private fun table(rows: Int, count: Int = 2, width: Int = WORDS * 9): List<TextPage> {
        val labels = List(count) { bold(if (it == 0) "DEITY" else "LABEL", it * width / count, 20_000, 1) }
        val words = List(WORDS - count) { text("w", it * 9, 19_000 - it % rows * 3, 1) }
        return List(LINES / WORDS) { TextPage(Box(0.0, 0.0, 612.0, 792.0), emptyList(), labels + words) }
    }

    private val books: Map<String, List<TextPage>> = mapOf(
        "plain words" to lines { text("Plain words fill the page.", 80, row(it)) },
        "one long write-up" to lines {
            if (it == 0) bold("LAMP", 80, 710, 30) else text("Plain words.", 80 + it % 2, row(it))
        },
        "one sentence without an end" to lines {
            if (it == 0) bold("LAMP", 80, 710, 30) else text("plain words", 80 + it % 2 * 5, row(it))
        },
        "prose before a stat line" to lines {
            when (it) {
                0 -> bold("LAMP", 80, 710, 30)
                LINES - 1 -> stat("Edicts", "trim", 80, 100)
                else -> text("Plain words fill the page", 80, row(it))
            }
        },
        "headings only" to lines {
            if (it % 2 == 0) bold("SOME HEADING", 80, row(it), 30) else text("words", 80, row(it))
        },
        "one title again and again" to lines {
            if (it % 2 == 0) bold("POTTER", 80, row(it), 26) else text("Plain words.", 80, row(it))
        },
        "a family of many" to family(List(900) { "Mice fill the page." }, LINES / 2 - 500),
        "stat blocks without a heading" to lines { bold("TIN MOUSE CREATURE 1", 80, row(it), 13) },
        "columns everywhere" to lines { text("Plain words.", 200 + it % 200, row(it)) },
        "long lines" to book(List(200) { text("Mice fill the page. ".repeat(4_900), 80, row(it)) }),
        "tables of one line" to table(rows = 1),
        "tables of many lines" to table(rows = 5_000),
        "tables of labels" to table(rows = 1, count = WORDS),
        "tables of one long label" to table(rows = 1, count = WORDS, width = WORDS * 3),
    )

    /** How long reading goes on after it was stopped at `millis`; null when it was done before. */
    private fun delay(pages: List<TextPage>, millis: Long): Long? {
        val reader = Thread.currentThread()
        val timer = Timer(true)
        var stopped = 0L
        var isRead = false
        timer.schedule(millis) {
            synchronized(timer) {
                if (isRead) return@synchronized
                stopped = System.nanoTime()
                reader.interrupt()
            }
        }
        return try {
            BookAnswer.of(questions, pages)
            null
        } catch (_: ReadingStopped) {
            (System.nanoTime() - stopped) / 1_000_000
        } finally {
            // A stop that comes too late must not reach the next book.
            synchronized(timer) { isRead = true }
            timer.cancel()
            Thread.interrupted()
        }
    }

    /** The most a rule may go on is a few times what reading a book of plain words takes on this machine. */
    @Test
    fun everyBookCanBeStoppedAtAnyTime() {
        val plain = books.getValue("plain words")
        BookAnswer.of(questions, plain)
        val start = System.nanoTime()
        BookAnswer.of(questions, plain)
        val most = MARGIN * (System.nanoTime() - start) / 1_000_000
        println("Stopped after ms: a rule may go on for $most")
        for ((name, pages) in books) {
            val delays = STOPS.map { it to delay(pages, it) }
            println("Stopped after ms, and gone on for ms: $name $delays")
            assertTrue(delays.all { (_, delay) -> delay == null || delay < most }, "$name $delays")
        }
    }

    @Test
    fun whatAFamilysCreaturesShareIsOneText() {
        val answer = BookAnswer.of(questions, family(List(300) { "Mice fill the page. ".repeat(10) }, creatures = 300))
        assertEquals(300, answer.creatures.size)
        val shared = answer.creatures.values.map { it.familyParagraphs }
        shared.forEach { assertSame(shared.first(), it) }
        assertTrue(shared.first().sumOf { it.length } > 50_000)
        val book = Samples.book.copy(creatures = answer.creatures)
        assertFailsWith<TooMuchLore> { ReadingFormat.bytes(Samples.reading.copy(book = book)) }
    }

    @Test
    fun whatCreaturesUnderOneHeadingShareIsOneText() {
        val prose = List(100) { text("Mice fill the page.", 80, row(it + 1)) }
        val blocks = List(100) {
            val words = if (it % 2 == 0) "MOUSE NUMBER$it CREATURE 1" else "Perception +12"
            bold(words, 80, row(it + 101) - 10, 12)
        }
        val answer = BookAnswer.of(questions, book(listOf(bold("Tin Mice", 80, row(0), 17)) + prose + blocks))
        assertEquals(50, answer.creatures.size)
        val shared = answer.creatures.values.map { it.paragraphs }
        assertTrue(shared.first().isNotEmpty())
        shared.forEach { assertSame(shared.first(), it) }
    }

    @Test
    fun aNoticeOfSpacesIsReadAtOnce() {
        val spaces = "Lamps" + " ".repeat(90_000) + "x"
        val notice = book(List(50) { text("$spaces \u00A9 2026, Paizo Inc.", 80, row(it)) })
        val start = System.nanoTime()
        assertEquals(null, BookNotice.book(notice, MadeUpList.list))
        assertTrue(System.nanoTime() - start < 10_000_000_000)
    }

    private companion object {
        const val PAGE_LINES = 5_000
        const val LINES = 100_000
        const val WORDS = 10_000
        const val MARGIN = 4
        val STOPS = listOf(50L, 200L, 500L, 1_000L, 2_000L, 3_000L)
    }
}
