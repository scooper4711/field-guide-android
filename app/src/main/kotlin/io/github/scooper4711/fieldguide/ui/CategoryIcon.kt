package io.github.scooper4711.fieldguide.ui

import android.content.res.AssetManager
import android.graphics.ImageDecoder
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.CategoryEmblem
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A category's icon: a symbol, except Organized Play, which shows the Society emblem of the system shown, in the
 * row's color. It is decoration: the row's title names the category.
 */
@Composable
fun CategoryIcon(category: EntryCategory, system: GameSystem) {
    val assets = LocalContext.current.assets
    val file = CategoryEmblem.file(category, system)
    val emblem by produceState(initialValue = file?.let(Emblems::remembered), file) {
        // Set whatever it was before: the row stays when the system changes, and must not keep the other emblem.
        value = file?.let { Emblems.remembered(it) ?: withContext(Dispatchers.IO) { Emblems.picture(assets, it) } }
    }
    val shown = emblem
    if (shown != null) {
        // A picture has a size of its own, which an icon would take: the symbols' size is given instead.
        Icon(shown, contentDescription = null, modifier = Modifier.size(SIDE))
    } else {
        Icon(painterResource(symbol(category)), contentDescription = null)
    }
}

/** How large Material draws an icon. */
private val SIDE = 24.dp

/** The Material Symbol nearest the SF Symbol the category has on the iPad. */
@DrawableRes
private fun symbol(category: EntryCategory): Int = when (category) {
    EntryCategory.GM_SCREEN -> R.drawable.ic_category_gm_screen
    EntryCategory.ORGANIZED_PLAY -> R.drawable.ic_category_organized_play
    EntryCategory.ACTIONS -> R.drawable.ic_category_actions
    EntryCategory.BESTIARY -> R.drawable.ic_category_bestiary
    EntryCategory.CAMPAIGN_FEATURES -> R.drawable.ic_category_campaign_features
    EntryCategory.EQUIPMENT -> R.drawable.ic_category_equipment
    EntryCategory.FEATS -> R.drawable.ic_category_feats
    EntryCategory.HAZARDS -> R.drawable.ic_category_hazards
    EntryCategory.SPELLS -> R.drawable.ic_category_spells
    EntryCategory.CONDITIONS -> R.drawable.ic_category_conditions
    EntryCategory.ANCESTRIES -> R.drawable.ic_category_ancestries
    EntryCategory.HERITAGES -> R.drawable.ic_category_heritages
    EntryCategory.BACKGROUNDS -> R.drawable.ic_category_backgrounds
    EntryCategory.CLASSES -> R.drawable.ic_category_classes
    EntryCategory.ARCHETYPES -> R.drawable.ic_category_archetypes
    EntryCategory.DEITIES -> R.drawable.ic_category_deities
    EntryCategory.DOMAINS -> R.drawable.ic_category_domains
}

/** The two emblems, read once each. A build whose Field Guide has none shows Organized Play's symbol. */
private object Emblems {
    private val pictures = ConcurrentHashMap<String, ImageBitmap>()

    fun remembered(file: String): ImageBitmap? = pictures[file]

    fun picture(assets: AssetManager, file: String): ImageBitmap? = try {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(assets, file)).asImageBitmap()
        picture.also { pictures[file] = it }
    } catch (_: IOException) {
        null
    }
}
