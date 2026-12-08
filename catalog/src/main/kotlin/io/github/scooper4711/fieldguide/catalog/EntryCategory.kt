package io.github.scooper4711.fieldguide.catalog

/**
 * The kinds of entry the app browses: the GM Screen and the Organized Play guides, Foundry's compendium browser
 * tabs, character options, then the rules journals that are categories of their own.
 */
enum class EntryCategory(val id: String, val title: String) {
    GM_SCREEN("gmScreen", "GM Screen"),
    ORGANIZED_PLAY("organizedPlay", "Organized Play"),
    ACTIONS("actions", "Actions"),
    BESTIARY("bestiary", "Bestiary"),
    CAMPAIGN_FEATURES("campaignFeatures", "Campaign Features"),
    EQUIPMENT("equipment", "Equipment"),
    FEATS("feats", "Feats"),
    HAZARDS("hazards", "Hazards"),
    SPELLS("spells", "Spells"),
    CONDITIONS("conditions", "Conditions"),
    ANCESTRIES("ancestries", "Ancestries"),
    HERITAGES("heritages", "Heritages"),
    BACKGROUNDS("backgrounds", "Backgrounds"),
    CLASSES("classes", "Classes"),
    ARCHETYPES("archetypes", "Archetypes"),
    DEITIES("deities", "Deities"),
    DOMAINS("domains", "Domains");

    /** Whether entries have levels worth filtering and sorting by. */
    val hasLevels: Boolean get() = this in leveled

    /**
     * How the list orders the sections it shows its entries under, or null for a flat list: the Organized Play
     * guides' parts read in guide order, the GM Screen's journal sections by title.
     */
    val sectionOrder: SectionOrder?
        get() = when (this) {
            ORGANIZED_PLAY -> SectionOrder.CATALOG
            GM_SCREEN -> SectionOrder.TITLE
            else -> null
        }

    /** The category's own filters, after level, rarity, traits and source. */
    val facets: List<Facet>
        get() = when (this) {
            GM_SCREEN, ORGANIZED_PLAY -> listOf(Facet.SECTION)
            ACTIONS -> listOf(Facet.ACTION_TYPE)
            BESTIARY -> listOf(Facet.SIZE)
            CAMPAIGN_FEATURES, FEATS -> listOf(Facet.FEAT_CATEGORY)
            EQUIPMENT -> listOf(Facet.ITEM_TYPE)
            HAZARDS -> listOf(Facet.COMPLEXITY)
            SPELLS -> listOf(Facet.RANK, Facet.SPELL_KIND, Facet.TRADITION, Facet.CASTING_TIME)
            else -> emptyList()
        }

    companion object {
        private val leveled = setOf(BESTIARY, CAMPAIGN_FEATURES, EQUIPMENT, FEATS, HAZARDS, SPELLS)

        /** The category with this ID, or null when there is none. */
        fun of(id: String): EntryCategory? = entries.firstOrNull { it.id == id }
    }
}

/** How a list grouped by section orders its sections. */
enum class SectionOrder {
    /** In the order their first entries come in the catalog. */
    CATALOG,

    /** By title; the entries without a section come last. */
    TITLE,
}
