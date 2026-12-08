package io.github.scooper4711.fieldguide.catalog

/** What lists and filters need to know about an entry; its page is loaded only when it is opened. */
data class EntrySummary(
    /** The entry's Foundry UUID, such as `Compendium.pf2e.spells-srd.Item.<id>`. */
    val id: String,
    val system: GameSystem,
    val category: EntryCategory,
    val name: String,
    val level: Int?,
    /** Such as "Spell 3", "Creature 5" or "Weapon". */
    val subtitle: String,
    /** A path inside the images folder. */
    val image: String,
    /** Values by facet, including rarity, traits and source. */
    val facets: Map<Facet, List<String>>,
) {
    fun values(of: Facet): List<String> = facets[of].orEmpty()
}

/** Entries under one section heading of a list. */
data class EntryGroup(val title: String, val entries: List<EntrySummary>) {
    companion object {
        /** `entries` grouped by their first section, the entries in their order and the groups in `order`. */
        fun bySection(entries: List<EntrySummary>, order: SectionOrder = SectionOrder.CATALOG): List<EntryGroup> {
            val groups = entries.groupBy { it.values(of = Facet.SECTION).firstOrNull().orEmpty() }
                .map { (title, members) -> EntryGroup(title, members) }
            if (order != SectionOrder.TITLE) return groups
            val untitledLast = compareBy<EntryGroup> { it.title.isEmpty() }
            return groups.sortedWith(untitledLast.thenBy(TextOrder.natural) { it.title })
        }
    }
}
