package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.scooper4711.fieldguide.browser.EntryTab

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
            content = PageContent(open.html, open.anchor, open.scroll),
            onLink = pageLinkFollower(model),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            onScroll = model.browser::scrolled,
        )
    }
}

@Composable
private fun PageTabRow(tabs: List<EntryTab>, shown: EntryTab, onChoose: (EntryTab) -> Unit) {
    PrimaryTabRow(selectedTabIndex = tabs.indexOf(shown).coerceAtLeast(0)) {
        tabs.forEach { tab -> Tab(selected = tab == shown, onClick = { onChoose(tab) }, text = { Text(tab.title) }) }
    }
}
