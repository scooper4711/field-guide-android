package io.github.scooper4711.fieldguide

import android.app.Application
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.bundleOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.scooper4711.fieldguide.browser.Browser
import io.github.scooper4711.fieldguide.browser.BrowserEnvironment
import io.github.scooper4711.tabletopkit.skins.SkinStyle
import io.github.scooper4711.fieldguide.ui.skin.AppSkins
import io.github.scooper4711.fieldguide.ui.skin.StyleChoice
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val SCREEN = "screen"
private const val SNAPSHOT = "snapshot"

/**
 * Keeps the browser, with the catalog it holds open, and the painted skins across the activity's restarts. What is
 * on screen goes to the system when it asks, so it survives the app's process too.
 */
class CatalogViewModel(app: Application, saved: SavedStateHandle) : AndroidViewModel(app) {
    private val application = app as FieldGuideApplication
    private val store = DeviceChoiceStore(application)

    val browser = Browser(
        viewModelScope,
        BrowserEnvironment(
            choices = store,
            saved = saved.get<Bundle>(SCREEN)?.getString(SNAPSHOT),
            lore = application.pageLore,
        ) { CatalogInstaller(application).install() },
    )

    /** The painted skins the build ships, read when first drawn. */
    val skins = AppSkins(application.assets)

    /** The user's own books. */
    val sourcebooks = SourcebooksModel(application.sourcebooks, application.contentResolver, viewModelScope)

    private val styleChoice = StyleChoice(store)

    /** Painted or Flat, as the user chose on this device. */
    var style by mutableStateOf(styleChoice.style)
        private set

    fun chooseStyle(chosen: SkinStyle) {
        styleChoice.style = chosen
        style = chosen
    }

    init {
        saved.setSavedStateProvider(SCREEN) { bundleOf(SNAPSHOT to browser.snapshot()) }
        browser.start()
        viewModelScope.launch {
            // The first is only how it stands now.
            application.sourcebooks.loreChanges.drop(1).collect { browser.readAgain() }
        }
    }

    override fun onCleared() {
        browser.close()
    }
}
