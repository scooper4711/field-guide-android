package io.github.scooper4711.fieldguide.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.browser.ScreenLayout
import io.github.scooper4711.tabletopkit.skins.compose.LocalSkin
import kotlinx.coroutines.launch

/** The screens in as many columns as the window has room for, and a linked page over them. */
@Composable
fun Panes(model: ScreenModel) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val layout = ScreenLayout.of(maxWidth.value, maxHeight.value)
        when (layout) {
            ScreenLayout.THREE_PANES -> ThreePanes(model)
            ScreenLayout.TWO_PANES -> TwoPanes(model)
            ScreenLayout.ONE_PANE -> OnePane(model)
        }
        // A linked page shows beside its link where there is room for it over or under the link, else in a sheet:
        // a phone on its side is wide enough for the columns but leaves a popover a strip.
        val hasRoomForPopover = layout.hasRoomForPopover(maxHeight.value)
        model.peek?.let { if (hasRoomForPopover) PeekPopover(it, model) else PeekSheet(it, model) }
    }
}

/** A tablet in landscape: the sidebar, the list and the page in three columns. */
@Composable
private fun ThreePanes(model: ScreenModel) {
    BackHandler(enabled = model.canGoBack, onBack = model.browser::back)
    Row(Modifier.fillMaxSize()) {
        val width = ScreenLayout.sidebarWidth(LocalDensity.current.fontScale).dp
        Sidebar(model, Modifier.width(width).fillMaxHeight())
        VerticalDivider()
        ListAndPage(model, Modifier.weight(1f))
    }
}

/** A tablet held upright: the list and the page, with the sidebar in a drawer over them. */
@Composable
private fun TwoPanes(model: ScreenModel) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = model.canGoBack, onBack = model.browser::back)
    ModalNavigationDrawer(
        drawerState = drawer,
        // Open, it can be swiped away; closed, a swipe from the edge is the system's Back.
        gesturesEnabled = drawer.isOpen,
        drawerContent = { CategoryDrawer(model, drawer) },
    ) {
        ListAndPage(model, Modifier.fillMaxSize(), onCategories = { scope.launch { drawer.open() } })
    }
}

/** The sidebar on the screen's background; a choice of a category or of Search Everything closes it. */
@Composable
private fun CategoryDrawer(model: ScreenModel, drawer: DrawerState) {
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
    // The drawer is inside the screen's own insets already.
    val width = ScreenLayout.drawerWidth(LocalDensity.current.fontScale).dp
    ModalDrawerSheet(Modifier.width(width), windowInsets = WindowInsets(0, 0, 0, 0)) {
        Background(LocalSkin.current) {
            Sidebar(model, Modifier.fillMaxSize(), onChosen = { scope.launch { drawer.close() } })
        }
    }
}

/** The list's column and the page's; `onCategories` is given where the sidebar isn't beside them. */
@Composable
private fun ListAndPage(
    model: ScreenModel,
    modifier: Modifier,
    onCategories: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier) {
        val listWidth = ScreenLayout.listWidth(maxWidth.value).dp
        Row(Modifier.fillMaxSize()) {
            ListPane(model, Modifier.width(listWidth).fillMaxHeight(), onCategories = onCategories)
            VerticalDivider()
            PagePane(model, Modifier.weight(1f).fillMaxHeight(), closes = false)
        }
    }
}

/** A phone: the sidebar, then the list, then the page, each on the whole screen. */
@Composable
private fun OnePane(model: ScreenModel) {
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
private fun ListPane(
    model: ScreenModel,
    modifier: Modifier,
    onBack: (() -> Unit)? = null,
    onCategories: (() -> Unit)? = null,
) {
    if (model.search.isOpen) {
        GlobalSearchPane(model, modifier, onBack, onCategories)
    } else {
        EntryListPane(model, modifier, onBack, onCategories)
    }
}
