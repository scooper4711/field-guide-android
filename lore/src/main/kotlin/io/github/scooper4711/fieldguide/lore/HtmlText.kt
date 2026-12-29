package io.github.scooper4711.fieldguide.lore

/** Text made safe to put in HTML. */
internal object HtmlText {
    fun escape(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    /** Each of `texts` as a paragraph. */
    fun paragraphs(texts: List<String>): String = texts.joinToString("") { "<p>${escape(it)}</p>" }
}

/** Lore a page shows, written as HTML. */
interface ShownLore {
    val html: String
}
