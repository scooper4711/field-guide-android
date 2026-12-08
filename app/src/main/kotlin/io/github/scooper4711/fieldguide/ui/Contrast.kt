package io.github.scooper4711.fieldguide.ui

import android.app.UiModeManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Whether the device asks for more contrast than usual, which Android can say from version 14. */
@Composable
fun asksForMoreContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && contrastLevel() > 0f

/** The device's contrast, from -1 to 1, kept current while the screen shows. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun contrastLevel(): Float {
    val context = LocalContext.current
    val modes = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var level by remember(modes) { mutableStateOf(modes.contrast) }
    DisposableEffect(modes) {
        val listener = UiModeManager.ContrastChangeListener { level = it }
        modes.addContrastChangeListener(context.mainExecutor, listener)
        level = modes.contrast
        onDispose { modes.removeContrastChangeListener(listener) }
    }
    return level
}
