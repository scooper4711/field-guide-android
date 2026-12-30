package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookAnswer
import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookPages
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.PagesRead
import io.github.scooper4711.fieldguide.books.PagesWatch
import io.github.scooper4711.fieldguide.books.Sourcebook
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.books.TimeLimit
import io.github.scooper4711.fieldguide.books.Verdict
import io.github.scooper4711.fieldguide.lore.CreatureLore
import java.io.Closeable
import java.io.File
import java.io.IOException

/** The user's books without Android: PDFs that don't exist, in folders that don't either. */
class MadeUpBooks(root: File) : BookFolders, BookPages {
    val loreFolder = File(root, "lore")
    val lore = LoreFolder(loreFolder)
    var turnSyncOff = {}

    /** The PDFs in each folder; one that isn't here can't be opened. */
    val folders = mutableMapOf<String, List<BookFile>>()

    /** What happens while a PDF is read, by its name. Without anything it gives lore. */
    val reading = mutableMapOf<String, (PagesWatch) -> PagesRead>()
    val read = mutableListOf<String>()
    val letGo = mutableListOf<String>()
    var starts = 0
    var knowledge: () -> BookKnowledge = {
        val books = listOf("Teapot Core", "Kettle Book", "Old Lamps").map(::Sourcebook)
        BookKnowledge(SourcebookList(books), BookSubjects(), 1) { _, _ ->
            BookAnswer(Verdict.GaveLore, creatures = mapOf("tinmouse" to CreatureLore(listOf("It squeaks."))))
        }
    }

    fun sourcebooks() = Sourcebooks(
        BookTools(lore, this, this, { Closeable { } }, { knowledge() }, { turnSyncOff() }, startWork = { starts += 1 }),
    )

    fun pdf(name: String) = BookFile("content://$name", "$name.pdf", size = 1, modified = 1)

    override fun name(address: String): String? = address.takeIf(folders::containsKey)

    override fun pdfs(address: String): List<BookFile> = folders[address] ?: throw IOException("gone")

    override fun letGo(address: String) {
        letGo += address
    }

    override fun now(file: BookFile): BookFile = file

    override fun open(file: BookFile) = file.name.byteInputStream()

    override fun read(file: BookFile, watch: PagesWatch): PagesRead {
        read += file.name
        watch.onPage(1, 2)
        return reading[file.name]?.invoke(watch) ?: PagesRead.Pages(emptyList(), null)
    }
}
