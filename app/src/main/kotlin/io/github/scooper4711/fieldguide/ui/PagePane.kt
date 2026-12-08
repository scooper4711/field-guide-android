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
import io.github.scooper4711.fieldguide.CatalogViewModel
import io.github.scooper4711.fieldguide.catalog.EntryPage

/**
 * The open entry's page: its name, its Overview and Details tabs when it has Details, and the page itself.
 * `canLeaveFirstPage` shows Back on a page opened from the list too, where the list isn't beside it.
 */
@Composable
fun PagePane(model: CatalogViewModel, modifier: Modifier = Modifier, canLeaveFirstPage: Boolean) {
    val open = model.pages.lastOrNull()
    if (open == null) {
        Notice("Choose an entry to read it here.", modifier)
        return
    }
    val canGoBack = canLeaveFirstPage || model.pages.size > 1
    Column(modifier) {
        PaneBar(title = open.page.name, onBack = if (canGoBack) model::back else null)
        if (open.page.details.isNotEmpty()) DetailTabs(open.showsDetails, model::showDetails)
        PageWebView(
            html = if (open.showsDetails) open.page.detailsWithoutLore else open.page.html,
            anchor = open.anchor,
            onLink = linkFollower(model),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun DetailTabs(showsDetails: Boolean, onChoose: (Boolean) -> Unit) {
    PrimaryTabRow(selectedTabIndex = if (showsDetails) 1 else 0) {
        Tab(selected = !showsDetails, onClick = { onChoose(false) }, text = { Text("Overview") })
        Tab(selected = showsDetails, onClick = { onChoose(true) }, text = { Text("Details") })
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
