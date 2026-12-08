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
    fun filtersThatArentAnObjectFailTheCheck() {
        val broken = listOf(SampleEntry("x.3", category = "spells", name = "Static", facets = "not JSON"))
        assertFailsWith<CatalogException> { vocabulary(broken) }
    }

    private fun vocabulary(entries: List<SampleEntry>): CatalogVocabulary {
        val folder = createTempDirectory("catalog-check")
        val path = folder.resolve("catalog.sqlite")
        try {
            SampleCatalog.write(path.absolutePathString(), entries)
            return Catalog(path.absolutePathString()).use { it.vocabulary() }
        } finally {
            path.deleteIfExists()
            folder.deleteIfExists()
        }
    }
}
