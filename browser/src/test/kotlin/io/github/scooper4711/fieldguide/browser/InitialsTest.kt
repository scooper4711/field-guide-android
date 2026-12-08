package io.github.scooper4711.fieldguide.browser

import kotlin.test.Test
import kotlin.test.assertEquals

class InitialsTest {
    @Test
    fun twoWordsGiveTwoLetters() {
        assertEquals("AG", Initials.of("Aapoph Granitescale"))
        assertEquals("AS", Initials.of("Aapoph Sovereign Guard"))
    }

    @Test
    fun oneWordGivesOneLetter() {
        assertEquals("B", Initials.of("beluthus"))
    }

    @Test
    fun quotationMarksAndOtherSignsAreSkipped() {
        assertEquals("ED", Initials.of("\"Enlightened\" Div Worshipper"))
        assertEquals("ZF", Initials.of("'Zombie' Flesh Golem (3-4)"))
        assertEquals("LL", Initials.of("\u201CLucky\u201D Lanks"))
        assertEquals("MR", Initials.of("(Mythic) Remove a Condition"))
    }

    @Test
    fun aDigitCountsAndAWordOfSignsDoesNot() {
        assertEquals("2G", Initials.of("287's Ghost"))
        assertEquals("1W", Initials.of("+1 Weapon Potency Crystal"))
        assertEquals("SM", Initials.of("Static - Mote"))
    }

    @Test
    fun anAccentedLetterStaysWholeAndNothingGivesNothing() {
        assertEquals("\u014C", Initials.of("\u014Dmukade"))
        assertEquals("\uD835\uDD38B", Initials.of("\uD835\uDD38 b"))
        assertEquals("", Initials.of("  \"\" - "))
    }
}
