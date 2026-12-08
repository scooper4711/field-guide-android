package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.catalog.GameSystem
import io.github.scooper4711.fieldguide.skins.SkinStyle
import io.github.scooper4711.fieldguide.ui.skin.LocalStylePicker
import io.github.scooper4711.fieldguide.ui.skin.StylePicker
import kotlinx.coroutines.flow.first

/**
 * Pathfinder or Starfinder, the search across everything, the categories and About. `onChosen` follows a choice
 * that changes what the list shows.
 */
@Composable
fun Sidebar(model: ScreenModel, modifier: Modifier = Modifier, onChosen: () -> Unit = {}) {
    var showsAbout by rememberSaveable { mutableStateOf(false) }
    val browse = model.browse
    Column(modifier.padding(horizontal = 8.dp)) {
        SystemPicker(browse.system, model.browser::chooseSystem)
        NavigationDrawerItem(
            label = { Text("Search Everything") },
            icon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            selected = model.search.isOpen,
            onClick = {
                model.browser.openSearch()
                onChosen()
            },
        )
        val place = rememberLazyListState()
        // A link can show an entry of a category that is further down than the sidebar shows: bring it into view.
        LaunchedEffect(browse.category, browse.categories) {
            val chosen = browse.categories.indexOf(browse.category).takeIf { it >= 0 } ?: return@LaunchedEffect
            // A sidebar that has just come back has laid out nothing yet: it waits, and stays where it was when
            // the category shows there.
            snapshotFlow { place.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
            if (!place.showsWhole(chosen)) place.animateScrollToItem(chosen)
        }
        LazyColumn(Modifier.weight(1f), state = place) {
            items(browse.categories, key = { it.id }) { category ->
                NavigationDrawerItem(
                    label = { Text(category.title) },
                    icon = { CategoryIcon(category, browse.system) },
                    selected = category == browse.category && !model.search.isOpen,
                    onClick = {
                        model.browser.chooseCategory(category)
                        onChosen()
                    },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showsAbout = true }, Modifier.weight(1f)) { Text(stringResource(R.string.about_button)) }
            StyleMenu(LocalStylePicker.current)
        }
    }
    if (showsAbout) SystemLook { AboutDialog(onDismiss = { showsAbout = false }) }
}

/** Painted or Flat, offered only when a painted skin's art is all there: Field Guide's `StylePicker`. */
@Composable
private fun StyleMenu(picker: StylePicker) {
    if (!picker.isOffered) return
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { isOpen = true }) { Text("Style: ${picker.chosen.title}") }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            SkinStyle.entries.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style.title) },
                    onClick = {
                        isOpen = false
                        picker.choose(style)
                    },
                    trailingIcon = {
                        if (style == picker.chosen) {
                            Icon(painterResource(R.drawable.ic_check), contentDescription = "Chosen")
                        }
                    },
                )
            }
        }
    }
}

/** Whether the row at `index` shows from its top to its foot. */
private fun LazyListState.showsWhole(index: Int): Boolean {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
    return row.offset >= layoutInfo.viewportStartOffset && row.offset + row.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun SystemPicker(chosen: GameSystem, onChoose: (GameSystem) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        GameSystem.entries.forEachIndexed { index, system ->
            SegmentedButton(
                selected = system == chosen,
                onClick = { onChoose(system) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = GameSystem.entries.size),
                icon = {},
            ) { Text(system.title, maxLines = 1) }
        }
    }
}
