package io.github.scooper4711.fieldguide.catalog

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reading the catalog failed: which read, and why. */
class CatalogException(message: String, cause: Throwable) : Exception(message, cause)

/**
 * The imported entries, read from `catalog.sqlite`, the file Field Guide's importer writes on the Mac.
 *
 * It brings its own SQLite: the catalog's search needs FTS5, which Android's SQLite has on some devices only.
 * One connection serves one caller at a time.
 */
class Catalog(private val path: String) : AutoCloseable {
    private val connection: SQLiteConnection = try {
        BundledSQLiteDriver().open(path, SQLITE_OPEN_READONLY)
    } catch (failure: SQLiteException) {
        throw CatalogException("Opening the catalog at $path failed", failure)
    }

    /** The catalog's schema number, Field Guide's `PRAGMA user_version`: 0 in a catalog imported before it had one. */
    fun schemaVersion(): Int = query("PRAGMA user_version") { it.getLong(0).toInt() }.single()

    /** The categories that have entries in `system`, in `EntryCategory` order. */
    fun categories(system: GameSystem): List<EntryCategory> {
        val found = query("SELECT DISTINCT category FROM entries WHERE system = ?", system.id) {
            EntryCategory.of(it.getText(0))
        }.toSet()
        return EntryCategory.entries.filter(found::contains)
    }

    /** Every entry of a category, by name; a guide page comes where its entry or the top of the list puts it. */
    fun summaries(category: EntryCategory, system: GameSystem): List<EntrySummary> =
        summaries("system = ? AND category = ?", system.id, category.id)

    /** Every entry of every category of `system`, by name. */
    fun summaries(system: GameSystem): List<EntrySummary> = summaries("system = ?", system.id)

    /** The entry's page body as HTML, or null when there is no such entry. */
    fun page(id: String): EntryPage? =
        query("SELECT name, system, html, details, category, level, facets FROM entries WHERE id = ?", id) { row ->
            val system = GameSystem.of(row.getText(1)) ?: GameSystem.PATHFINDER
            EntryPage(id, name = row.getText(0), system, html = row.getText(2), details = row.getText(3),
                      category = EntryCategory.of(row.getText(4)),
                      level = if (row.isNull(5)) null else row.getLong(5).toInt(),
                      source = facets(row.getText(6))[Facet.SOURCE]?.firstOrNull().orEmpty())
        }.firstOrNull()

    /** The category an entry is listed in, or null when there is no such entry. */
    fun category(id: String): EntryCategory? =
        query("SELECT category FROM entries WHERE id = ?", id) { EntryCategory.of(it.getText(0)) }.firstOrNull()

    /** The IDs of a category's entries whose name or text contains every word of `text`. */
    fun search(text: String, category: EntryCategory, system: GameSystem): Set<String> {
        val match = match(text) ?: return emptySet()
        // Matched once, then filtered: joined, SQLite runs the match again for every entry of the category, which
        // takes minutes for a one-letter prefix in the bestiary.
        val sql = """
            SELECT id FROM entries
            WHERE system = ? AND category = ? AND rowid IN (SELECT rowid FROM search WHERE search MATCH ?)
            """
        return query(sql, system.id, category.id, match) { it.getText(0) }.toSet()
    }

    /**
     * The IDs of `system`'s entries whose name or text contains every word of `text`, best first: a match in the
     * name counts ten times one in the text.
     */
    fun rankedSearch(text: String, system: GameSystem): List<String> {
        val match = match(text) ?: return emptyList()
        // Materialized so the text is matched once, as in `search`.
        val sql = """
            WITH matches AS MATERIALIZED (
                SELECT rowid, bm25(search, 10.0, 1.0) AS score FROM search WHERE search MATCH ?
            )
            SELECT entries.id FROM matches JOIN entries ON entries.rowid = matches.rowid
            WHERE entries.system = ? ORDER BY matches.score, ${TextOrder.sqlOrder("entries.name")}
            """
        return query(sql, match, system.id) { it.getText(0) }
    }

    /** A trait's description page, or null when the system has none for it. */
    fun trait(slug: String, system: GameSystem): EntryPage? =
        query("SELECT label, html FROM traits WHERE system = ? AND slug = ?", system.id, slug) { row ->
            EntryPage(id = "trait:$slug", name = row.getText(0), system, html = row.getText(1))
        }.firstOrNull()

    /** Every system, category and filter the entries name, by ID, whether this app knows them or not. */
    fun vocabulary(): CatalogVocabulary = CatalogVocabulary(
        systems = texts("SELECT DISTINCT system FROM entries"),
        categories = texts("SELECT DISTINCT category FROM entries"),
        facets = texts("SELECT DISTINCT facet.key FROM entries, json_each(entries.facets) AS facet"),
    )

    override fun close() = synchronized(connection) { connection.close() }

    private fun texts(sql: String): Set<String> = query(sql) { it.getText(0) }.toSet()

    private fun summaries(condition: String, vararg values: String): List<EntrySummary> {
        val sql = """
            SELECT id, system, category, name, level, subtitle, image, facets FROM entries
            WHERE $condition ORDER BY ${TextOrder.sqlOrder("sort_name")}, name COLLATE NOCASE
            """
        return query(sql, *values, read = ::summary)
    }

    /** The row as a summary, or null when its category is one this app doesn't know. */
    private fun summary(row: SQLiteStatement): EntrySummary? {
        val category = EntryCategory.of(row.getText(2)) ?: return null
        return EntrySummary(
            id = row.getText(0),
            system = GameSystem.of(row.getText(1)) ?: GameSystem.PATHFINDER,
            category = category,
            name = row.getText(3),
            level = if (row.isNull(4)) null else row.getLong(4).toInt(),
            subtitle = row.getText(5),
            image = row.getText(6),
            facets = facets(row.getText(7)),
        )
    }

    /** The rows `sql` finds with `values` bound to its question marks, each as `read` makes it; nulls left out. */
    private fun <Row : Any> query(sql: String, vararg values: String, read: (SQLiteStatement) -> Row?): List<Row> =
        synchronized(connection) {
            try {
                connection.prepare(sql).use { statement ->
                    values.forEachIndexed { index, value -> statement.bindText(index + 1, value) }
                    buildList { while (statement.step()) read(statement)?.let(::add) }
                }
            } catch (failure: SQLiteException) {
                throw CatalogException("Reading the catalog failed: ${sql.trim().lineSequence().first()}", failure)
            }
        }

    companion object {
        /**
         * The schema this app's queries are written for. Field Guide's importer raises its number on any change to
         * the tables and columns read here (entries, traits, search): raise this with the port of that change.
         */
        const val SCHEMA = 1

        /** A full-text query matching every word of `text` as a prefix; null when it has no words. */
        fun match(text: String): String? {
            val words = text.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
            return if (words.isEmpty()) null else words.joinToString(" ") { "\"$it\"*" }
        }

        /** An entry's facet values from the catalog's JSON, `{"rarity": ["Common"], …}`; unknown facets left out. */
        fun facets(json: String): Map<Facet, List<String>> = try {
            Json.parseToJsonElement(json).jsonObject.mapNotNull { (key, values) ->
                Facet.of(key)?.let { facet -> facet to values.jsonArray.map { it.jsonPrimitive.content } }
            }.toMap()
        } catch (_: SerializationException) {
            emptyMap()
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }
}
