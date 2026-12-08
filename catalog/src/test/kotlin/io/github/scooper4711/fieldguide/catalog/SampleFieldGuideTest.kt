package io.github.scooper4711.fieldguide.catalog

import java.nio.file.Files
import kotlin.io.path.absolutePathString
import kotlin.io.path.createTempDirectory
import kotlin.io.path.isRegularFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The sample a build without Field Guide's import ships: it has to be a catalog the app can read. */
class SampleFieldGuideTest {
    @Test
    fun theSampleFolderHoldsWhatABuildCopies() {
        val folder = createTempDirectory("sample-field-guide")
        try {
            SampleFieldGuide.write(folder)
            SampleFieldGuide.write(folder)
            listOf("Generated/catalog.sqlite", "Generated/Images/rexard/sample.png", "Generated/Licenses/Sample.txt",
                   "Sources/FieldGuideUI/Resources/entry.css",
                   "Sources/FieldGuideUI/Resources/organized-play-pf2e@3x.png",
                   "Sources/FieldGuideUI/Resources/organized-play-sf2e@3x.png")
                .forEach { assertTrue(folder.resolve(it).isRegularFile(), it) }
            Catalog(folder.resolve("Generated/catalog.sqlite").absolutePathString()).use(::assertReadable)
        } finally {
            Files.walk(folder).sorted(Comparator.reverseOrder()).forEach(Files::delete)
        }
    }

    private fun assertReadable(catalog: Catalog) {
        assertEquals(
            listOf(EntryCategory.GM_SCREEN, EntryCategory.BESTIARY, EntryCategory.EQUIPMENT, EntryCategory.SPELLS,
                   EntryCategory.CONDITIONS, EntryCategory.CLASSES, EntryCategory.DEITIES),
            catalog.categories(GameSystem.PATHFINDER),
        )
        assertEquals(listOf(EntryCategory.SPELLS), catalog.categories(GameSystem.STARFINDER))
        assertEquals(listOf("Fireball", "Spark"),
                     catalog.summaries(EntryCategory.SPELLS, GameSystem.PATHFINDER).names())
        assertEquals(setOf(SampleEntries.FIREBALL),
                     catalog.search("roaring", EntryCategory.SPELLS, GameSystem.PATHFINDER))
        assertNotNull(catalog.page(SampleEntries.FIGHTER)?.details?.takeIf { it.contains("Key Attribute") })
        assertNotNull(catalog.trait("tech", GameSystem.STARFINDER))
    }
}
