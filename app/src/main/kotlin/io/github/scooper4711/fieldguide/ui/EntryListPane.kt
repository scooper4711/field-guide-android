package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.BrowseState
import io.github.scooper4711.fieldguide.browser.ListRow
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.skins.SkinFace
import io.github.scooper4711.fieldguide.skins.SkinSlot
import io.github.scooper4711.fieldguide.ui.skin.LocalSkin
import io.github.scooper4711.fieldguide.ui.skin.Skin
import io.github.scooper4711.fieldguide.ui.skin.SkinInked
import io.github.scooper4711.fieldguide.ui.skin.color
import io.github.scooper4711.fieldguide.ui.skin.skinFace
import kotlinx.coroutines.flow.first

/** A category's entries, with the search field and the sort and filter buttons above them. */
@Composable
fun EntryListPane(
    model: ScreenModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCategories: (() -> Unit)? = null,
) {
    val browse = model.browse
    var showsFilters by remember { mutableStateOf(false) }
    Column(modifier) {
        // With the categories' button the bar has no room for the count beside a title: it goes under it.
        val count = "${browse.results.size}"
        val under = if (onCategories == null) "" else count
        PaneBar(title = browse.category?.title.orEmpty(), onBack, onCategories, under) {
            // Where the sidebar isn't beside the list, its search isn't at hand.
            if (onBack != null || onCategories != null) SearchEverythingButton(model.browser::openSearch)
            if (under.isEmpty()) Count(count)
            SortMenu(browse, model.browser::update)
            FilterButton(isOn = browse.query.isFiltered, onClick = { showsFilters = true })
        }
        SearchField(
            text = browse.query.text,
            hint = stringResource(
                if (browse.query.searchesText) R.string.search_hint_text else R.string.search_hint_names,
            ),
            onText = { model.browser.update(browse.query.copy(text = it)) },
        )
        EntryRows(model, Modifier.weight(1f))
    }
    if (showsFilters) {
        SystemLook { FilterSheet(browse, onQuery = model.browser::update, onDismiss = { showsFilters = false }) }
    }
}

/** The results as rows: under their sections where the category has them, else in one flat list. */
@Composable
private fun EntryRows(model: ScreenModel, modifier: Modifier) {
    val browse = model.browse
    val rows = remember(browse.results, browse.category) { ListRow.of(browse.results, browse.category?.sectionOrder) }
    val openID = model.page?.page?.id
    val place = model.listPlace(browse)
    // The row of the entry that shows, or showed last, comes into view when another entry opens or another list
    // has loaded, as after a search group's All or a link. Typing a search leaves the list where it is.
    LaunchedEffect(browse.inView, browse.entries, rows.isEmpty(), place) {
        val position = browse.inView?.let { ListRow.position(it, rows) } ?: return@LaunchedEffect
        // A list that has just come back, as on a phone after a page, has laid out nothing yet: it waits, and
        // stays where it was left when the row is in view there.
        val visible = snapshotFlow { place.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
        if (visible.none { it.index == position }) place.scrollToItem(position)
    }
    LazyColumn(modifier, state = place) {
        items(rows, key = { it.key }, contentType = { it::class }) { row ->
            when (row) {
                is ListRow.Title -> SectionTitle(row.text)
                is ListRow.Entry -> EntryRow(row.entry, isOpen = row.entry.id == openID, model.browser::open)
            }
        }
    }
}

@Composable
private fun SearchEverythingButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.search_everything),
             tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Count(count: String) {
    Text(count, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * A pane's title, with `subtitle` under it when given, and buttons after it. Before it, a Back button when there is
 * somewhere to go back to, or a button for the categories where the sidebar is hidden.
 */
@Composable
fun PaneBar(
    title: String,
    onBack: (() -> Unit)?,
    onCategories: (() -> Unit)? = null,
    subtitle: String = "",
    buttons: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
        }
        if (onCategories != null) {
            IconButton(onClick = onCategories) {
                Icon(painterResource(R.drawable.ic_menu), contentDescription = stringResource(R.string.categories))
            }
        }
        PaneTitle(title, subtitle, Modifier.weight(1f))
        buttons()
    }
}

/** One line, or, over a subtitle, up to two, so a long category's name stays whole in a narrow bar. */
@Composable
private fun PaneTitle(title: String, subtitle: String, modifier: Modifier) {
    val hasSubtitle = subtitle.isNotEmpty()
    Column(modifier.padding(horizontal = if (hasSubtitle) 4.dp else 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = if (hasSubtitle) 2 else 1,
             overflow = TextOverflow.Ellipsis)
        if (hasSubtitle) Count(subtitle)
    }
}

@Composable
fun SearchField(text: String, hint: String, modifier: Modifier = Modifier, onText: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        placeholder = { Text(hint) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onText("") }) {
                    val description = stringResource(R.string.search_clear)
                    Icon(painterResource(R.drawable.ic_close), contentDescription = description)
                }
            }
        },
        singleLine = true,
    )
}

@Composable
private fun FilterButton(isOn: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        val description = stringResource(if (isOn) R.string.filters_on else R.string.filters)
        Icon(painterResource(R.drawable.ic_filter), contentDescription = description,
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
            Icon(painterResource(R.drawable.ic_sort), contentDescription = stringResource(R.string.sort_options))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            CheckedItem(stringResource(R.string.sort_by_name), query.sort == EntryQuery.Sort.NAME) {
                choose(query.copy(sort = EntryQuery.Sort.NAME))
            }
            if (browse.category?.hasLevels == true) {
                CheckedItem(stringResource(R.string.sort_by_level), query.sort == EntryQuery.Sort.LEVEL) {
                    choose(query.copy(sort = EntryQuery.Sort.LEVEL))
                }
            }
            HorizontalDivider()
            CheckedItem(stringResource(R.string.search_names), !query.searchesText) {
                choose(query.copy(searchesText = false))
            }
            CheckedItem(stringResource(R.string.search_text), query.searchesText) {
                choose(query.copy(searchesText = true))
            }
        }
    }
}

@Composable
private fun CheckedItem(title: String, isChecked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(title) },
        onClick = onClick,
        trailingIcon = {
            if (isChecked) Check()
        },
    )
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
         style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** One entry in a list: its picture, name and subtitle; on the skin's banner when painted. */
@Composable
fun EntryRow(entry: EntrySummary, isOpen: Boolean, onOpen: (String) -> Unit) {
    val skin = LocalSkin.current
    val face = skin.face(if (isOpen) SkinSlot.BANNER_ROW_SELECTED else SkinSlot.BANNER_ROW)
    if (face == null) FlatEntryRow(entry, isOpen, onOpen) else PaintedEntryRow(entry, face, skin, onOpen)
}

/**
 * A row on its banner, across the whole row, over the ground of the background so the banner's cut-out shape
 * shows that color, as a painted list on the iPad. The row keeps room for the banner's slope.
 */
@Composable
private fun PaintedEntryRow(entry: EntrySummary, face: SkinFace, skin: Skin, onOpen: (String) -> Unit) {
    val ground = skin.face(SkinSlot.BACKGROUND)?.ground?.color ?: Color.Transparent
    Box(Modifier.fillMaxWidth().background(ground).skinFace(face, skin.pictures).clickable { onOpen(entry.id) }) {
        SkinInked(face) {
            ListItem(
                supportingContent = { Text(entry.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = { Thumbnail(entry) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.padding(horizontal = PAINTED_ROW_INSET),
            ) { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** Clears a banner's slope and a plate's points: Field Guide's `EntryRowStyle.inset`. */
private val PAINTED_ROW_INSET = 12.dp

@Composable
private fun FlatEntryRow(entry: EntrySummary, isOpen: Boolean, onOpen: (String) -> Unit) {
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
