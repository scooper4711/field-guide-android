package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import java.time.Instant

/**
 * What one book gave, and which PDF of it: Field Guide's `BookLore`, without where the PDF is.
 *
 * @property title the book's published title, as Foundry credits it
 * @property sourceDigest the PDF's SHA-256, in hexadecimal: the same for everyone who has this printing
 * @property edition when the PDF was last modified, by its own metadata: a reissue with errata has a later date
 * @property deities what the book gives each deity, by entry ID
 * @property creatures what it gives each creature it prints, by the match key of its name
 * @property details what it gives each ancestry and class it introduces, by the match key of its name
 */
data class BookLore(
    val title: String,
    val sourceDigest: String,
    val edition: Edition,
    val readerVersion: Int,
    val importedAt: Instant,
    val deities: Map<String, DeityLore> = emptyMap(),
    val creatures: Map<String, CreatureLore> = emptyMap(),
    val details: Map<String, DetailsLore> = emptyMap(),
)

/**
 * One reading of a book: its lore, who read it, and what it was asked for.
 *
 * @property reader which program's rules read it; their versions are compared only with each other
 * @property asked the digest of the names the reader looked for in this book: other names give other lore
 * @property catalog the build number of the catalog those names came from
 */
data class Reading(val book: BookLore, val reader: String, val asked: String, val catalog: Int) {
    val name: ReadingName = ReadingName(
        book = ReadingName.bookKey(book.title),
        sourceDigest = book.sourceDigest,
        edition = book.edition,
        reader = reader,
        readerVersion = book.readerVersion,
        asked = asked,
        catalog = catalog,
    )
}
