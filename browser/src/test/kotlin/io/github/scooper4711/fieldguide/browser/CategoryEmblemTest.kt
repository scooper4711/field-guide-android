package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryEmblemTest {
    @Test
    fun organizedPlayHasTheEmblemOfTheSystemShown() {
        assertEquals("emblems/organized-play-pf2e.png",
                     CategoryEmblem.file(EntryCategory.ORGANIZED_PLAY, GameSystem.PATHFINDER))
        assertEquals("emblems/organized-play-sf2e.png",
                     CategoryEmblem.file(EntryCategory.ORGANIZED_PLAY, GameSystem.STARFINDER))
    }

    @Test
    fun everyOtherCategoryHasASymbol() {
        val withEmblems = EntryCategory.entries.filter { CategoryEmblem.file(it, GameSystem.PATHFINDER) != null }
        assertEquals(listOf(EntryCategory.ORGANIZED_PLAY), withEmblems)
    }
}
