package io.github.scooper4711.fieldguide.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class TextOrderTest {
    @Test
    fun foldingDropsCaseAndAccents() {
        assertEquals("elan vital", TextOrder.folded("Élan Vital"))
    }

    @Test
    fun numbersOrderByValue() {
        val sorted = listOf("Rank 10", "Rank 2", "rank 1", "Rank").sortedWith(TextOrder.natural)
        assertEquals(listOf("Rank", "rank 1", "Rank 2", "Rank 10"), sorted)
    }

    @Test
    fun leadingZerosAndLongNumbersCompareByValue() {
        val names = listOf("a100000000000000000000", "a007", "a8", "a99999999999999999999")
        val sorted = names.sortedWith(TextOrder.natural)
        assertEquals(listOf("a007", "a8", "a99999999999999999999", "a100000000000000000000"), sorted)
    }

    @Test
    fun accentsSortWithTheirLetters() {
        val sorted = listOf("Zombie", "Élan", "Dragon").sortedWith(TextOrder.natural)
        assertEquals(listOf("Dragon", "Élan", "Zombie"), sorted)
    }

    @Test
    fun namesOrderAsIfTheyHadNoQuotationMarks() {
        val names = listOf("Zombie Warhorse", "\u201CLucky\u201D Lanks", "'Zombie' Golem", "Zombie Dragon", "Abbot")
        assertEquals(
            listOf("Abbot", "\u201CLucky\u201D Lanks", "Zombie Dragon", "'Zombie' Golem", "Zombie Warhorse"),
            names.sortedWith(TextOrder.names),
        )
        assertEquals("Lucky Lanks", TextOrder.unquoted("\"Lucky\" Lanks"))
        assertEquals("287s Ghost", TextOrder.unquoted("287's Ghost"))
    }

    @Test
    fun aNumberComesBeforeALetter() {
        assertEquals(listOf("a1", "ab"), listOf("ab", "a1").sortedWith(TextOrder.natural))
    }
}
