package io.github.scooper4711.fieldguide.books

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

/**
 * A PDF's own date, in whole seconds, since Swift and Kotlin must agree on it to the letter. A PDF without a date, or
 * with one no calendar has room for, has none, and any dated one is newer.
 */
class Edition private constructor(private val moment: Instant?) : Comparable<Edition> {
    val isDated: Boolean get() = moment != null

    /** The date as a file's name holds it: `20261229T150000Z`, or `none`. */
    val key: String get() = moment?.let(KEY::format) ?: NONE

    /** The date as the record holds it, `2026-12-29T15:00:00Z`, or empty. */
    val text: String get() = moment?.toString().orEmpty()

    override fun compareTo(other: Edition): Int = compareValues(moment, other.moment)

    override fun equals(other: Any?): Boolean = other is Edition && moment == other.moment

    override fun hashCode(): Int = moment.hashCode()

    override fun toString(): String = key

    companion object {
        private const val NONE = "none"
        private val FIRST = Instant.parse("0001-01-01T00:00:00Z")
        private val LAST = Instant.parse("9999-12-31T23:59:59Z")
        private val KEY = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
            .withResolverStyle(ResolverStyle.STRICT)

        val undated = Edition(null)

        fun of(moment: Instant): Edition =
            if (moment in FIRST..LAST) Edition(moment.truncatedTo(ChronoUnit.SECONDS)) else undated

        /** The edition `key` names. */
        @Throws(DateTimeException::class)
        fun parse(key: String): Edition = if (key == NONE) undated else of(KEY.parse(key, Instant::from))
    }
}
