package io.github.scooper4711.fieldguide.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.scooper4711.fieldguide.CatalogViewModel

/** From this width the sidebar, the list and the page show side by side, as on the iPad. */
private val sideBySideWidth = 900.dp

@Composable
fun FieldGuideScreen(holder: CatalogViewModel = viewModel()) {
    val model = rememberScreenModel(holder.browser)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val failure = model.failure
        when {
            failure != null -> Notice(failure)
            model.browse.isLoading -> Loading()
            else -> Panes(model)
        }
    }
}

@Composable
private fun Panes(model: ScreenModel) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (maxWidth >= sideBySideWidth) SideBySide(model) else OneAtATime(model)
    }
    model.trait?.let { TraitDialog(it, onLink = linkFollower(model), onDismiss = model.browser::closeTrait) }
}

/** A tablet in landscape: the sidebar, the list and the page in three columns. */
@Composable
private fun SideBySide(model: ScreenModel) {
    BackHandler(enabled = model.pages.size > 1, onBack = model.browser::back)
    Row(Modifier.fillMaxSize()) {
        Sidebar(model, Modifier.width(230.dp).fillMaxHeight())
        VerticalDivider()
        ListPane(model, Modifier.width(340.dp).fillMaxHeight())
        VerticalDivider()
        PagePane(model, Modifier.weight(1f).fillMaxHeight(), canLeaveFirstPage = false)
    }
}

/** A phone, or a tablet held upright: the sidebar, then the list, then the page, each on the whole screen. */
@Composable
private fun OneAtATime(model: ScreenModel) {
    // The app opens on the sidebar. A category is always chosen, so whether its list shows is kept here.
    var showsSidebar by rememberSaveable { mutableStateOf(true) }
    val showsList = model.search.isOpen || !showsSidebar
    // Goes one screen back: from a page to the one before it or the list, from a list to the sidebar.
    val leave = {
        when {
            model.pages.isNotEmpty() -> model.browser.back()
            model.search.isOpen -> model.browser.closeSearch()
            else -> showsSidebar = true
        }
    }
    BackHandler(enabled = model.pages.isNotEmpty() || showsList, onBack = leave)
    when {
        model.pages.isNotEmpty() -> PagePane(model, Modifier.fillMaxSize(), canLeaveFirstPage = true)
        showsList -> ListPane(model, Modifier.fillMaxSize(), onBack = leave)
        else -> Sidebar(model, Modifier.fillMaxSize(), onCategory = { showsSidebar = false })
    }
}

@Composable
private fun ListPane(model: ScreenModel, modifier: Modifier, onBack: (() -> Unit)? = null) {
    if (model.search.isOpen) GlobalSearchPane(model, modifier, onBack) else EntryListPane(model, modifier, onBack)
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
