package io.github.scooper4711.fieldguide.lore

/**
 * A part of an ancestry's or class's Details: an introduction (no heading) or a section such as "Society" or "During
 * combat encounters...", its paragraphs as printed.
 */
data class DetailsSection(val heading: String = "", val paragraphs: List<Paragraph> = emptyList()) {
    /** A paragraph, a bulleted item, or a paragraph opening with a bold label ("Popular Edicts"), kept apart. */
    data class Paragraph(val text: String, val label: String = "", val isBullet: Boolean = false)
}

/**
 * What an ancestry's or class's Details tab shows, read from the user's book: the setting's prose about it, without
 * the rules its overview already shows.
 */
data class DetailsLore(val sections: List<DetailsSection> = emptyList()) : ShownLore {
    val isEmpty get() = sections.all { it.paragraphs.isEmpty() }

    /**
     * The Details as HTML, for the place in the Details page Field Guide's import left for them: each section's
     * heading, its paragraphs, and its bulleted items as a list.
     */
    override val html: String get() = sections.joinToString("", transform = ::sectionHtml)

    private fun sectionHtml(section: DetailsSection): String {
        if (section.paragraphs.isEmpty()) return ""
        val html = StringBuilder(if (section.heading.isEmpty()) "" else "<h2>${HtmlText.escape(section.heading)}</h2>")
        var isInList = false
        for (paragraph in section.paragraphs) {
            if (paragraph.isBullet != isInList) html.append(if (paragraph.isBullet) "<ul>" else "</ul>")
            isInList = paragraph.isBullet
            html.append(paragraphHtml(paragraph))
        }
        return html.append(if (isInList) "</ul>" else "").toString()
    }

    private fun paragraphHtml(paragraph: DetailsSection.Paragraph): String {
        val text = HtmlText.escape(paragraph.text)
        if (paragraph.isBullet) return "<li>$text</li>"
        val label = if (paragraph.label.isEmpty()) "" else "<strong>${HtmlText.escape(paragraph.label)}</strong> "
        return "<p>$label$text</p>"
    }
}
