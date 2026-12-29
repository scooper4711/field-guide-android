package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ParagraphReaderTest {
    private fun paragraphs(vararg lines: TextLine) = ParagraphReader(lines.toList(), bodySize = 9.0).paragraphs()

    @Test
    fun aShortLineThatEndsASentenceEndsItsParagraph() {
        assertEquals(
            listOf("The lamp is lit at dusk by the keeper. It burns.", "Nobody saw who put it out that night."),
            paragraphs(
                text("The lamp is lit at dusk by the keeper.", 60, 700), text("It burns.", 60, 688),
                text("Nobody saw who put it out that night.", 60, 676),
            ),
        )
    }

    @Test
    fun aLineInAnotherColumnSaysNothingAboutTheEdge() {
        assertEquals(
            listOf("It burns too. All night long. Aside"),
            paragraphs(
                text("It burns too.", 60, 688), text("All night long.", 60, 676), text("Aside", 300, 688),
            ),
        )
    }

    @Test
    fun anIndentedLineStartsAParagraph() {
        assertEquals(
            listOf("The keeper went home", "Rain fell on the hills and on the sea"),
            paragraphs(
                text("The keeper went home", 60, 700), text("Rain fell on the hills", 70, 688),
                text("and on the sea", 60, 676),
            ),
        )
    }

    @Test
    fun mendsAParagraphSplitMidSentence() {
        assertEquals(
            listOf("The keeper lit the lamp.", "Then home."),
            ParagraphReader.mendingSplits(listOf("The keeper", "lit the lamp.", "Then home.")),
        )
        assertEquals(listOf("Done.", "and more"), ParagraphReader.mendingSplits(listOf("Done.", "and more")))
        assertEquals(listOf("", "more"), ParagraphReader.mendingSplits(listOf("", "more")))
    }

    @Test
    fun stopsAtASubheadingOrABoon() {
        val prose = text("Prose.", 60, 700)
        assertEquals(listOf("Prose."), paragraphs(prose, text("The Church", 60, 680, size = 12), prose))
        assertEquals(listOf("Prose."), paragraphs(prose, bold("Aphorisms", 60, 680), prose))
        assertEquals(listOf("Prose."), paragraphs(prose, stat("Minor Boon:", "Luck.", 60, 680), prose))
    }

    @Test
    fun leavesOutSuperscripts() {
        val line = TextLine(
            listOf(TextRun("The keeper", "R", 9.0), TextRun("1E", "R", 5.0), TextRun(" sang.", "R", 9.0)),
            Box(60.0, 700.0, 80.0, 9.0),
        )
        assertEquals(listOf("The keeper sang."), paragraphs(line, text("2E", 60, 690, size = 5)))
    }

    @Test
    fun readsAnIntercessionUnderItsSubheading() {
        val lines = listOf(
            text("Minor of note.", 60, 720),
            bold("Divine Intercession", 60, 700, size = 12),
            text("The keeper sends gifts.", 60, 680),
            stat("Minor Boon:", "Your lamp", 60, 668), text("never goes out.", 60, 656),
            stat("Major Curse:", "Darkness.", 60, 644),
            bold("The Church", 60, 620, size = 12),
            text("Not part of it.", 60, 600),
        )
        assertEquals(
            Intercession(
                listOf("The keeper sends gifts."),
                listOf(StatLine("Minor Boon", "Your lamp never goes out."), StatLine("Major Curse", "Darkness.")),
            ),
            IntercessionReader(lines, bodySize = 9.0).read(),
        )
    }

    @Test
    fun anEntryWithoutBoonsHasNoIntercession() {
        assertNull(IntercessionReader(listOf(text("Prose.", 60, 700)), bodySize = 9.0).read())
    }

    @Test
    fun theBodyFontIsTheOneMostLettersThatAreNotBoldHave() {
        val lines = listOf(
            bold("A very long bold line that isn't counted", 60, 700, size = 12), text("Prose here", 60, 680),
            text("Aside", 60, 660, size = 8), text("Other", 60, 640, size = 8, font = "Fixture-Italic"),
        )
        assertEquals(BodyFont("Fixture", 9.0), BodyFont.of(lines))
        assertEquals(BodyFont("", 9.0), BodyFont.of(emptyList()))
    }
}
