package io.github.scooper4711.fieldguide.lore

import io.github.scooper4711.fieldguide.lore.PageFixture.bold
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.stat
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreatureWriteupsTest {
    /**
     * A family as Monster Core sets it: the family's heading and introduction, then each creature's heading, paragraph
     * and stat block. The adult dragon has no heading of its own; Wolf stands alone.
     */
    private val pages = listOf(
        page(
            bold("GOBLIN WARRIOR CREATURE \u20131", 60, 680, size = 12),
            text("How to read a stat block, by lamplight.", 60, 660),
        ),
        page(
            bold("Goblin", 60, 700, size = 17),
            text("Nobody counts the goblins.", 60, 676),
            text("They count the lamps first.", 60, 664),
            bold("Goblin Songs", 60, 640, size = 13),
            text("A sidebar of songs.", 60, 620),
            bold("Goblin Warrior", 60, 590, size = 13),
            text("Warriors carry the ladder.", 60, 570),
            bold("GOBLIN WARRIOR CREATURE \u20131", 60, 550, size = 12),
            stat("Perception", "+2; darkvision", 60, 536),
            bold("Goblin Commando (Raider)", 60, 500, size = 13),
            text("Commandos carry the oil.", 60, 480),
            bold("GOBLIN COMMANDO", 60, 460, size = 12),
            bold("CREATURE 1", 60, 446, size = 12),
            stat("Perception", "+5", 60, 432),
        ),
        page(
            bold("Wolf", 60, 700, size = 17),
            text("Wolves sleep by the door.", 60, 676),
            bold("WOLF CREATURE 1", 60, 650, size = 12),
            stat("Perception", "+7", 60, 636),
            bold("Horned Dragon", 60, 600, size = 13),
            text("Horned dragons read at night.", 60, 580),
            bold("YOUNG HORNED DRAGON CREATURE 7", 60, 560, size = 12),
            stat("Perception", "+15", 60, 546),
            bold("ADULT HORNED DRAGON CREATURE 12", 60, 500, size = 12),
            stat("Perception", "+22", 60, 486),
            bold("Goblin Raider", 60, 450, size = 13),
            text("Raiders knock.", 60, 430),
            bold("Goblin Raider", 60, 410, size = 13),
            text("Raiders knock twice.", 60, 390),
            bold("GOBLIN RAIDER CREATURE 2", 60, 370, size = 12),
        ),
    )
    private val writeups = CreatureWriteups.inPages(pages)

    @Test
    fun readsACreaturesParagraphsAndItsFamilysIntroduction() {
        assertEquals(
            CreatureLore(
                listOf("Warriors carry the ladder."), "Goblin",
                listOf("Nobody counts the goblins. They count the lamps first."),
            ),
            writeups["goblinwarrior"],
        )
    }

    @Test
    fun matchesAHeadingWithAParentheticalAndALevelOnTheNextLine() {
        assertEquals(listOf("Commandos carry the oil."), writeups["goblincommando"]?.paragraphs)
        assertEquals("Goblin", writeups["goblincommando"]?.family)
    }

    @Test
    fun aCreatureAsLargeAsAFamilyStandsAlone() {
        assertEquals(CreatureLore(listOf("Wolves sleep by the door.")), writeups["wolf"])
    }

    @Test
    fun aCreatureWithoutAHeadingSharesTheOneAbove() {
        assertEquals(listOf("Horned dragons read at night."), writeups["younghorneddragon"]?.paragraphs)
        assertEquals(listOf("Horned dragons read at night."), writeups["adulthorneddragon"]?.paragraphs)
    }

    @Test
    fun theClosestHeadingNamingTheCreatureWins() {
        assertEquals(listOf("Raiders knock twice."), writeups["goblinraider"]?.paragraphs)
    }

    @Test
    fun readsNothingWithoutStatBlocks() {
        assertTrue(CreatureWriteups.inPages(listOf(page(text("Just prose.", 60, 600)))).isEmpty())
    }

    @Test
    fun aStatBlockWithoutACapitalizedNameIsNotOne() {
        assertNull(StatHeading.name(0, listOf(bold("Goblin warrior CREATURE 1", 0, 0, size = 12))))
        assertNull(StatHeading.name(0, listOf(bold("CREATURE 1", 0, 0, size = 12))))
        assertNull(StatHeading.name(1, listOf(text("Prose.", 0, 20), bold("NPC 1", 0, 0, size = 12))))
        assertNull(StatHeading.name(1, listOf(text("17", 0, 20), bold("NPC 1", 0, 0, size = 12))))
    }

    @Test
    fun aBookWithoutNamedHeadingsHasNoFamilies() {
        val line = bold("Heading", 0, 0, size = 15)
        assertNull(CreatureSection(listOf(line, line), 9.0, emptyList()).familyHeading(1, creatureHeight = 0.0))
        assertEquals(0.0, CreatureSection.creatureHeight(emptyList()))
    }

    @Test
    fun aHeadingsKeyLeavesOutAParentheticalAtItsEnd() {
        assertEquals("cassisian", CreatureSection.headingKey("Cassisian (Archive Angel) "))
        assertEquals("theoldking", CreatureSection.headingKey("The (Old) King"))
        assertEquals("theoldking", CreatureSection.headingKey("The (Old) King (Undead)"))
        assertEquals("oddking", CreatureSection.headingKey("Odd King)"))
    }

    @Test
    fun leavesOutThePagesMargins() {
        val prose = text("Prose.", 100, 400)
        val page = page(
            text("Tab", 0, 400), prose, text("Tab", 600, 400), text("12", 300, 20), text("Running header", 300, 780),
        )
        assertEquals(listOf(prose), CreatureWriteups.contentLines(page))
    }
}
