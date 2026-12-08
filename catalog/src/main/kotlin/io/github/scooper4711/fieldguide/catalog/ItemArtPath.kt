package io.github.scooper4711.fieldguide.catalog

/**
 * An item's image: its art from the user's item decks in the Apple apps, else its icon from the import.
 * Written as `item/<system>/<name>?fallback=<icon path>`.
 */
data class ItemArtPath(
    val system: GameSystem,
    val name: String,
    /** The stored icon shown when there is no art; empty for none. */
    val fallback: String,
) {
    val path: String get() = "$PREFIX${system.id}/$name$FALLBACK_MARKER$fallback"

    companion object {
        const val PREFIX = "item/"
        private const val FALLBACK_MARKER = "?fallback="

        /** The path an image path names, or null when it isn't an item's. */
        fun of(path: String): ItemArtPath? {
            if (!path.startsWith(PREFIX)) return null
            val rest = path.removePrefix(PREFIX)
            val systemAndName = rest.substringBefore(FALLBACK_MARKER).split("/", limit = 2)
            val system = systemAndName.takeIf { it.size == 2 && it[1].isNotEmpty() }?.let { GameSystem.of(it[0]) }
                ?: return null
            return ItemArtPath(system, systemAndName[1], rest.substringAfter(FALLBACK_MARKER, ""))
        }
    }
}
