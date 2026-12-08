package io.github.scooper4711.fieldguide.ui.skin

import android.content.res.AssetManager
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.ChoiceStore
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.skins.SkinCatalog
import io.github.scooper4711.fieldguide.skins.SkinDataException
import io.github.scooper4711.fieldguide.skins.SkinData
import io.github.scooper4711.fieldguide.skins.SkinFace
import io.github.scooper4711.fieldguide.skins.SkinGame
import io.github.scooper4711.fieldguide.skins.SkinId
import io.github.scooper4711.fieldguide.skins.SkinSlot
import io.github.scooper4711.fieldguide.skins.SkinStyle
import io.github.scooper4711.fieldguide.skins.SkinTable
import io.github.scooper4711.fieldguide.skins.outlined
import java.io.IOException

/** A skin's table and the pictures to draw it with. */
class Skin(val table: SkinTable, val pictures: SkinPictures?) {
    val id: SkinId get() = table.id

    /** A slot's face; null where the skin leaves the slot to the app's own drawing, as everywhere in Flat. */
    fun face(slot: SkinSlot): SkinFace? = table.faces[slot]

    /** The skin with every painted face outlined, for a device that asks for more contrast. */
    fun outlined(): Skin = Skin(table.outlined(), pictures)

    companion object {
        /** The app's own look. */
        val FLAT = Skin(SkinTable.FLAT, null)
    }
}

/** The skin the screens wear: Flat unless the app sets one. */
val LocalSkin = staticCompositionLocalOf { Skin.FLAT }

/** What the Style menu offers and does. It shows only when a painted skin's art is all there. */
class StylePicker(val isOffered: Boolean, val chosen: SkinStyle, val choose: (SkinStyle) -> Unit)

/** The Style menu's state, for the sidebar. */
val LocalStylePicker = staticCompositionLocalOf { StylePicker(false, SkinStyle.FLAT) {} }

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
