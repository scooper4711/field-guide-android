package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.browser.BrowseState
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.FacetOptions
import io.github.scooper4711.fieldguide.catalog.TextOrder

/** A facet with more values than this gets a field to find them by name, and shows only the first matches. */
private const val VALUES_SHOWN = 30

/** The category's filters: level, rarity, traits, source and its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(browse: BrowseState, onQuery: (EntryQuery) -> Unit, onDismiss: () -> Unit) {
    val category = browse.category ?: return
    val facets = Facet.common + category.facets
    val options = remember(browse.entries) { FacetOptions(browse.entries, facets) }
    val levels = remember(browse.entries) { FacetOptions.levelRange(of = browse.entries) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            SheetTitle(browse, onQuery)
            if (category.hasLevels && levels != null) LevelRange(browse.query, levels, onQuery)
            facets.forEach { FacetChoices(it, options, browse.query, onQuery) }
        }
    }
}

@Composable
private fun SheetTitle(browse: BrowseState, onQuery: (EntryQuery) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Filters", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Text("${browse.results.size} of ${browse.entries.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onQuery(browse.query.unfiltered()) }, enabled = browse.query.isFiltered) {
            Text("Clear")
        }
    }
}

@Composable
private fun LevelRange(query: EntryQuery, levels: IntRange, onQuery: (EntryQuery) -> Unit) {
    FacetTitle("Level")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LevelMenu("Lowest", query.minimumLevel, levels) { onQuery(query.copy(minimumLevel = it)) }
        LevelMenu("Highest", query.maximumLevel, levels) { onQuery(query.copy(maximumLevel = it)) }
    }
}

/** A button that names one end of the level range and opens the levels to choose from; "Any" is no limit. */
@Composable
private fun LevelMenu(title: String, level: Int?, levels: IntRange, onChoose: (Int?) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    fun choose(chosen: Int?) {
        isOpen = false
        onChoose(chosen)
    }
    Box {
        OutlinedButton(onClick = { isOpen = true }) { Text("$title: ${level ?: "Any"}") }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(text = { Text("Any") }, onClick = { choose(null) })
            levels.forEach { value -> DropdownMenuItem(text = { Text("$value") }, onClick = { choose(value) }) }
        }
    }
}

/** One facet's values as chips, with how many entries have each. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacetChoices(facet: Facet, options: FacetOptions, query: EntryQuery, onQuery: (EntryQuery) -> Unit) {
    val values = options.values(of = facet)
    if (values.isEmpty()) return
    var search by remember(facet) { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FacetTitle(facet.title, Modifier.weight(1f))
        if (facet.holdsSeveral) AllOrAny(facet, query, onQuery)
    }
    if (values.size > VALUES_SHOWN) {
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                          placeholder = { Text("Find ${facet.title.lowercase()}") })
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown(values, chosen = query.chosen(facet), search).forEach { value ->
            FilterChip(
                selected = value in query.chosen(facet),
                onClick = { onQuery(query.toggling(value, facet)) },
                label = { Text("$value (${options.count(of = value, facet = facet)})") },
            )
        }
    }
}

/** The chosen values, then the values whose name has `search` in it, up to `VALUES_SHOWN`. */
private fun shown(values: List<String>, chosen: Set<String>, search: String): List<String> {
    if (values.size <= VALUES_SHOWN) return values
    val wanted = TextOrder.folded(search.trim())
    val matching = values.filter { it !in chosen && wanted in TextOrder.folded(it) }
    return values.filter(chosen::contains) + matching.take(VALUES_SHOWN)
}

/** Whether an entry needs every chosen value of the facet or any one of them. */
@Composable
private fun AllOrAny(facet: Facet, query: EntryQuery, onQuery: (EntryQuery) -> Unit) {
    val requiresAll = query.requiresAll(facet)
    TextButton(onClick = { onQuery(query.copy(matchAll = query.matchAll + (facet to !requiresAll))) }) {
        Text(if (requiresAll) "Match: All" else "Match: Any")
    }
}

@Composable
private fun FacetTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.padding(top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
}
