package io.github.scooper4711.fieldguide.books

/** A list in the form of Field Guide's `sourcebooks.json`, with books nobody sells. */
object MadeUpList {
    const val LAMP = "Compendium.pf2e.deities.Item.lamp"
    const val SPOON = "Compendium.pf2e.deities.Item.spoon"
    const val LAMPS = "Lamps & Spoons"
    const val SUPPLEMENT = "Lamps & Spoons Web Supplement"

    val list: SourcebookList = checkNotNull(javaClass.getResource("/sourcebooks.json")) { "No list" }
        .readText().let(SourcebookList::parse)
}
