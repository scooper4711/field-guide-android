package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.FacetSuggestions
import io.github.scooper4711.fieldguide.browser.singular
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.FacetOptions

/** What every filter works on: the values there are, the search as it is, and how to change it. */
class Filters(val options: FacetOptions, val query: EntryQuery, val onQuery: (EntryQuery) -> Unit)

/** One facet in the filters: its values in order, which are chosen, and how to choose. */
class FacetChoice(val facet: Facet, val values: List<String>, private val filters: Filters) {
    val chosen: Set<String> get() = filters.query.chosen(facet)

    val requiresAll: Boolean get() = filters.query.requiresAll(facet)

    /** How many of the category's entries have `value`. */
    fun count(value: String): Int = filters.options.count(of = value, facet = facet)

    /** Chooses `value`, or unchooses it when it is chosen. */
    fun toggle(value: String) = filters.onQuery(filters.query.toggling(value, facet))

    /** Asks for entries with every chosen value, or with any of them. */
    fun require(all: Boolean) =
        filters.onQuery(filters.query.copy(matchAll = filters.query.matchAll + (facet to all)))
}

/** A facet's few values as pills with their counts, each chosen or not. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FacetPills(choice: FacetChoice) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choice.values.forEach { value ->
            FilterChip(
                selected = value in choice.chosen,
                onClick = { choice.toggle(value) },
                label = { Text(stringResource(R.string.value_count, value, choice.count(value))) },
            )
        }
    }
}

/** A facet's values in a menu, the chosen ones checked; its button says which are chosen. */
@Composable
fun FacetMenu(choice: FacetChoice) {
    var isOpen by remember { mutableStateOf(false) }
    val label = menuLabel(choice.chosen)
    // A screen reader hears which filter the button is: "Size: Any".
    val description = stringResource(R.string.filter_menu, choice.facet.title, label)
    Box {
        OutlinedButton(
            onClick = { isOpen = true },
            modifier = Modifier.widthIn(max = 220.dp).semantics { contentDescription = description },
        ) {
            // A long value gives way to the arrow.
            Text(label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            MenuArrow()
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            choice.values.forEach { value ->
                // A tap leaves the menu open: several values may be chosen.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.value_count, value, choice.count(value))) },
                    onClick = { choice.toggle(value) },
                    leadingIcon = { if (value in choice.chosen) Check() },
                )
            }
        }
    }
}

/** What a menu says of its choices: "Any" while nothing is chosen, the value when one is, else how many. */
@Composable
private fun menuLabel(chosen: Set<String>): String = when (chosen.size) {
    0 -> stringResource(R.string.menu_any)
    1 -> chosen.first()
    else -> pluralStringResource(R.plurals.menu_chosen, chosen.size, chosen.size)
}

/**
 * A facet with many values: the chosen ones as chips that a tap removes, and a field that suggests the values
 * containing what is typed. The keyboard's Done takes the first suggestion, and the keyboard stays for the next.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FacetField(choice: FacetChoice) {
    var typed by remember(choice.facet) { mutableStateOf("") }
    val suggested = FacetSuggestions.of(typed, choice.values, choice.chosen)
    val choose = { value: String ->
        choice.toggle(value)
        typed = ""
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choice.values.filter(choice.chosen::contains).forEach { value -> ChosenChip(value) { choice.toggle(value) } }
    }
    // The suggestions open under the field, where the keyboard is: they are scrolled into view with it.
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(suggested) { if (suggested.isNotEmpty()) place.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(place)) {
        OutlinedTextField(
            typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(R.string.type_a, choice.facet.singular)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            // With nothing to take, Done does what it does elsewhere: it puts the keyboard away.
            keyboardActions = KeyboardActions(
                onDone = { suggested.firstOrNull()?.let(choose) ?: defaultKeyboardAction(ImeAction.Done) },
            ),
        )
        suggested.forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { choose(value) }) }
    }
}

/** A chosen value with an ✕; a tap anywhere on it unchooses it. */
@Composable
private fun ChosenChip(value: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(value) },
        trailingIcon = {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.remove),
                 modifier = Modifier.size(InputChipDefaults.IconSize))
        },
    )
}
