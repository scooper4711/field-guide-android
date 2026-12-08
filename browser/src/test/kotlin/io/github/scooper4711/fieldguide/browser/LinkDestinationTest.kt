package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryLink
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkDestinationTest {
    @Test
    fun anEntryLinkLeadsToTheEntryItsDetailsOrAHeading() {
        assertEquals(LinkDestination.Entry(EntryLink.Target("a.b", isDetails = false, anchor = "")),
                     LinkDestination.of("entry:a.b"))
        assertEquals(LinkDestination.Entry(EntryLink.Target("a.b", isDetails = true, anchor = "")),
                     LinkDestination.of("entry:a.b#details"))
        assertEquals(LinkDestination.Entry(EntryLink.Target("a.b", isDetails = false, anchor = "key")),
                     LinkDestination.of("ENTRY:a.b#key"))
    }

    @Test
    fun percentEscapesAreResolvedAndAPlusStaysAPlus() {
        assertEquals(LinkDestination.Trait("two words"), LinkDestination.of("trait:two%20words"))
        assertEquals(LinkDestination.Trait("a+b"), LinkDestination.of("trait:a+b"))
        assertEquals(LinkDestination.Trait("café"), LinkDestination.of("trait:caf%C3%A9"))
        assertEquals(LinkDestination.Trait("100%"), LinkDestination.of("trait:100%"))
    }

    @Test
    fun webAndMailLinksLeaveTheApp() {
        listOf("https://paizo.com/a?b=c%20d", "http://example.com", "mailto:someone@example.com").forEach {
            assertEquals(LinkDestination.Outside(it), LinkDestination.of(it))
        }
    }

    @Test
    fun otherLinksAreIgnored() {
        listOf("javascript:alert(1)", "file:///etc/hosts", "intent://x", "content://x", "no-scheme", "").forEach {
            assertEquals(LinkDestination.Ignored, LinkDestination.of(it), it)
        }
    }
}
