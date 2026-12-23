package io.github.scooper4711.fieldguide.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.GameSystem

/**
 * A category's icon: a symbol, except Organized Play, which shows the Society emblem of the system shown. Either
 * is drawn in the row's color. It is decoration: the row's title names the category.
 */
@Composable
fun CategoryIcon(category: EntryCategory, system: GameSystem) {
    // The size is given: an emblem is a picture with a size of its own, which an icon would take.
    val picture = IconChoice(category, system).picture
    Icon(painterResource(picture), contentDescription = null, modifier = Modifier.size(SIDE))
}

/** How large Material draws an icon. */
private val SIDE = 24.dp

/** A category shown for a system, whose [picture] is a lookup, as the Swift's `EntryCategory.symbol` is. */
private data class IconChoice(val category: EntryCategory, val system: GameSystem) {
    /**
     * The Material Symbol nearest the SF Symbol the category has on the iPad. Organized Play's is a Society emblem,
     * a copy of Field Guide's largest rendering of it (240 pixels high).
     */
    @get:DrawableRes
    val picture: Int get() = when (category) {
        EntryCategory.GM_SCREEN -> R.drawable.ic_category_gm_screen
        EntryCategory.ORGANIZED_PLAY -> when (system) {
            GameSystem.PATHFINDER -> R.drawable.organized_play_pf2e
            GameSystem.STARFINDER -> R.drawable.organized_play_sf2e
        }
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
}
