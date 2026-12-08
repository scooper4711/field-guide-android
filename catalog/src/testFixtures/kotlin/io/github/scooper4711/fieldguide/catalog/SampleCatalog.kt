package io.github.scooper4711.fieldguide.catalog

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL

/** One row of the importer's `entries` table, with the text its search row holds. */
data class SampleEntry(
    val id: String,
    val category: String,
    val name: String,
    val system: String = "pf2e",
    val level: Int? = null,
    val subtitle: String = "",
    val image: String = "",
    val facets: String = "{}",
    val html: String = "",
    val details: String = "",
    val sortName: String = name,
    val text: String = "",
)

/** One row of the importer's `traits` table. */
data class SampleTrait(val slug: String, val label: String, val html: String, val system: String = "pf2e")

/**
 * Writes a catalog with the importer's schema, using the SQLite the app ships. The tests and the builds without
 * Field Guide's import read it, so it also proves that this SQLite has FTS5.
 */
object SampleCatalog {
    fun write(
        path: String,
        entries: List<SampleEntry> = SampleEntries.all,
        traits: List<SampleTrait> = SampleEntries.traits,
        schemaVersion: Int = Catalog.SCHEMA,
    ) {
        BundledSQLiteDriver().open(path).use { database ->
            schema.forEach(database::execSQL)
            database.execSQL("PRAGMA user_version = $schemaVersion")
            entries.forEachIndexed { index, entry -> database.insert(entry, row = index + 1L) }
            traits.forEach { database.insert(it) }
        }
    }

    private val schema = listOf(
        """
        CREATE TABLE entries (
            id TEXT PRIMARY KEY, system TEXT NOT NULL, category TEXT NOT NULL, name TEXT NOT NULL,
            level INTEGER, subtitle TEXT NOT NULL, image TEXT NOT NULL, facets TEXT NOT NULL, html TEXT NOT NULL,
            details TEXT NOT NULL, sort_name TEXT NOT NULL
        )
        """,
        "CREATE VIRTUAL TABLE search USING fts5(name, text, tokenize = 'unicode61 remove_diacritics 2')",
        """
        CREATE TABLE traits (
            system TEXT NOT NULL, slug TEXT NOT NULL, label TEXT NOT NULL, html TEXT NOT NULL,
            PRIMARY KEY (system, slug)
        )
        """,
    )

    private fun SQLiteConnection.insert(entry: SampleEntry, row: Long) {
        val texts = with(entry) { listOf(id, system, category, name, subtitle, image, facets, html, details, sortName) }
        prepare("INSERT INTO entries VALUES (?1, ?2, ?3, ?4, ?11, ?5, ?6, ?7, ?8, ?9, ?10)").use { statement ->
            texts.forEachIndexed { index, text -> statement.bindText(index + 1, text) }
            if (entry.level == null) statement.bindNull(11) else statement.bindLong(11, entry.level.toLong())
            statement.step()
        }
        prepare("INSERT INTO search (rowid, name, text) VALUES (?, ?, ?)").use { statement ->
            statement.bindLong(1, row)
            statement.bindText(2, entry.name)
            statement.bindText(3, entry.text)
            statement.step()
        }
    }

    private fun SQLiteConnection.insert(trait: SampleTrait) {
        prepare("INSERT INTO traits VALUES (?, ?, ?, ?)").use { statement ->
            listOf(trait.system, trait.slug, trait.label, trait.html)
                .forEachIndexed { index, text -> statement.bindText(index + 1, text) }
            statement.step()
        }
    }
}
