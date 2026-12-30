package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.SourcebooksModel
import io.github.scooper4711.fieldguide.browser.SourcebookFilter
import io.github.scooper4711.fieldguide.browser.SourcebookRow
import io.github.scooper4711.fieldguide.browser.SourcebooksState

/** The user's own books, over the whole screen: where they are, how far the reading is, and every book there is. */
@Composable
fun SourcebooksScreen(model: SourcebooksModel, onDismiss: () -> Unit) {
    // What is in the folder can have changed while the app was away.
    LaunchedEffect(model) { model.refresh() }
    val whole = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    Dialog(onDismiss, whole) {
        SystemBarIcons(isLight = null)
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                PaneBar(stringResource(R.string.books_title), onBack = onDismiss)
                BookList(model)
            }
        }
    }
}

@Composable
private fun BookList(model: SourcebooksModel) {
    val state by model.state.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SourcebookFilter.ALL) }
    val rows = remember(state.rows, search, filter) { filter.rows(state.rows, search) }
    // The keyboard would cover what is found below the buttons, so they make room while somebody searches.
    val isSearching = search.isNotBlank() || WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LazyColumn(Modifier.fillMaxSize(), rememberListThatReturns(isSearching)) {
        if (!isSearching) item(key = "source") { BookSource(state, model) }
        if (state.isListBroken) {
            item { Text(stringResource(R.string.books_list_broken), Modifier.padding(16.dp)) }
            return@LazyColumn
        }
        if (!isSearching) items(state.added, key = { it.file.address }) { AddedPdfItem(it, model::tryAgain) }
        // The key keeps the keyboard up when the items above it go.
        item(key = "search") {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SearchField(search, stringResource(R.string.search_hint_names)) { search = it }
            FilterChoice(filter) { filter = it }
        }
        bookRows(state, rows, model) { NothingLeft(filter, search) }
    }
}

/** A list that goes back to its top after a search, or the buttons there would seem to be gone. */
@Composable
private fun rememberListThatReturns(isSearching: Boolean): LazyListState {
    val list = rememberLazyListState()
    var hasSearched by remember { mutableStateOf(false) }
    LaunchedEffect(isSearching) {
        if (hasSearched && !isSearching) list.scrollToItem(0)
        hasSearched = isSearching
    }
    return list
}

private fun LazyListScope.bookRows(
    state: SourcebooksState, rows: List<SourcebookRow>, model: SourcebooksModel, nothingLeft: @Composable () -> Unit,
) {
    if (rows.isEmpty() && state.rows.isNotEmpty()) item { nothingLeft() }
    items(rows, key = { it.book.title }) { SourcebookItem(it, model::tryAgain) }
}

@Composable
private fun FilterChoice(chosen: SourcebookFilter, onChoose: (SourcebookFilter) -> Unit) {
    val titles = listOf(R.string.books_all, R.string.books_processed, R.string.books_not_processed)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        SourcebookFilter.entries.zip(titles).forEachIndexed { index, (filter, title) ->
            SegmentedButton(
                selected = filter == chosen,
                onClick = { onChoose(filter) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = titles.size),
                icon = {},
            ) { Text(stringResource(title)) }
        }
    }
}

@Composable
private fun NothingLeft(filter: SourcebookFilter, search: String) {
    val text = when {
        search.isNotBlank() || filter == SourcebookFilter.ALL -> stringResource(R.string.books_no_match, search)
        filter == SourcebookFilter.PROCESSED -> stringResource(R.string.books_none_processed)
        else -> stringResource(R.string.books_all_processed)
    }
    Text(text, Modifier.padding(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
}
