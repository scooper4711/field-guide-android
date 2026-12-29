package io.github.scooper4711.fieldguide.lore

import kotlin.test.Test
import kotlin.test.assertEquals

/** Field Guide's `DeityTableTests`, on words, and our own. */
class DeityTableTest {
    private val names = listOf("Abadar", "Arazni", "Asmodeus")

    private fun words(
        text: String, left: Number, baseline: Number, font: String = PageFixture.REGULAR,
    ): List<TextLine> {
        val words = mutableListOf<TextLine>()
        for (word in text.split(" ")) {
            val start = words.lastOrNull()?.let { it.box.right + 2 } ?: left
            words += PageFixture.text(word, start, baseline, 8, font)
        }
        return words
    }

    private fun bold(text: String, left: Number, baseline: Number) = words(text, left, baseline, PageFixture.BOLD)

    private fun tablePage(vararg pieces: List<TextLine>): TextPage =
        PageFixture.page().copy(words = pieces.toList().flatten())

    private val header = bold("DEITY", 40, 700) + bold("TITLE", 120, 700) + bold("EDICTS", 260, 700) +
        bold("HOLY", 420, 705) + bold("SYMBOL", 416, 696)

    /** A heading, a row whose edicts take three lines with the name in the middle beside them, and a footer. */
    private val page = tablePage(
        header, bold("Core Gods", 32, 670),
        words("Abadar\u2020", 40, 640), words("Master of the First Vault", 100, 640),
        words("Bring civilization to the frontiers,", 220, 649), words("earn wealth through hard work and", 220, 640),
        words("trade, follow the rule of law", 220, 631), words("Golden key", 410, 640),
        words("Arazni*", 40, 600), words("The Unyielding", 100, 600), words("Protect the abused", 220, 600),
        words("Bloody heart", 410, 600),
        words("Unknown God", 40, 560), words("Nobody", 100, 560), words("\u00A9 2024, Paizo Inc.", 300, 8),
    )

    @Test
    fun readsEachRowsCellsUnderTheirLabels() {
        val rows = DeityTable(names).rows(listOf(PageFixture.page(), page))
        assertEquals(setOf("Abadar", "Arazni"), rows.keys)
        val edicts = "Bring civilization to the frontiers, earn wealth through hard work and trade, " +
            "follow the rule of law"
        val abadar = listOf(
            StatLine("Title", "Master of the First Vault"), StatLine("Edicts", edicts),
            StatLine("Religious Symbol", "Golden key"),
        )
        assertEquals(abadar, rows["Abadar"])
        assertEquals("Protect the abused", rows.getValue("Arazni").first { it.label == "Edicts" }.text)
    }

    @Test
    fun theOrderInWhichTheReaderGivesTheWordsDoesNotMatter() {
        val turned = page.copy(words = page.words.reversed())
        assertEquals(DeityTable(names).rows(listOf(page)), DeityTable(names).rows(listOf(turned)))
    }

    /** The PDF reader makes one line of two cells that stand this close. */
    @Test
    fun cellsThatNearlyTouchStayApart() {
        val close = tablePage(
            header, words("Abadar", 40, 640), words("Master of the First Vault", 103, 640),
            words("Bring civilization", 200, 640), words("The Lawful", 100, 600), words("Arazni", 40, 600),
            words("Protect the abused", 200, 600),
        )
        val rows = DeityTable(names).rows(listOf(close))
        assertEquals(listOf("Master of the First Vault", "Bring civilization"), rows["Abadar"]?.map { it.text })
    }

    @Test
    fun aDeityOnTwoPagesKeepsTheFirst() {
        val later = tablePage(header, words("Abadar", 40, 640), words("Someone else", 100, 640))
        val rows = DeityTable(names).rows(listOf(page, later))
        assertEquals("Master of the First Vault", rows.getValue("Abadar").first().text)
    }

    @Test
    fun aPageWithoutAHeaderOrWithoutRowsGivesNothing() {
        assertEquals(emptyMap(), DeityTable(names).rows(listOf(tablePage(words("Abadar", 40, 640)), tablePage(header))))
        assertEquals(emptyMap(), DeityTable(emptyList()).rows(listOf(page)))
    }

    /** Halfway between the labels is 210, and the wide column's last word stands past it. */
    @Test
    fun aWideColumnKeepsItsWordsBesideANarrowOne() {
        val page = tablePage(
            bold("DEITY", 30, 700), bold("SPELLS", 150, 700), bold("FONT", 250, 700),
            words("Abadar", 30, 640), words("polish the brass lamp gently", 130, 640), words("heal", 250, 640),
        )
        val lines = listOf(StatLine("Spells", "polish the brass lamp gently"), StatLine("Font", "heal"))
        assertEquals(mapOf("Abadar" to lines), DeityTable(names).rows(listOf(page)))
    }

    @Test
    fun aRowMayEndJustAboveTheFooter() {
        val page = tablePage(
            bold("DEITY", 40, 700), bold("TITLE", 120, 700), words("Abadar", 40, 22),
            words("Master of", 100, 27), words("the Vault", 100, 18), words("Made up by us", 100, 5),
        )
        val title = StatLine("Title", "Master of the Vault")
        assertEquals(mapOf("Abadar" to listOf(title)), DeityTable(names).rows(listOf(page)))
    }

    @Test
    fun aLabelWithAMarkIsALabel() {
        val marked = tablePage(
            bold("DEITY*", 40, 700), bold("TITLE\u2020", 120, 700), words("Abadar", 40, 640),
            words("Master of the Vault", 100, 640),
        )
        val title = StatLine("Title", "Master of the Vault")
        assertEquals(mapOf("Abadar" to listOf(title)), DeityTable(names).rows(listOf(marked)))
    }

    @Test
    fun titlesTheHeadersLabels() {
        assertEquals("Areas of Concern", TableHeader.title("AREAS OF CONCERN"))
        assertEquals("Religious Symbol", TableHeader.title("HOLY SYMBOL"))
        assertEquals("Sacred Colors", TableHeader.title("SACRED COLORS"))
    }
}
