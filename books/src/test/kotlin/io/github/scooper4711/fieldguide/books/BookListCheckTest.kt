package io.github.scooper4711.fieldguide.books

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BookListCheckTest {
    private fun report(text: String): List<String> {
        val file = Files.createTempFile("sourcebooks", ".json").toFile()
        return try {
            file.writeText(text)
            BookListCheck.report(file.path)
        } finally {
            file.delete()
        }
    }

    private fun list(vararg supplies: String) = """{"deities": {}, "books": [{"title": "Lamps",
        "supplies": [${supplies.joinToString { "\"$it\"" }}]}],
        "samples": [{"game": "pf2e", "book": {"title": "Sample", "supplies": ["detailsLore"]}}]}"""

    @Test
    fun aListWithEveryKindOfLoreCanBeShipped() {
        assertEquals(emptyList(), report(list("deityLore", "creatureLore", "detailsLore", "somethingLater")))
        assertEquals(emptyList(), BookListCheck.report(checkNotNull(javaClass.getResource("/sourcebooks.json")).path))
    }

    @Test
    fun aKindThatNoRealBookSuppliesStopsTheBuild() {
        val report = report(list("deityLore", "creatureText"))
        assertEquals(2, report.size, report.toString())
        assertContains(report[0], "CreatureLore")
        assertContains(report[1], "DetailsLore")
    }

    @Test
    fun twoBooksWithOneTitleStopTheBuild() {
        val twice = list("deityLore", "creatureLore", "detailsLore").replace("\"Sample\"", "\"Lamps\"")
        assertContains(report(twice).last(), "More than one book on the list is called Lamps")
    }

    @Test
    fun aListThatCannotBeReadSaysWhereItIs() {
        for (text in listOf("not JSON", "[]", "{}")) {
            assertContains(report(text).single(), "isn't one the app can read")
        }
        assertContains(BookListCheck.report("/nowhere/sourcebooks.json").single(), "/nowhere/sourcebooks.json failed")
    }
}
