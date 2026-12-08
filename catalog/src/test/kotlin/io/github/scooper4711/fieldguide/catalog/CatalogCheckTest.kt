package io.github.scooper4711.fieldguide.catalog

import kotlin.io.path.absolutePathString
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteIfExists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CatalogCheckTest {
    @Test
    fun theSampleCatalogNamesOnlyWhatTheAppKnows() {
        val vocabulary = vocabulary(SampleEntries.all)
        assertEquals(setOf("pf2e", "sf2e"), vocabulary.systems)
        assertEquals(true, "spells" in vocabulary.categories)
        assertEquals(emptyList(), CatalogCheck.problems(vocabulary))
    }

    @Test
    fun anUnknownSystemCategoryOrFilterIsNamed() {
        val strange = listOf(
            SampleEntry("x.1", category = "vehicles", name = "Cart", system = "d20"),
            SampleEntry("x.2", category = "spells", name = "Hum",
                        facets = """{"mood": ["Calm"], "rarity": ["Common"]}"""),
        )
        val problems = CatalogCheck.problems(vocabulary(strange))
        assertEquals(3, problems.size, problems.toString())
        val named = listOf("\"d20\"", "\"vehicles\"", "\"mood\"")
        assertEquals(listOf(true, true, true), named.mapIndexed { index, name -> name in problems[index] })
    }

    @Test
    fun filtersThatArentAnObjectFailTheCheckInOneLine() {
        val broken = listOf(SampleEntry("x.3", category = "spells", name = "Static", facets = "not JSON"))
        assertFailsWith<CatalogException> { vocabulary(broken) }
        val report = withCatalog(broken, CatalogCheck::report)
        assertEquals(1, report.size, report.toString())
        assertEquals(true, report.single().startsWith("Reading the catalog failed: SELECT DISTINCT facet.key"))
    }

    @Test
    fun aCatalogThatFitsReportsNothingAndAStrangeOneAddsAdvice() {
        assertEquals(emptyList(), withCatalog(SampleEntries.all, CatalogCheck::report))
        val strange = listOf(SampleEntry("x.1", category = "vehicles", name = "Cart"))
        val report = withCatalog(strange, CatalogCheck::report)
        assertEquals(2, report.size, report.toString())
        assertEquals(true, report.last().startsWith("Add what is missing"))
    }

    @Test
    fun aMissingCatalogSaysHowToMakeOne() {
        val report = CatalogCheck.report("/nowhere/Generated/catalog.sqlite")
        assertEquals(listOf("No catalog at /nowhere/Generated/catalog.sqlite: run `make import` in the field-guide " +
                            "checkout first"), report)
    }

    private fun vocabulary(entries: List<SampleEntry>): CatalogVocabulary =
        withCatalog(entries) { path -> Catalog(path).use { it.vocabulary() } }

    /** What `read` makes of a catalog file holding `entries`, which is deleted afterward. */
    private fun <Result> withCatalog(entries: List<SampleEntry>, read: (String) -> Result): Result {
        val folder = createTempDirectory("catalog-check")
        val path = folder.resolve("catalog.sqlite")
        try {
            SampleCatalog.write(path.absolutePathString(), entries)
            return read(path.absolutePathString())
        } finally {
            path.deleteIfExists()
            folder.deleteIfExists()
        }
    }
}
