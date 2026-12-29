package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.CreatureWriteups
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DeityTable
import io.github.scooper4711.fieldguide.lore.DeityWriteups
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.DetailsWriteups
import io.github.scooper4711.fieldguide.lore.TextPage
import io.github.scooper4711.fieldguide.lore.TextRepair
import java.util.concurrent.CancellationException

/**
 * What a book answered to its questions: Field Guide's `BookReader`.
 *
 * @property deities what it gives each deity, by entry ID
 * @property creatures what it gives each creature it prints, by the match key of its name
 * @property details what it gives each ancestry and class, by the match key of its name
 */
data class BookAnswer(
    val verdict: Verdict,
    val deities: Map<String, DeityLore> = emptyMap(),
    val creatures: Map<String, CreatureLore> = emptyMap(),
    val details: Map<String, DetailsLore> = emptyMap(),
) {
    companion object {
        /**
         * Raised when the rules for reading books change, so that books are read again. It counts this app's rules
         * only, and says nothing about Field Guide's number.
         */
        const val RULES_VERSION = 1

        /**
         * Asks `pages` the `questions`. Nobody has checked the PDF they come from, so whatever fails in a rule is a
         * verdict about the book and never a crash. `checkpoint` is called again and again meanwhile and may throw a
         * [CancellationException], which ends the reading without a verdict.
         */
        @Suppress("TooGenericExceptionCaught")
        fun of(questions: BookQuestions, pages: List<TextPage>, checkpoint: () -> Unit): BookAnswer = try {
            found(questions, WatchedPages(pages, checkpoint)).also { checkpoint() }
        } catch (canceled: CancellationException) {
            throw canceled
        } catch (_: RuntimeException) {
            BookAnswer(Verdict.CannotBeRead)
        } catch (_: StackOverflowError) {
            BookAnswer(Verdict.CannotBeRead)
        }

        private fun found(questions: BookQuestions, pages: List<TextPage>): BookAnswer {
            val deities = deities(questions.deities, pages)
            val creatures = if (questions.wantsCreatures) CreatureWriteups.inPages(pages) else emptyMap()
            val details = details(questions.details.values.distinct(), pages)
            val isEmpty = deities.isEmpty() && creatures.isEmpty() && details.isEmpty()
            return BookAnswer(if (isEmpty) Verdict.HasNone else Verdict.GaveLore, deities, creatures, details)
        }

        /** Two games' deities may share a name, so what a book says about a name can be for more than one entry. */
        private fun deities(asked: Map<String, DeityQuestion>, pages: List<TextPage>): Map<String, DeityLore> {
            if (asked.isEmpty()) return emptyMap()
            val inTable = asked.values.filter { it.isAskedStats }.map { it.name }.distinct()
            val rows = if (inTable.isEmpty()) emptyMap() else DeityTable(inTable).rows(pages)
            val writeups = DeityWriteups(asked.values.map { it.name }.distinct()).inPages(pages)
            return asked.mapValues { (_, question) ->
                val writeup = writeups[question.name] ?: DeityLore()
                DeityLore(
                    statLines = rows[question.name].orEmpty().ifEmpty { writeup.statLines }
                        .takeIf { question.isAskedStats }.orEmpty(),
                    paragraphs = writeup.paragraphs.takeIf { question.isAskedProse }.orEmpty(),
                    intercession = writeup.intercession.takeIf { question.isAskedIntercession },
                )
            }.filterValues { !it.isEmpty }
        }

        private fun details(names: List<String>, pages: List<TextPage>): Map<String, DetailsLore> {
            if (names.isEmpty()) return emptyMap()
            val found = LinkedHashMap<String, DetailsLore>()
            for ((name, lore) in DetailsWriteups(names).inPages(pages)) {
                found.putIfAbsent(TextRepair.matchKey(name), lore)
            }
            return found
        }
    }
}

/** The pages of a book, with a look at the clock each time a rule takes one. */
private class WatchedPages(private val pages: List<TextPage>, private val checkpoint: () -> Unit) :
    AbstractList<TextPage>() {
    override val size get() = pages.size

    override fun get(index: Int): TextPage {
        checkpoint()
        return pages[index]
    }
}
