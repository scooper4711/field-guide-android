package io.github.scooper4711.fieldguide.catalog

import java.text.Normalizer

/** How names are matched and ordered: without case or accents, and numbers by their value. */
object TextOrder {
    private val marks = Regex("\\p{M}+")

    /** Orders names as people read them: "Rank 2" before "Rank 10", "Élan" with "Elan". */
    val natural: Comparator<String> = Comparator { first, second -> compare(folded(first), folded(second)) }

    /** Lowercased, without accents, so "Elan" finds "Élan". */
    fun folded(text: String): String =
        marks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    private fun compare(first: String, second: String): Int {
        var firstIndex = 0
        var secondIndex = 0
        while (firstIndex < first.length && secondIndex < second.length) {
            val firstEnd = numberEnd(first, firstIndex)
            val secondEnd = numberEnd(second, secondIndex)
            if (firstEnd == firstIndex || secondEnd == secondIndex) {
                if (first[firstIndex] != second[secondIndex]) return first[firstIndex].compareTo(second[secondIndex])
                firstIndex++
                secondIndex++
                continue
            }
            val order = compareNumbers(first.substring(firstIndex, firstEnd), second.substring(secondIndex, secondEnd))
            if (order != 0) return order
            firstIndex = firstEnd
            secondIndex = secondEnd
        }
        return (first.length - firstIndex).compareTo(second.length - secondIndex)
    }

    /** Where the run of digits starting at `start` ends; `start` itself when there is none. */
    private fun numberEnd(text: String, start: Int): Int {
        var end = start
        while (end < text.length && text[end].isDigit()) end++
        return end
    }

    /** Compares digit runs of any length by value. */
    private fun compareNumbers(first: String, second: String): Int {
        val firstDigits = first.trimStart('0')
        val secondDigits = second.trimStart('0')
        if (firstDigits.length != secondDigits.length) return firstDigits.length.compareTo(secondDigits.length)
        return firstDigits.compareTo(secondDigits)
    }
}
