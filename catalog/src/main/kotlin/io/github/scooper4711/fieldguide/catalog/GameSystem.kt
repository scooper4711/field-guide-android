package io.github.scooper4711.fieldguide.catalog

/** The two Foundry systems the catalog holds, by their system IDs. */
enum class GameSystem(val id: String, val title: String) {
    PATHFINDER("pf2e", "Pathfinder"),
    STARFINDER("sf2e", "Starfinder");

    companion object {
        /** The system with this ID, or null when there is none. */
        fun of(id: String): GameSystem? = entries.firstOrNull { it.id == id }
    }
}
