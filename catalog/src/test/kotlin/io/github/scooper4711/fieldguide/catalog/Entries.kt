package io.github.scooper4711.fieldguide.catalog

/** A list entry for tests: a Pathfinder spell unless told otherwise, its ID made from its name. */
fun entry(
    name: String,
    level: Int? = null,
    category: EntryCategory = EntryCategory.SPELLS,
    facets: Map<Facet, List<String>> = emptyMap(),
): EntrySummary = EntrySummary(
    id = "id-$name", system = GameSystem.PATHFINDER, category = category, name = name, level = level,
    subtitle = "", image = "", facets = facets,
)

fun List<EntrySummary>.names(): List<String> = map { it.name }
