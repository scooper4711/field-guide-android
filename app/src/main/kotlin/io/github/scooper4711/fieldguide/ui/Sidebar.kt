package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.catalog.GameSystem

/**
 * Pathfinder or Starfinder, the search across everything, the categories and About. `onCategory` is told when a
 * category is tapped, the one that shows included.
 */
@Composable
fun Sidebar(model: ScreenModel, modifier: Modifier = Modifier, onCategory: () -> Unit = {}) {
    var showsAbout by rememberSaveable { mutableStateOf(false) }
    val browse = model.browse
    Column(modifier.padding(horizontal = 8.dp)) {
        SystemPicker(browse.system, model.browser::chooseSystem)
        NavigationDrawerItem(
            label = { Text("Search Everything") },
            icon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            selected = model.search.isOpen,
            onClick = model.browser::openSearch,
        )
        LazyColumn(Modifier.weight(1f)) {
            items(browse.categories, key = { it.id }) { category ->
                NavigationDrawerItem(
                    label = { Text(category.title) },
                    selected = category == browse.category && !model.search.isOpen,
                    onClick = {
                        model.browser.chooseCategory(category)
                        onCategory()
                    },
                )
            }
        }
        TextButton(onClick = { showsAbout = true }) { Text("About Field Guide") }
    }
    if (showsAbout) AboutDialog(onDismiss = { showsAbout = false })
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
