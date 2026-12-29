package io.github.scooper4711.fieldguide.lore

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class TextRepairTest {
    @Test
    fun joinsAParagraphsLinesKeepingCompoundsWhole() {
        assertEquals(
            "The keeper\u2019s lamp is lit before anyone wakes",
            TextRepair.join(listOf("The keeper\u2019s lamp is", "lit before anyone wakes ")),
        )
        assertEquals(
            "the sailors\u2019 half-forgotten songs, and a",
            TextRepair.join(listOf("the sailors\u2019 half-", "forgotten songs, and a")),
        )
        assertEquals("the lamp\u2014nobody lit it", TextRepair.join(listOf("the lamp\u2014", "nobody lit it")))
        assertEquals("progress", TextRepair.join(listOf("prog\u00AD", "ress", "")))
    }

    @Test
    fun repairsHeadingsSetInJoinedLetterGlyphs() {
        assertEquals("The Shadow War", TextRepair.heading("The ShADow War"))
        assertEquals("Hellbound Honor Guard", TextRepair.heading("HeLLBound Honor Guard"))
        assertEquals("Abrogail Thrune II", TextRepair.heading("Abrogail Thrune ii"))
        assertEquals("I Am", TextRepair.heading("I Am"))
    }

    @Test
    fun spellsAHeadingThatNamesADeityAsTheCatalogDoes() {
        assertEquals("Mammon", TextRepair.heading("MaMMon", listOf("Abadar", "Mammon")))
        assertEquals("Casandalee", TextRepair.heading("CASANDALEE", listOf("Casandalee")))
    }

    @Test
    fun titleCasesALineSetInCapitals() {
        assertEquals("Master of the First Vault", TextRepair.titleCase("MASTER OF THE FIRST VAULT"))
        assertEquals("The All-Seeing Eye", TextRepair.titleCase("THE ALL-SEEING EYE"))
        assertEquals("Host of the Elder II", TextRepair.titleCase("HOST OF THE ELDER II"))
    }

    @Test
    fun comparesNamesWithoutCaseAccentsOrMarks() {
        assertEquals(TextRepair.matchKey("ABADAR"), TextRepair.matchKey("Abadar\u2020"))
        assertEquals(TextRepair.matchKey("Cyth-V'sug"), TextRepair.matchKey("Cyth-V\u2019sug"))
        assertNotEquals(TextRepair.matchKey("Kelinahat"), TextRepair.matchKey("Ketephys"))
        assertEquals("elio", TextRepair.matchKey("\u00CBlio"))
    }

    @Test
    fun keepsEveryKindOfNumberInAKey() {
        assertEquals("rank2\u00BD\u2163".lowercase(), TextRepair.matchKey("Rank 2\u00BD \u2163"))
    }

    /** Turkish has a dotless i: a device set to it must find the same names. */
    @Test
    fun readsTheSameOnATurkishDevice() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertEquals("minion", TextRepair.matchKey("MINION"))
            assertEquals("Spirit of Iron", TextRepair.titleCase("SPIRIT OF IRON"))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun countsTheCharactersAPersonSees() {
        assertEquals(4, "E\u0308lio".characterCount())
        assertEquals(1, "\uD83D\uDC09".characterCount())
    }
}
