package io.github.scooper4711.fieldguide.books

import java.time.DateTimeException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditionTest {
    @Test
    fun itIsWrittenInWholeSecondsAsSwiftWritesIt() {
        val edition = Edition.of(Instant.parse("2026-12-29T15:00:00.987Z"))
        assertEquals("2026-12-29T15:00:00Z", edition.text)
        assertEquals("20261229T150000Z", edition.key)
        assertEquals("20261229T150000Z", edition.toString())
        assertEquals(edition, Edition.parse("20261229T150000Z"))
        assertEquals(edition.hashCode(), Edition.parse("20261229T150000Z").hashCode())
    }

    @Test
    fun anyDateIsNewerThanNone() {
        assertTrue(Edition.of(Instant.parse("1999-01-01T00:00:00Z")) > Edition.undated)
        assertEquals("none", Edition.undated.key)
        assertEquals("", Edition.undated.text)
        assertEquals(Edition.undated, Edition.parse("none"))
        assertFalse(Edition.undated.isDated)
    }

    @Test
    fun aDateNoCalendarHasRoomForIsNone() {
        for (moment in listOf(Instant.MIN, Instant.MAX, Instant.parse("0000-12-31T23:59:59Z"))) {
            assertEquals(Edition.undated, Edition.of(moment), "$moment")
        }
    }

    @Test
    fun aDayThatDoesNotExistIsRefused() {
        assertFailsWith<DateTimeException> { Edition.parse("20260230T000000Z") }
    }
}
