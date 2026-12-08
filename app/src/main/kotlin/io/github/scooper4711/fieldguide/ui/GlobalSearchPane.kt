package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.catalog.GlobalSearch

/**
 * The search across every category of the system: each category's best matches under its name. `onBack` is given
 * where the search has the whole screen, as on a phone: there a match takes the search away with it.
 */
@Composable
fun GlobalSearchPane(
    model: ScreenModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCategories: (() -> Unit)? = null,
) {
    val search = model.search
    val open = if (onBack != null) model.browser::openMatch else model.browser::open
    Column(modifier) {
        val title = stringResource(R.string.search_system, model.browse.system.title)
        PaneBar(title = title, onBack = onBack, onCategories = onCategories)
        val field = remember { FocusRequester() }
        LaunchedEffect(search.wantsFocus) {
            if (search.wantsFocus) {
                field.requestFocus()
                model.browser.searchFocused()
            }
        }
        val hint = stringResource(if (search.searchesText) R.string.search_hint_text else R.string.search_hint_names)
        SearchField(search.text, hint, Modifier.focusRequester(field)) {
            model.browser.searchEverything(it, search.searchesText)
        }
        SearchTextToo(search.searchesText) { model.browser.searchEverything(search.text, it) }
        LazyColumn(Modifier.weight(1f)) {
            search.groups.forEach { group ->
                item(key = "group:${group.category.id}") {
                    GroupTitle(group) { model.browser.chooseCategory(group.category, search.listQuery) }
                }
                items(group.entries, key = { it.id }) { entry ->
                    EntryRow(entry, isOpen = entry.id == model.page?.page?.id, open)
                }
            }
        }
    }
}

/** The switch that searches the entries' text as well as their names, as the iPad's. */
@Composable
private fun SearchTextToo(isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(isOn, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.search_text_too), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        // The row takes the tap, so TalkBack reads the label and the state as one switch.
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** A category's name and how many matches it has; a tap shows them all in the category's own list. */
@Composable
private fun GroupTitle(group: GlobalSearch.Group, onShowAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onShowAll),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(group.category.title, Modifier.weight(1f))
        if (group.total > group.entries.size) {
            Text(stringResource(R.string.show_all, group.total), Modifier.padding(end = 16.dp, top = 12.dp),
                 style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
