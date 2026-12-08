package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.BrowseState
import io.github.scooper4711.fieldguide.CatalogViewModel
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.catalog.EntryGroup
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.EntrySummary

/** A category's entries, with the search field and the sort and filter buttons above them. */
@Composable
fun EntryListPane(model: CatalogViewModel, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val browse = model.browse
    var showsFilters by remember { mutableStateOf(false) }
    Column(modifier) {
        PaneBar(title = browse.category?.title.orEmpty(), onBack = onBack) {
            Text("${browse.results.size}", style = MaterialTheme.typography.labelLarge,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
            SortMenu(browse, model::update)
            FilterButton(isOn = browse.query.isFiltered, onClick = { showsFilters = true })
        }
        SearchField(
            text = browse.query.text,
            hint = if (browse.query.searchesText) "Search text" else "Search names",
            onText = { model.update(browse.query.copy(text = it)) },
        )
        LazyColumn(Modifier.weight(1f)) {
            entryRows(browse, openID = model.pages.firstOrNull()?.page?.id, onOpen = model::open)
        }
    }
    if (showsFilters) FilterSheet(browse, onQuery = model::update, onDismiss = { showsFilters = false })
}

/** A pane's title with a Back button before it, when there is somewhere to go back to, and buttons after it. */
@Composable
fun PaneBar(title: String, onBack: (() -> Unit)?, buttons: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
        }
        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleLarge,
             maxLines = 1, overflow = TextOverflow.Ellipsis)
        buttons()
    }
}

@Composable
fun SearchField(text: String, hint: String, onText: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        placeholder = { Text(hint) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onText("") }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear the search")
                }
            }
        },
        singleLine = true,
    )
}

@Composable
private fun FilterButton(isOn: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_filter), contentDescription = if (isOn) "Filters, on" else "Filters",
             tint = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Sorts by name or level, and chooses between searching names and searching the entries' whole text. */
@Composable
private fun SortMenu(browse: BrowseState, onQuery: (EntryQuery) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val query = browse.query
    fun choose(changed: EntryQuery) {
        isOpen = false
        onQuery(changed)
    }
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(painterResource(R.drawable.ic_sort), contentDescription = "Sort and search options")
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            CheckedItem("Sort by Name", query.sort == EntryQuery.Sort.NAME) {
                choose(query.copy(sort = EntryQuery.Sort.NAME))
            }
            if (browse.category?.hasLevels == true) {
                CheckedItem("Sort by Level", query.sort == EntryQuery.Sort.LEVEL) {
                    choose(query.copy(sort = EntryQuery.Sort.LEVEL))
                }
            }
            HorizontalDivider()
            CheckedItem("Search Names", !query.searchesText) { choose(query.copy(searchesText = false)) }
            CheckedItem("Search Text", query.searchesText) { choose(query.copy(searchesText = true)) }
        }
    }
}

@Composable
private fun CheckedItem(title: String, isChecked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(title) },
        onClick = onClick,
        trailingIcon = {
            if (isChecked) Icon(painterResource(R.drawable.ic_check), contentDescription = "Chosen")
        },
    )
}

/** The results as rows: under their sections where the category has them, else in one flat list. */
private fun LazyListScope.entryRows(browse: BrowseState, openID: String?, onOpen: (String) -> Unit) {
    val order = browse.category?.sectionOrder
    if (order == null) {
        items(browse.results, key = { it.id }) { EntryRow(it, isOpen = it.id == openID, onOpen) }
        return
    }
    EntryGroup.bySection(browse.results, order).forEach { group ->
        if (group.title.isNotEmpty()) item(key = "section:${group.title}") { SectionTitle(group.title) }
        items(group.entries, key = { it.id }) { EntryRow(it, isOpen = it.id == openID, onOpen) }
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
         style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** One entry in a list: its picture, name and subtitle. */
@Composable
fun EntryRow(entry: EntrySummary, isOpen: Boolean, onOpen: (String) -> Unit) {
    val colors = if (isOpen) {
        ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    } else {
        ListItemDefaults.colors()
    }
    ListItem(
        supportingContent = { Text(entry.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { Thumbnail(entry) },
        colors = colors,
        modifier = Modifier.clickable { onOpen(entry.id) },
    ) { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}
