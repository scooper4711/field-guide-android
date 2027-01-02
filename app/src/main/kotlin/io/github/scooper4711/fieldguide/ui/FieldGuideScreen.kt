package io.github.scooper4711.fieldguide.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.scooper4711.fieldguide.CatalogViewModel
import io.github.scooper4711.tabletopkit.skins.SkinSlot
import io.github.scooper4711.tabletopkit.skins.compose.LocalSkin
import io.github.scooper4711.tabletopkit.skins.compose.LocalStylePicker
import io.github.scooper4711.tabletopkit.skins.compose.Skin
import io.github.scooper4711.tabletopkit.skins.compose.SkinInked
import io.github.scooper4711.tabletopkit.skins.compose.StylePicker
import io.github.scooper4711.tabletopkit.skins.compose.skinFace

@Composable
fun FieldGuideScreen(holder: CatalogViewModel = viewModel()) {
    val model = rememberScreenModel(holder.browser, holder.sourcebooks)
    val system = model.browse.system
    val moreContrast = asksForMoreContrast()
    val skin = remember(holder.style, system, moreContrast) {
        holder.skins.skin(holder.style, system).let { if (moreContrast) it.outlined() else it }
    }
    // Both go into static locals, which recompose all they hold when their value changes: they are made again only
    // when the style, the system or the contrast changes, not with every change of the browse state.
    val styles = remember(holder.style) { StylePicker(holder.skins.offersStyle, holder.style, holder::chooseStyle) }
    CompositionLocalProvider(LocalSkin provides skin, LocalStylePicker provides styles) {
        Background(skin) {
            val failure = model.failure
            when {
                failure != null -> Notice(failure)
                model.browse.isLoading -> Loading()
                else -> Panes(model)
            }
        }
    }
}

/**
 * The skin's background behind every pane, under the system's bars too, with its ink for what lies on it: Field
 * Guide's `skinScreen`. The app's own in Flat.
 */
@Composable
fun Background(skin: Skin, content: @Composable () -> Unit) {
    val face = skin.face(SkinSlot.BACKGROUND)
    SystemBarIcons(isLight = face?.isDark?.not())
    if (face == null) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    } else {
        Box(Modifier.fillMaxSize().skinFace(face, skin.pictures)) { SkinInked(face, content) }
    }
}

/** Dark icons in the system's bars over a light background, light ones over a dark; null follows the device. */
@Composable
fun SystemBarIcons(isLight: Boolean?) {
    val view = LocalView.current
    val isDeviceLight = !isSystemInDarkTheme()
    if (view.isInEditMode) return
    SideEffect {
        // A dialog has a window of its own, with its own bars.
        val dialog = (view.parent as? DialogWindowProvider)?.window
        val window = dialog ?: (view.context as? Activity)?.window ?: return@SideEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = isLight ?: isDeviceLight
        bars.isAppearanceLightNavigationBars = isLight ?: isDeviceLight
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/** A message in the middle of an empty pane. */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
