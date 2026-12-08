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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.scooper4711.fieldguide.CatalogViewModel

/** From this width the sidebar, the list and the page show side by side, as on the iPad. */
private val sideBySideWidth = 900.dp

/** From this height a link's page shows in a popover; in a lower window, in a sheet. */
private val popoverHeight = 600.dp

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
        val isSideBySide = maxWidth >= sideBySideWidth
        if (isSideBySide) SideBySide(model) else OneAtATime(model)
        // A linked page shows beside its link where there is room for it over or under the link, else in a sheet:
        // a phone on its side is wide enough for the columns but leaves a popover a strip.
        val hasRoomForPopover = isSideBySide && maxHeight >= popoverHeight
        model.peek?.let { if (hasRoomForPopover) PeekPopover(it, model) else PeekSheet(it, model) }
    }
}

/** A tablet in landscape: the sidebar, the list and the page in three columns. */
@Composable
private fun SideBySide(model: ScreenModel) {
    BackHandler(enabled = model.canGoBack, onBack = model.browser::back)
    Row(Modifier.fillMaxSize()) {
        Sidebar(model, Modifier.width(230.dp).fillMaxHeight())
        VerticalDivider()
        ListPane(model, Modifier.width(340.dp).fillMaxHeight())
        VerticalDivider()
        PagePane(model, Modifier.weight(1f).fillMaxHeight(), closes = false)
    }
}

/** A phone, or a tablet held upright: the sidebar, then the list, then the page, each on the whole screen. */
@Composable
private fun OneAtATime(model: ScreenModel) {
    // A category is always chosen, so the browser says whether its list or the sidebar shows.
    val showsList = model.search.isOpen || model.browse.isListOpen
    BackHandler(enabled = model.page != null || showsList) { leave(model) }
    when {
        model.page != null -> PagePane(model, Modifier.fillMaxSize(), closes = true)
        showsList -> ListPane(model, Modifier.fillMaxSize(), onBack = { leave(model) })
        else -> Sidebar(model, Modifier.fillMaxSize())
    }
}

/** Goes one screen back: from a page to the entry left for it or to the list, from a list to the sidebar. */
private fun leave(model: ScreenModel) {
    when {
        model.page != null -> model.browser.back()
        model.search.isOpen -> model.browser.closeSearch()
        else -> model.browser.leaveList()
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
