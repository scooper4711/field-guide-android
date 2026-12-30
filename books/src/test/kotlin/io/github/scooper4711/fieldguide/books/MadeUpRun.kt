package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/** A run over PDFs that don't exist. What happens in the middle of it is up to the test: nothing waits for a clock. */
class MadeUpRun(val folder: File) : BookPages {
    /** What each file holds: its bytes are its name. A file that isn't here is gone. */
    val files = mutableMapOf<String, BookFile>()
    val pagesOf = mutableMapOf<String, (PagesWatch) -> PagesRead>()
    val rulesOf = mutableMapOf<String, () -> BookAnswer>()
    var onOpen: (BookFile) -> Unit = {}
    var streamOf: (BookFile) -> InputStream = { "${it.name} ${it.size} ${it.modified}".byteInputStream() }

    /** The order for each time limit that was started, whether or not it was closed since. */
    val limits = mutableListOf<() -> Unit>()

    /** What was done, in order: "open", "pages" and "rules" with the file's address. */
    val done = mutableListOf<String>()
    val shown = mutableListOf<String>()
    var lore = LoreFolder(folder)
    private var current = ""
    lateinit var run: BookRun
        private set
    lateinit var asking: Asking
        private set

    init {
        restart()
    }

    /** The app as it is after its next start. */
    fun restart() {
        lore = LoreFolder(folder)
        nextRun()
    }

    fun nextRun() {
        val limit = TimeLimit { isUp ->
            limits += isUp
            Closeable { }
        }
        asking = Asking(MadeUpList.list, LoreSubjects(mapOf(MadeUpList.LAMP to "Lamp")), CATALOG) { _, _ ->
            done += "rules $current"
            rulesOf[current]?.invoke() ?: gaveLore
        }
        run = BookRun(lore, asking, this, limit)
    }

    fun put(name: String, folder: String = "", size: Long = 100, modified: Long = 1): BookFile =
        BookFile("content://$folder/$name", name, folder, size, modified).also { files[it.address] = it }

    fun readFolder(): RunResult = run.readFolder(files.values.toList(), Watch())

    fun readChosen(vararg chosen: BookFile): RunResult = run.readChosen(chosen.toList(), Watch())

    /** Android's calls can fail on a thread that is interrupted. */
    override fun now(file: BookFile): BookFile? =
        if (Thread.currentThread().isInterrupted) null else files[file.address]

    override fun open(file: BookFile): InputStream {
        done += "open ${file.name}"
        onOpen(file)
        val there = files[file.address] ?: throw IOException("gone")
        return streamOf(there)
    }

    override fun read(file: BookFile, watch: PagesWatch): PagesRead {
        done += "pages ${file.name}"
        current = file.name
        watch.onPage(1, 1)
        return pagesOf[file.name]?.invoke(watch) ?: pages
    }

    private inner class Watch : RunWatch {
        override fun onBook(title: String, number: Int, count: Int) {
            shown += "$title $number/$count"
        }

        override fun onPage(number: Int, count: Int) {
            shown += "page $number/$count"
        }
    }

    companion object {
        const val CATALOG = 750
        private val blank: List<TextPage> = listOf(page(text("The lamp is lit.", 80, 700)))
        val pages = PagesRead.Pages(blank, Instant.parse("2026-03-01T08:30:00Z"))
        val gaveLore =
            BookAnswer(Verdict.GaveLore, creatures = mapOf("tinmouse" to CreatureLore(listOf("It squeaks."))))
    }
}
