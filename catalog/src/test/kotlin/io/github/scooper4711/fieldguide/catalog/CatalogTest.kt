package io.github.scooper4711.fieldguide.catalog

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reads a small catalog with the importer's schema, written here with the same SQLite the app ships. */
class CatalogTest {
    private lateinit var folder: Path
    private lateinit var catalog: Catalog

    @BeforeTest
    fun writeCatalog() {
        folder = createTempDirectory("catalog-test")
        val path = folder.resolve("catalog.sqlite").absolutePathString()
        BundledSQLiteDriver().open(path).use { database ->
            schema.forEach(database::execSQL)
            rows.forEachIndexed { index, row ->
                database.execSQL("INSERT INTO entries VALUES (${row.values})")
                database.execSQL("INSERT INTO search (rowid, name, text) VALUES (${index + 1}, ${row.search})")
            }
            database.execSQL("INSERT INTO traits VALUES ('pf2e', 'fire', 'Fire', '<p>Hot.</p>')")
        }
        catalog = Catalog(path)
    }

    @AfterTest
    fun deleteCatalog() {
        catalog.close()
        Files.walk(folder).sorted(Comparator.reverseOrder()).forEach(Files::delete)
    }

    @Test
    fun categoriesComeInTheAppsOrderForOneSystem() {
        assertEquals(listOf(EntryCategory.BESTIARY, EntryCategory.SPELLS, EntryCategory.CLASSES),
                     catalog.categories(GameSystem.PATHFINDER))
        assertEquals(listOf(EntryCategory.SPELLS), catalog.categories(GameSystem.STARFINDER))
    }

    @Test
    fun summariesAreOrderedBySortNameAndCarryTheirFacets() {
        val spells = catalog.summaries(EntryCategory.SPELLS, GameSystem.PATHFINDER)
        // SQLite's NOCASE folds ASCII only, so an accented first letter sorts after Z, as in the Apple apps.
        assertEquals(listOf("Index", "Fireball", "élan"), spells.names())
        val fireball = spells[1]
        assertEquals(3, fireball.level)
        assertEquals("Spell 3", fireball.subtitle)
        assertEquals("rexard/red_16.webp", fireball.image)
        assertEquals(listOf("Fire", "Manipulate"), fireball.values(of = Facet.TRAITS))
        assertNull(spells.first().level)
    }

    @Test
    fun aSystemsSummariesSpanItsCategoriesAndSkipUnknownOnes() {
        assertEquals(listOf("Index", "Fighter", "Fireball", "Wyvern", "élan"),
                     catalog.summaries(GameSystem.PATHFINDER).names())
    }

    @Test
    fun aPageHasItsBodyAndDetails() {
        val page = catalog.page("class-fighter")
        assertEquals(EntryPage("class-fighter", "Fighter", GameSystem.PATHFINDER, "<p>Fights.</p>", "<h2>Key</h2>"),
                     page)
        assertNull(catalog.page("missing"))
        assertEquals(EntryCategory.CLASSES, catalog.category("class-fighter"))
        assertNull(catalog.category("missing"))
    }

    @Test
    fun aTraitHasADescriptionInItsSystemOnly() {
        assertEquals(EntryPage("trait:fire", "Fire", GameSystem.PATHFINDER, "<p>Hot.</p>"),
                     catalog.trait("fire", GameSystem.PATHFINDER))
        assertNull(catalog.trait("fire", GameSystem.STARFINDER))
    }

    @Test
    fun textSearchMatchesWordPrefixesWithoutAccentsInOneCategory() {
        assertEquals(setOf("spell-fireball"), catalog.search("roar bla", EntryCategory.SPELLS, GameSystem.PATHFINDER))
        assertEquals(setOf("spell-elan"), catalog.search("Elan", EntryCategory.SPELLS, GameSystem.PATHFINDER))
        assertEquals(emptySet(), catalog.search("roaring", EntryCategory.BESTIARY, GameSystem.PATHFINDER))
        assertEquals(emptySet(), catalog.search("!?", EntryCategory.SPELLS, GameSystem.PATHFINDER))
    }

    @Test
    fun rankedSearchPutsNameMatchesBeforeTextMatches() {
        assertEquals(listOf("creature-wyvern", "spell-fireball"), catalog.rankedSearch("wyvern", GameSystem.PATHFINDER))
        assertEquals(listOf("sf-spell"), catalog.rankedSearch("wyvern", GameSystem.STARFINDER))
        assertEquals(emptyList(), catalog.rankedSearch(" ", GameSystem.PATHFINDER))
    }

    @Test
    fun aSearchIsWrittenAsQuotedPrefixes() {
        assertEquals("\"fire\"* \"ball\"* \"3\"*", Catalog.match("fire-ball (3)"))
        assertNull(Catalog.match(" - "))
    }

    @Test
    fun facetsLeaveOutUnknownOnesAndSurviveBadJSON() {
        assertEquals(mapOf(Facet.RARITY to listOf("Common")),
                     Catalog.facets("""{"rarity":["Common"],"price":["3 gp"]}"""))
        assertEquals(emptyMap(), Catalog.facets("not json"))
        assertEquals(emptyMap(), Catalog.facets("""["rarity"]"""))
    }

    @Test
    fun aFileThatIsNoCatalogFailsWithTheReadThatFailed() {
        val path = folder.resolve("empty.sqlite").also { it.writeText("") }.absolutePathString()
        Catalog(path).use { empty ->
            val failure = assertFailsWith<CatalogException> { empty.categories(GameSystem.PATHFINDER) }
            assertTrue(failure.message.orEmpty().contains("SELECT DISTINCT category"), failure.message)
        }
    }

    @Test
    fun aMissingFileFailsWithItsPath() {
        val path = folder.resolve("missing/catalog.sqlite").absolutePathString()
        val failure = assertFailsWith<CatalogException> { Catalog(path) }
        assertTrue(failure.message.orEmpty().contains(path), failure.message)
    }

    private class Row(val values: String, val search: String)

    private companion object {
        val schema = listOf(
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

        val rows = listOf(
            Row("'spell-fireball', 'pf2e', 'spells', 'Fireball', 3, 'Spell 3', 'rexard/red_16.webp', " +
                    "'{\"traits\":[\"Fire\",\"Manipulate\"]}', '<p>Boom.</p>', '', 'Fireball'",
                "'Fireball', 'A roaring blast, hot as a wyvern.'"),
            Row("'spell-elan', 'pf2e', 'spells', 'élan', 1, 'Spell 1', 'rexard/a.webp', '{}', '', '', 'élan'",
                "'Élan', 'Vigor.'"),
            Row("'spell-index', 'pf2e', 'spells', 'Index', NULL, 'Guide', 'rexard/b.webp', '{}', '', '', ' 0 Index'",
                "'Index', 'Every spell.'"),
            Row("'creature-wyvern', 'pf2e', 'bestiary', 'Wyvern', 6, 'Creature 6', 'creature/x', '{}', '', '', " +
                    "'Wyvern'",
                "'Wyvern', 'A dragon with a sting.'"),
            Row("'class-fighter', 'pf2e', 'classes', 'Fighter', NULL, 'Class', 'rexard/c.webp', '{}', " +
                    "'<p>Fights.</p>', '<h2>Key</h2>', 'Fighter'",
                "'Fighter', 'Fights.'"),
            Row("'vehicle', 'pf2e', 'vehicles', 'Cart', 1, 'Vehicle 1', '', '{}', '', '', 'Cart'", "'Cart', 'Rolls.'"),
            Row("'sf-spell', 'sf2e', 'spells', 'Laser', 1, 'Spell 1', '', '{}', '', '', 'Laser'",
                "'Laser', 'Burns a wyvern.'"),
        )
    }
}
