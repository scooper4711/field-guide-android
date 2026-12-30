package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookLore
import io.github.scooper4711.fieldguide.books.Edition
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.LoreShelf
import io.github.scooper4711.fieldguide.books.LoreSources
import io.github.scooper4711.fieldguide.books.Reading
import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.fieldguide.books.Sourcebook
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.catalog.SampleEntries
import io.github.scooper4711.fieldguide.catalog.SampleFieldGuide
import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.DetailsSection
import io.github.scooper4711.fieldguide.lore.Intercession
import io.github.scooper4711.fieldguide.lore.StatLine
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

class ShelvedLoreTest {
    private val root = Files.createTempDirectory("shelved").toFile()
    private val folder = File(root, "lore")

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun everyTextOfAReadingIsShownAsTextNeverAsHtml() {
        // A reading can come from another device, so its words are a stranger's.
        keep(hostile)
        val lore = ShelvedLore(::fail, ::shelf)
        val shown = listOf(
            lore.adding(ember).bookLore to listOf("stat", "prose", "opening", "boon", "effect"),
            lore.adding(wyvern).bookLore to listOf("own", "family", "kin"),
            lore.adding(fighter).bookLore to listOf("heading", "label", "paragraph", "bullet"),
        )
        for ((html, fields) in shown) {
            assertFalse("<b" in html, html)
            fields.forEach { assertContains(html, "&lt;b onclick=\"x\"&gt;$it &amp; more") }
            assertContains(html, "From &lt;b&gt;Lamps&lt;/b&gt; &amp; Spoons</footer>")
        }
    }

    @Test
    fun detailsWithoutTheirBookNameTheBookToAdd() {
        val lore = ShelvedLore(::fail, ::shelf)
        val note = "Add your copy of &lt;b&gt;Lamps&lt;/b&gt; &amp; Spoons in Sourcebooks to read the lore for Fighter."
        assertEquals("<p class=\"note\"><em>$note</em></p>", lore.adding(fighter).shownDetails)
        val uncredited = fighter.copy(source = "")
        assertSame(uncredited, lore.adding(uncredited))
        // The other pages have no gap to fill: without the book they show their own words, or no Lore tab.
        listOf(ember, wyvern).forEach { assertSame(it, lore.adding(it)) }
    }

    @Test
    fun anotherEntrysPageStaysAsItIs() {
        keep(hostile)
        val lore = ShelvedLore(::fail, ::shelf)
        val others = listOf(
            page(SampleEntries.EMBER, "Ember", EntryCategory.SPELLS),
            page("trait:fire", "Wyvern", category = null),
            page(SampleEntries.FIGHTER, "Fighter", EntryCategory.CLASSES, details = "<p>No lore was here.</p>"),
            page("sample.deities.other", "Other", EntryCategory.DEITIES),
            page("sample.bestiary.other", "Other", EntryCategory.BESTIARY),
        )
        others.forEach { assertSame(it, lore.adding(it), it.id) }
    }

    @Test
    fun withoutAShelfThePagesStayAsTheyAreAndItIsSaidOnce() {
        for (failure in listOf(IOException(), IllegalArgumentException(), IllegalStateException())) {
            var opened = 0
            val reported = mutableListOf<String>()
            val lore = ShelvedLore(reported::add) {
                opened += 1
                throw failure
            }
            repeat(2) { assertSame(ember, lore.adding(ember)) }
            assertEquals(1, opened)
            assertEquals(listOf(failure.traceWithoutMessages()), reported)
        }
    }

    @Test
    fun aShelfThatFailsCostsThePageItsLoreAndNothingElse() {
        val sources = object : AbstractMap<String, LoreSources>() {
            override val entries: Set<Map.Entry<String, LoreSources>> get() = error("A. Player")
        }
        val reported = mutableListOf<String>()
        val lore = ShelvedLore(reported::add) { LoreShelf(LoreFolder(folder), SourcebookList(deities = sources)) }
        assertSame(ember, lore.adding(ember))
        assertContains(reported.single(), "IllegalStateException")
        assertFalse("Player" in reported.single())
    }

    @Test
    fun theShelfIsOpenedForTheFirstPageOnly() {
        var opened = 0
        val lore = ShelvedLore(::fail) {
            opened += 1
            shelf()
        }
        assertEquals(0, opened)
        repeat(2) { lore.adding(ember) }
        assertEquals(1, opened)
    }

    @Test
    fun theSampleBuildsListIsOneTheAppCanRead() {
        SampleFieldGuide.write(root.toPath())
        val text = root.toPath().resolve("Sources/SourcebookLore/Resources/sourcebooks.json").readText()
        assertEquals(listOf("Teapot Core", "Sample Teapots"), SourcebookList.parse(text).books.map { it.title })
    }

    private fun fail(trace: String): Unit = throw AssertionError("Nothing should fail here: $trace")

    private fun shelf(): LoreShelf {
        val sources = LoreSources(stats = TITLE, prose = TITLE, intercession = TITLE)
        val list = SourcebookList(listOf(Sourcebook(TITLE)), deities = mapOf(SampleEntries.EMBER to sources))
        return LoreShelf(LoreFolder(folder), list)
    }

    private fun keep(book: BookLore) = LoreFolder(folder).keepOwn(Reading(book, "android", ReadingName.key("Ember"), 1))

    private companion object {
        const val TITLE = "<b>Lamps</b> & Spoons"
        val ember = page(SampleEntries.EMBER, "Ember", EntryCategory.DEITIES)
        val wyvern = page(SampleEntries.WYVERN, "Wyvern", EntryCategory.BESTIARY)
        val fighter = page(SampleEntries.FIGHTER, "Fighter", EntryCategory.CLASSES, details = EntryPage.LORE_MARKER)

        fun page(id: String, name: String, category: EntryCategory?, details: String = "") =
            EntryPage(id, name, GameSystem.PATHFINDER, "<p>Its own.</p>", details, category, source = TITLE)

        fun hostile(field: String) = "<b onclick=\"x\">$field & more"

        val hostile = BookLore(
            title = TITLE,
            sourceDigest = "a".repeat(64),
            edition = Edition.of(Instant.parse("2026-03-01T08:30:00Z")),
            readerVersion = 1,
            importedAt = Instant.parse("2026-12-29T15:00:00Z"),
            deities = mapOf(
                SampleEntries.EMBER to DeityLore(
                    listOf(StatLine("Edicts", hostile("stat"))),
                    listOf(hostile("prose")),
                    Intercession(listOf(hostile("opening")), listOf(StatLine(hostile("boon"), hostile("effect")))),
                ),
            ),
            creatures = mapOf(
                "wyvern" to CreatureLore(listOf(hostile("own")), hostile("family"), listOf(hostile("kin"))),
            ),
            details = mapOf("fighter" to DetailsLore(listOf(DetailsSection(hostile("heading"), paragraphs)))),
        )

        private val paragraphs get() = listOf(
            DetailsSection.Paragraph(hostile("paragraph"), hostile("label")),
            DetailsSection.Paragraph(hostile("bullet"), isBullet = true),
        )
    }
}
