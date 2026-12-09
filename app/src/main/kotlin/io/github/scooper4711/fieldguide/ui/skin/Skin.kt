package io.github.scooper4711.fieldguide.ui.skin

import android.content.res.AssetManager
import android.util.Log
import androidx.annotation.StringRes
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.ChoiceStore
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.tabletopkit.skins.SkinCatalog
import io.github.scooper4711.tabletopkit.skins.SkinDataException
import io.github.scooper4711.tabletopkit.skins.SkinData
import io.github.scooper4711.tabletopkit.skins.SkinGame
import io.github.scooper4711.tabletopkit.skins.SkinId
import io.github.scooper4711.tabletopkit.skins.SkinStyle
import io.github.scooper4711.tabletopkit.skins.SkinTable
import io.github.scooper4711.tabletopkit.skins.compose.Skin
import io.github.scooper4711.tabletopkit.skins.compose.SkinPictures
import java.io.IOException

/** Field Guide's skins, from the skins file and the pieces the build put in its assets, read once. */
class AppSkins(assets: AssetManager) {
    private val pictures = SkinPictures(assets)

    /** The skins as the file says; null without a file, or with one the app can't read, which leaves it Flat. */
    private val catalog: SkinCatalog? by lazy { read(assets) }

    /** Whether Style is offered: when a painted skin's art is all there. */
    val offersStyle: Boolean get() = catalog?.completeSkins(pictures.names).orEmpty().isNotEmpty()

    /** The skin of a system in a style: Flat when chosen, or when the system's skin isn't whole. */
    fun skin(style: SkinStyle, system: GameSystem): Skin {
        val game = if (system == GameSystem.STARFINDER) SkinGame.STARFINDER else SkinGame.PATHFINDER
        val table = catalog?.table(style, game, pictures.names) ?: SkinTable.FLAT
        return if (table.id == SkinId.FLAT) Skin.FLAT else Skin(table, pictures)
    }

    private fun read(assets: AssetManager): SkinCatalog? = try {
        assets.open("skins/skins.json").use { SkinData.read(it.reader().readText()) }
    } catch (failure: IOException) {
        Log.i(TAG, "No painted skins: ${failure.message}")
        null
    } catch (failure: SkinDataException) {
        // The build checks the file, so this is a build that skipped the check.
        Log.e(TAG, "Unreadable painted skins: ${failure.message}")
        null
    }

    private companion object {
        const val TAG = "AppSkins"
    }
}

/** What a menu calls a Style. */
val SkinStyle.title: Int
    @StringRes get() = when (this) {
        SkinStyle.PAINTED -> R.string.style_painted
        SkinStyle.FLAT -> R.string.style_flat
    }

/** The user's Style, kept on the device under Field Guide's own key; Painted until chosen. */
class StyleChoice(private val store: ChoiceStore) {
    var style: SkinStyle
        get() = SkinStyle.entries.firstOrNull { it.name.lowercase() == store.read(KEY) } ?: SkinStyle.PAINTED
        set(value) = store.write(KEY, value.name.lowercase())

    private companion object {
        const val KEY = "style"
    }
}
