package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem

/** Where the user's choices are kept between launches: the device's settings in the app, a map in a test. */
interface ChoiceStore {
    fun read(key: String): String?

    fun write(key: String, value: String)
}

/** A store that forgets when the app closes. */
class MemoryChoiceStore(private val values: MutableMap<String, String> = mutableMapOf()) : ChoiceStore {
    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String) {
        values[key] = value
    }
}

/** What the user last chose, as the browser reads and writes it. The keys are Field Guide's own on the iPad. */
class Choices(private val store: ChoiceStore) {
    /** The system last shown; Pathfinder on a first launch. */
    var system: GameSystem
        get() = store.read(SYSTEM)?.let(GameSystem::of) ?: GameSystem.PATHFINDER
        set(value) = store.write(SYSTEM, value.id)

    /** The category last shown; Spells on a first launch. */
    var category: EntryCategory
        get() = store.read(CATEGORY)?.let(EntryCategory::of) ?: EntryCategory.SPELLS
        set(value) = store.write(CATEGORY, value.id)

    /** The side of a creature's page last chosen, for every creature; its stats on a first launch. */
    var creatureTab: EntryTab
        get() = if (store.read(CREATURE_TAB) == LORE) EntryTab.LORE else EntryTab.STATS
        set(value) = store.write(CREATURE_TAB, if (value == EntryTab.LORE) LORE else STATS)

    companion object {
        const val SYSTEM = "system"
        const val CATEGORY = "category"
        const val CREATURE_TAB = "creatureView"

        /** The iPad's names for a creature's two sides. */
        private const val STATS = "card"
        private const val LORE = "lore"
    }
}
