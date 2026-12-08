package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.browser.EntryTab
import io.github.scooper4711.fieldguide.catalog.EntryPage

/**
 * The open entry's page: its name, its tabs when it has more than one side, and the page itself.
 * Back shows when an entry was left for this one, and, with `closes`, also when none was: the page then closes
 * to the list, which isn't beside it.
 */
@Composable
fun PagePane(model: ScreenModel, modifier: Modifier = Modifier, closes: Boolean) {
    val open = model.page
    if (open == null) {
        Notice("Choose an entry to read it here.", modifier)
        return
    }
    val canGoBack = closes || model.canGoBack
    Column(modifier) {
        PaneBar(title = open.page.name, onBack = if (canGoBack) model.browser::back else null)
        if (open.tabs.isNotEmpty()) PageTabRow(open.tabs, open.tab, model.browser::showTab)
        PageWebView(
            html = open.html,
            anchor = open.anchor,
            onLink = linkFollower(model),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun PageTabRow(tabs: List<EntryTab>, shown: EntryTab, onChoose: (EntryTab) -> Unit) {
    PrimaryTabRow(selectedTabIndex = tabs.indexOf(shown).coerceAtLeast(0)) {
        tabs.forEach { tab -> Tab(selected = tab == shown, onClick = { onChoose(tab) }, text = { Text(tab.title) }) }
    }
}

/** A trait's description, over the page that named it. Its page has its name as a heading, so the dialog adds none. */
@Composable
fun TraitDialog(trait: EntryPage, onLink: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        text = {
            PageWebView(trait.html, anchor = "", onLink = onLink,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 420.dp))
        },
    )
}
