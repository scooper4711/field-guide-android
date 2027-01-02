package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.BrowseState
import io.github.scooper4711.fieldguide.browser.FacetControl
import io.github.scooper4711.fieldguide.browser.LevelBounds
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.FacetOptions

/**
 * The category's filters: the level range, then each facet with the control that suits how many values it has,
 * those with a field last.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(browse: BrowseState, onQuery: (EntryQuery) -> Unit, onDismiss: () -> Unit) {
    val category = browse.category ?: return
    val options = remember(browse.entries, category) { FacetOptions(browse.entries, Facet.common + category.facets) }
    val values = remember(options) {
        FacetControl.ordered(Facet.common + category.facets, options).associateWith { options.values(of = it) }
    }
    val levels = remember(browse.entries) { FacetOptions.levelRange(of = browse.entries) }
    val filters = Filters(options, browse.query, onQuery)
    // The sheet opens whole: half open, as it would on a tablet on its side, it keeps its fields under the keyboard.
    val whole = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = whole) {
        // The keyboard's room comes off the sheet, so a field at its foot scrolls above the keyboard.
        Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)) {
            SheetTitle(browse, onQuery)
            if (category.hasLevels && levels != null) LevelRange(browse.query, levels, onQuery)
            values.forEach { (facet, itsValues) -> FacetFilter(FacetChoice(facet, itsValues, filters)) }
        }
    }
}

@Composable
private fun SheetTitle(browse: BrowseState, onQuery: (EntryQuery) -> Unit) {
    TitledRow({ Text(stringResource(R.string.filters), style = MaterialTheme.typography.titleLarge) }) {
        val count = stringResource(R.string.filters_count, browse.results.size, browse.entries.size)
        Text(count, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onQuery(browse.query.unfiltered()) }, enabled = browse.query.isFiltered) {
            Text(stringResource(R.string.filters_clear))
        }
    }
}

/**
 * A title with its controls at the other end of the line, or below it where they don't fit beside it: with large
 * text, a title squeezed in beside them would break up into single letters (#69).
 */
@Composable
private fun TitledRow(title: @Composable () -> Unit, controls: @Composable RowScope.() -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        title()
        Row(verticalAlignment = Alignment.CenterVertically, content = controls)
    }
}

/** The lowest and the highest level to list, as two menus: "5 – 8". */
@Composable
private fun LevelRange(query: EntryQuery, levels: IntRange, onQuery: (EntryQuery) -> Unit) {
    val lower = query.minimumLevel ?: levels.first
    val upper = query.maximumLevel ?: levels.last
    TitledRow({ FacetTitle(stringResource(R.string.level)) }) {
        val lowest = LevelBounds.lowerChoices(levels, upper)
        LevelMenu(LevelEnd(stringResource(R.string.level_lowest), lower, lowest), levels) {
            onQuery(query.copy(minimumLevel = LevelBounds.limit(it, unset = levels.first)))
        }
        Text("–", Modifier.padding(horizontal = 8.dp))
        val highest = LevelBounds.upperChoices(levels, lower)
        LevelMenu(LevelEnd(stringResource(R.string.level_highest), upper, highest), levels) {
            onQuery(query.copy(maximumLevel = LevelBounds.limit(it, unset = levels.last)))
        }
    }
}

/** One end of the level range: its name for a screen reader, the level it is at, and the levels it may take. */
private class LevelEnd(val title: String, val level: Int, val allowed: IntRange)

/** One end of the level range as a menu of every level; the levels that would reverse the range are grayed out. */
@Composable
private fun LevelMenu(end: LevelEnd, levels: IntRange, onChoose: (Int) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val description = stringResource(R.string.level_end, end.title, end.level)
    Box {
        OutlinedButton(onClick = { isOpen = true },
                       modifier = Modifier.semantics { contentDescription = description }) {
            Text("${end.level}")
            MenuArrow()
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            levels.forEach { level ->
                DropdownMenuItem(
                    text = { Text("$level") },
                    onClick = {
                        isOpen = false
                        onChoose(level)
                    },
                    enabled = level in end.allowed,
                    leadingIcon = { if (level == end.level) Check() },
                )
            }
        }
    }
}

/** One facet: its title, the control that suits how many values it has, and All or Any where that applies. */
@Composable
private fun FacetFilter(choice: FacetChoice) {
    when (FacetControl.of(choice.values.size)) {
        FacetControl.MENU -> TitledRow({ FacetTitle(choice.facet.title) }) { FacetMenu(choice) }
        FacetControl.PILLS -> {
            FacetTitle(choice.facet.title)
            FacetPills(choice)
        }
        FacetControl.FIELD -> {
            FacetTitle(choice.facet.title)
            FacetField(choice)
        }
    }
    if (choice.facet.holdsSeveral) AllOrAny(choice)
}

/** Whether an entry needs every chosen value of the facet or any one of them. */
@Composable
private fun AllOrAny(choice: FacetChoice) {
    val titles = listOf(true to stringResource(R.string.all_of_these), false to stringResource(R.string.any_of_these))
    // The whole width: left to itself the row is too narrow for its two titles.
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        titles.forEachIndexed { index, (requiresAll, title) ->
            SegmentedButton(
                selected = choice.requiresAll == requiresAll,
                onClick = { choice.require(requiresAll) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = titles.size),
                icon = {},
            ) { Text(title, maxLines = 1) }
        }
    }
}

@Composable
private fun FacetTitle(title: String) {
    Text(title, Modifier.padding(top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
}

/** The mark beside what is chosen in a menu, or beside what is done; a screen reader says `description`. */
@Composable
fun Check(description: String = stringResource(R.string.chosen)) {
    Icon(painterResource(R.drawable.ic_check), contentDescription = description)
}

/** The arrow at the end of a button that opens a menu. A screen reader hears the button's own words. */
@Composable
fun MenuArrow() {
    Icon(painterResource(R.drawable.ic_menu_arrow), contentDescription = null)
}
