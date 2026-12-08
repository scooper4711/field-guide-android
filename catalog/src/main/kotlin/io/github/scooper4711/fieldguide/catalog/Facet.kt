package io.github.scooper4711.fieldguide.catalog

/**
 * A filter an entry has values for. Every entry has rarity, traits and source; the others belong to particular
 * categories (`EntryCategory.facets`).
 */
enum class Facet(val id: String, val title: String) {
    RARITY("rarity", "Rarity"),
    TRAITS("traits", "Traits"),
    SOURCE("source", "Source"),
    ACTION_TYPE("actionType", "Actions"),
    SIZE("size", "Size"),
    FEAT_CATEGORY("featCategory", "Category"),
    ITEM_TYPE("itemType", "Item Type"),
    COMPLEXITY("complexity", "Complexity"),
    RANK("rank", "Rank"),
    SPELL_KIND("spellKind", "Kind"),
    TRADITION("tradition", "Tradition"),
    CASTING_TIME("castingTime", "Casting Time"),
    SECTION("section", "Section");

    /** True when an entry can hold several of this facet's values, so the user can ask for all chosen ones or any. */
    val holdsSeveral: Boolean get() = this == TRAITS || this == TRADITION

    /** Whether an entry must have every chosen value until the user says otherwise. */
    val requiresAllAtFirst: Boolean get() = this == TRAITS

    /** Orders this facet's values for display: rarity and size by their game order, the rest naturally. */
    fun sorted(values: Collection<String>): List<String> {
        val order = orders[this] ?: return values.sortedWith(TextOrder.natural)
        return values.sortedWith(compareBy<String> { place(of = it, order) }.thenBy { it })
    }

    private fun place(of: String, order: List<String>): Int = order.indexOf(of).takeIf { it >= 0 } ?: order.size

    companion object {
        /** The filters every category has, before its own. */
        val common = listOf(RARITY, TRAITS, SOURCE)

        private val orders = mapOf(
            RARITY to listOf("Common", "Uncommon", "Rare", "Unique"),
            SIZE to listOf("Tiny", "Small", "Medium", "Large", "Huge", "Gargantuan"),
            RANK to listOf("Cantrip", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"),
            ACTION_TYPE to listOf("One Action", "Two Actions", "Three Actions", "Reaction", "Free Action", "Passive"),
        )

        /** The facet with this ID, or null when there is none. */
        fun of(id: String): Facet? = entries.firstOrNull { it.id == id }
    }
}
