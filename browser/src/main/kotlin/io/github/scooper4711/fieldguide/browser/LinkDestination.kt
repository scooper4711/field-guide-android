package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryLink
import java.net.URLDecoder

/** Where a link tapped on a page goes: another page in the app, a trait's description, another app, or nowhere. */
sealed interface LinkDestination {
    /** `entry:<id>`, `entry:<id>#details` or `entry:<id>#<heading>`. */
    data class Entry(val target: EntryLink.Target) : LinkDestination

    /** `trait:<slug>`. */
    data class Trait(val slug: String) : LinkDestination

    /** A web page or a mail address, for the browser or the mail app. */
    data class Outside(val address: String) : LinkDestination

    /** A link of any other kind does nothing. */
    data object Ignored : LinkDestination

    companion object {
        /** The schemes that open outside the app. */
        val outsideSchemes = setOf("http", "https", "mailto")

        fun of(link: String): LinkDestination {
            val scheme = link.substringBefore(':', missingDelimiterValue = "").lowercase()
            val target = decoded(link.substringAfter(':', missingDelimiterValue = ""))
            return when {
                scheme == "entry" -> Entry(EntryLink.entry(of = target))
                scheme == "trait" -> Trait(target)
                scheme in outsideSchemes -> Outside(link)
                else -> Ignored
            }
        }

        /**
         * The text with its percent escapes resolved; as it is when they are malformed. A plus stays a plus.
         * The charset is given by name: Android has the overload that takes a `Charset` only from version 13.
         */
        private fun decoded(text: String): String = try {
            URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            text
        }
    }
}
