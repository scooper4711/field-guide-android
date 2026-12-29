package io.github.scooper4711.fieldguide.catalog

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

/** Reads a small catalog with the importer's schema, written with the same SQLite the app ships. */
class CatalogTest {
    private lateinit var folder: Path
    private lateinit var catalog: Catalog

    @BeforeTest
    fun writeCatalog() {
        folder = createTempDirectory("catalog-test")
        val path = folder.resolve("catalog.sqlite").absolutePathString()
        SampleCatalog.write(path, rows, listOf(SampleTrait("fire", "Fire", "<p>Hot.</p>")))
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
        // SQLite's NOCASE folds ASCII only, so a sort name that kept its accent comes after Z. The importer writes them
        // without accents since Field Guide 2.2.0.
        assertEquals(listOf("Index", "Fireball", "élan"), spells.names())
        val fireball = spells[1]
        assertEquals(3, fireball.level)
        assertEquals("Spell 3", fireball.subtitle)
        assertEquals("rexard/red_16.webp", fireball.image)
        assertEquals(listOf("Fire", "Manipulate"), fireball.values(of = Facet.TRAITS))
        assertNull(spells.first().level)
    }

    @Test
    fun namesAreOrderedAsIfTheyHadNoQuotationMarks() {
        val path = folder.resolve("quoted.sqlite").absolutePathString()
        val names = listOf("Mote", "\"Lucky\"", "\u2018Moth\u2019", "Abbot")
        val quoted = names.mapIndexed { index, name ->
            SampleEntry("quoted.$index", category = "bestiary", name = name, text = "ember")
        }
        // With its quotation mark, "Mot'z" would come before "Mote".
        SampleCatalog.write(path, quoted + SampleEntry("inner", category = "bestiary", name = "Mot'z", text = "cinder"))
        Catalog(path).use { catalog ->
            assertEquals(listOf("Abbot", "\"Lucky\"", "Mote", "\u2018Moth\u2019", "Mot'z"),
                         catalog.summaries(EntryCategory.BESTIARY, GameSystem.PATHFINDER).names())
            // The four texts match alike, so the names break the tie.
            assertEquals(listOf("quoted.3", "quoted.1", "quoted.0", "quoted.2"),
                         catalog.rankedSearch("ember", GameSystem.PATHFINDER))
        }
    }

    @Test
    fun aSystemsSummariesSpanItsCategoriesAndSkipUnknownOnes() {
        assertEquals(listOf("Index", "Fighter", "Fireball", "Wyvern", "élan"),
                     catalog.summaries(GameSystem.PATHFINDER).names())
    }

    @Test
    fun aPageHasItsBodyAndDetails() {
        val page = catalog.page("class-fighter")
        val fighter = EntryPage("class-fighter", "Fighter", GameSystem.PATHFINDER, "<p>Fights.</p>", "<h2>Key</h2>",
                                EntryCategory.CLASSES, source = "Sample Core")
        assertEquals(fighter, page)
        assertEquals("", catalog.page("spell-fireball")?.source, "credited to none")
        assertNull(catalog.page("missing"))
        assertEquals(3, catalog.page("spell-fireball")?.level)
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

    private companion object {
        val rows = listOf(
            SampleEntry(
                "spell-fireball", "spells", "Fireball", level = 3, subtitle = "Spell 3", image = "rexard/red_16.webp",
                facets = """{"traits":["Fire","Manipulate"]}""", html = "<p>Boom.</p>",
                text = "A roaring blast, hot as a wyvern.",
            ),
            SampleEntry("spell-elan", "spells", "élan", level = 1, subtitle = "Spell 1", image = "rexard/a.webp",
                        text = "Vigor."),
            SampleEntry("spell-index", "spells", "Index", subtitle = "Guide", image = "rexard/b.webp",
                        sortName = " 0 Index", text = "Every spell."),
            SampleEntry("creature-wyvern", "bestiary", "Wyvern", level = 6, subtitle = "Creature 6",
                        image = "creature/x", text = "A dragon with a sting."),
            SampleEntry("class-fighter", "classes", "Fighter", subtitle = "Class", image = "rexard/c.webp",
                        facets = """{"source":["Sample Core","Another"]}""",
                        html = "<p>Fights.</p>", details = "<h2>Key</h2>", text = "Fights."),
            SampleEntry("vehicle", "vehicles", "Cart", level = 1, subtitle = "Vehicle 1", text = "Rolls."),
            SampleEntry("sf-spell", "spells", "Laser", system = "sf2e", level = 1, subtitle = "Spell 1",
                        text = "Burns a wyvern."),
        )
    }
}
