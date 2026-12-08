package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem

/** The Society emblems, which stand for Organized Play in the sidebar where other categories have a symbol. */
object CategoryEmblem {
    /** The folder among the app's files that the build copies Field Guide's emblems into. */
    const val FOLDER = "emblems"

    /** The file of `category`'s emblem in `system`; null for a category shown with a symbol. */
    fun file(category: EntryCategory, system: GameSystem): String? =
        if (category == EntryCategory.ORGANIZED_PLAY) "$FOLDER/organized-play-${system.id}.png" else null
}
