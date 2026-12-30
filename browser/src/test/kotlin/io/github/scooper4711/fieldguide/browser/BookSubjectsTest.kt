package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.EntryReference
import io.github.scooper4711.fieldguide.books.LoreSubjects
import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.catalog.SampleCatalog
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import io.github.scooper4711.fieldguide.catalog.SampleEntry
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class BookSubjectsTest {
    private val more = listOf(
        SampleEntry("sf.spark", "deities", "Spark", system = "sf2e"),
        SampleEntry("sf.robot", "ancestries", "Robot", system = "sf2e", facets = """{"source":["Rockets"]}"""),
        SampleEntry("sf.drone", "bestiary", "Drone", system = "sf2e", facets = """{"source":["Sample Monsters"]}"""),
        SampleEntry("nobodys", "ancestries", "Nobody"),
        SampleEntry("strays", "bestiary", "Stray"),
    )

    /** An entry that Foundry credits to no book is in none, so no book is asked for it. */
    @Test
    fun bothGamesEntriesAreLookedForInTheBooksTheyAreCreditedTo() {
        val file = Files.createTempFile("catalog", ".sqlite").toFile()
        try {
            file.delete()
            SampleCatalog.write(file.path, SampleEntries.all + more)
            val details = listOf(
                EntryReference("sf.robot", "Robot", "Rockets"),
                EntryReference(SampleEntries.FIGHTER, "Fighter", "Sample Core"),
            )
            val names = mapOf(SampleEntries.EMBER to "Ember", "sf.spark" to "Spark")
            val expected = BookSubjects(LoreSubjects(names, details), mapOf("Sample Monsters" to 2))
            assertEquals(expected, Catalog(file.path).use(BookSubjects::of))
        } finally {
            file.delete()
        }
    }
}
