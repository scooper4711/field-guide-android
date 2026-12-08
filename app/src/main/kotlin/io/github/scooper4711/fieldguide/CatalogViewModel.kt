package io.github.scooper4711.fieldguide

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.scooper4711.fieldguide.browser.Browser
import io.github.scooper4711.fieldguide.browser.BrowserEnvironment
import io.github.scooper4711.fieldguide.skins.SkinStyle
import io.github.scooper4711.fieldguide.ui.skin.AppSkins
import io.github.scooper4711.fieldguide.ui.skin.StyleChoice

/** Keeps the browser, with the catalog it holds open, and the painted skins across the activity's restarts. */
class CatalogViewModel(application: Application) : AndroidViewModel(application) {
    private val store = DeviceChoiceStore(application)

    val browser = Browser(
        viewModelScope,
        BrowserEnvironment(choices = store) { CatalogInstaller(application).install() },
    )

    /** The painted skins the build ships, read when first drawn. */
    val skins = AppSkins(application.assets)

    private val styleChoice = StyleChoice(store)

    /** Painted or Flat, as the user chose on this device. */
    var style by mutableStateOf(styleChoice.style)
        private set

    fun chooseStyle(chosen: SkinStyle) {
        styleChoice.style = chosen
        style = chosen
    }

    init {
        browser.start()
    }

    override fun onCleared() {
        browser.close()
    }
}
