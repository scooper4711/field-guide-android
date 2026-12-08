package io.github.scooper4711.fieldguide

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.scooper4711.fieldguide.browser.Browser
import io.github.scooper4711.fieldguide.browser.BrowserEnvironment

/** Keeps the browser, with the catalog it holds open, across the activity's restarts. */
class CatalogViewModel(application: Application) : AndroidViewModel(application) {
    val browser = Browser(
        viewModelScope,
        BrowserEnvironment(choices = DeviceChoiceStore(application)) { CatalogInstaller(application).install() },
    )

    init {
        browser.start()
    }

    override fun onCleared() {
        browser.close()
    }
}
