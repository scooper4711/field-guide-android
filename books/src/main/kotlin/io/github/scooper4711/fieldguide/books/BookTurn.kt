package io.github.scooper4711.fieldguide.books

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/** What every book's turn needs. */
internal class TurnTools(
    val notebook: LoreNotebook, val asking: Asking, val pages: BookPages, val limit: TimeLimit, val stop: RunStop,
)

/**
 * One book's turn in a run: from its file to what is remembered of it. Before the pages are asked for, a try is noted,
 * since a book can bring down the whole app: then the try is all that is left of it. Any other end but a failure takes
 * the try away.
 */
internal class BookTurn(
    private val planned: PlannedBook, private val tools: TurnTools, private val watch: RunWatch,
) {
    private val file = planned.file
    private val notebook = tools.notebook
    private val stop = tools.stop

    @Throws(RunEnded::class)
    fun take(): Outcome {
        val digest = digest()
        stop.endIfStopped()
        if (digest == null) return Outcome.Unreachable
        return if (isHeld(digest)) answered(digest, planned.asked, Verdict.GaveLore) else tried(digest)
    }

    /** The PDF's digest, or null when the file can't be read. It takes as long as reading the whole file. */
    private fun digest(): String? {
        val looked = notebook.notes().looked[file.address]
        if (looked != null && looked.isOf(file)) return looked.sourceDigest
        return try {
            StoppableStream(tools.pages.open(file), stop).use(Digest::of)
        } catch (_: IOException) {
            null
        }
    }

    /** Whether this very PDF's answer to these questions is here already, perhaps from another device. */
    private fun isHeld(digest: String): Boolean {
        val held = planned.book?.let(notebook::held) ?: return false
        return held.sourceDigest == digest && held.asked == planned.asked && held.reader == Asking.READER &&
            held.readerVersion >= BookAnswer.RULES_VERSION
    }

    private fun tried(digest: String): Outcome {
        val before = notebook.notes().tries[file.address]?.takeIf { it.isOf(file, planned.asked) }
        val none = Tries(file.size, file.modified, BookAnswer.RULES_VERSION, planned.asked, 0)
        notebook.noteTries(file.address, (before ?: none).let { it.copy(count = it.count + 1) })
        try {
            val outcome = outcome(digest)
            if (outcome is Outcome.Failed || outcome is Outcome.Answered) return outcome
            notebook.noteTries(file.address, before)
            return outcome
        } catch (ended: RunEnded) {
            takeBack(before)
            throw ended
        }
    }

    private fun takeBack(before: Tries?) {
        try {
            notebook.noteTries(file.address, before)
        } catch (_: RunEnded) {
            // The run is ending already. At worst this book comes last in the next one.
        }
    }

    /** An answer about the book counts even when the run was stopped meanwhile; a failure then says nothing. */
    private fun outcome(digest: String): Outcome {
        val read = tools.pages.read(file, PagesOfRun(watch, stop))
        stop.takeInterruption()
        if (read == PagesRead.Failed) stop.endIfStopped()
        return when (read) {
            is PagesRead.Pages -> change() ?: ruled(digest, read)
            is PagesRead.Refused -> change() ?: answered(digest, planned.asked, read.verdict)
            is PagesRead.NoRoom -> Outcome.NoRoom(read.needed)
            PagesRead.Unreachable -> Outcome.Unreachable
            PagesRead.Failed -> Outcome.Failed
        }
    }

    /** What happened to the file since the run began, or null for nothing. */
    private fun change(): Outcome? {
        val now = tools.pages.now(file) ?: return Outcome.Unreachable
        return if (now.size == file.size && now.modified == file.modified) null else Outcome.Changed
    }

    private fun ruled(digest: String, read: PagesRead.Pages): Outcome {
        val answer = stop.during(this) {
            tools.limit.start { stop.timeIsUp(this) }.use { RuledBook.of(planned, tools.asking, read.pages) }
        }
        if (answer == null) {
            val tries = Tries(file.size, file.modified, BookAnswer.RULES_VERSION, planned.asked, Tries.MOST)
            notebook.noteTries(file.address, tries)
            return Outcome.Failed
        }
        val questions = answer.questions ?: return Outcome.UnknownBook
        return answered(digest, questions.asked, kept(answer, digest, read.modified))
    }

    private fun kept(ruled: RuledBook, digest: String, modified: Instant?): Verdict {
        if (ruled.answer.verdict != Verdict.GaveLore) return ruled.answer.verdict
        return try {
            notebook.keep(ruled.reading(digest, modified, tools.asking.catalog))
            Verdict.GaveLore
        } catch (_: TooMuchLore) {
            Verdict.CannotBeRead
        }
    }

    private fun answered(digest: String, asked: String, verdict: Verdict): Outcome {
        val looked = LookedAt(file.size, file.modified, digest, BookAnswer.RULES_VERSION, asked, verdict)
        notebook.remember(file.address, looked)
        return Outcome.Answered(verdict)
    }
}

private class PagesOfRun(private val watch: RunWatch, private val stop: RunStop) : PagesWatch {
    override val isCanceled get() = stop.isCanceled

    override fun onPage(number: Int, count: Int) = watch.onPage(number, count)
}

/** A file that stops giving bytes when the run is canceled. */
private class StoppableStream(stream: InputStream, private val stop: RunStop) : FilterInputStream(stream) {
    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        if (stop.isCanceled) throw IOException("reading a PDF: canceled")
        return super.read(bytes, offset, length)
    }
}
