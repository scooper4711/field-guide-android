package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.EntryTab
import io.github.scooper4711.fieldguide.browser.OpenPage
import io.github.scooper4711.fieldguide.skins.PageColors
import io.github.scooper4711.tabletopkit.skins.SkinFace
import io.github.scooper4711.tabletopkit.skins.SkinId
import io.github.scooper4711.tabletopkit.skins.SkinSlot
import io.github.scooper4711.fieldguide.ui.skin.EntryHeading
import io.github.scooper4711.tabletopkit.skins.compose.LocalSkin
import io.github.scooper4711.tabletopkit.skins.compose.Skin
import io.github.scooper4711.tabletopkit.skins.compose.SkinInked
import io.github.scooper4711.tabletopkit.skins.compose.skinFace

/**
 * The open entry's page: its name, its tabs when it has more than one side, and the page itself; painted, on the
 * skin's panel under its name and level. Back shows when an entry was left for this one, and, with `closes`, also
 * when none was: the page then closes to the list, which isn't beside it.
 */
@Composable
fun PagePane(model: ScreenModel, modifier: Modifier = Modifier, closes: Boolean) {
    val open = model.page
    if (open == null) {
        Notice(stringResource(R.string.choose_entry), modifier)
        return
    }
    val onBack = if (closes || model.canGoBack) model.browser::back else null
    val skin = LocalSkin.current
    val panel = skin.face(SkinSlot.PANEL)
    if (panel == null) {
        Column(modifier) {
            PaneBar(title = open.page.name, onBack = onBack)
            Page(open, model, PageContent(open.html, open.anchor, open.scroll))
        }
    } else {
        PaintedPage(open, model, PaintedPanel(panel, skin, onBack), modifier)
    }
}

/** A painted page's panel face, the skin it comes from, and where Back goes (null: no Back). */
private class PaintedPanel(val face: SkinFace, val skin: Skin, val onBack: (() -> Unit)?)

/**
 * The page on the panel, under the entry's name and level, which the page hides its own heading for: Field Guide's
 * `paintedPage`. The bar above it holds only Back, since the panel shows the name.
 */
@Composable
private fun PaintedPage(open: OpenPage, model: ScreenModel, panel: PaintedPanel, modifier: Modifier) {
    val face = panel.face
    val onBack = panel.onBack
    Column(modifier) {
        if (onBack != null) PaneBar(title = "", onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth().padding(6.dp).skinFace(face, panel.skin.pictures)) {
            SkinInked(face) {
                Column(Modifier.padding(start = 26.dp, end = 26.dp, top = 22.dp, bottom = 16.dp)) {
                    EntryHeading(open.page.name, open.page.level, panel.skin)
                    val style = PageColors.pageStyle(face)
                    Page(open, model, PageContent(open.html, open.anchor, open.scroll, style, face.isDark))
                }
            }
        }
    }
}

/** The page's tabs, if it has more than one side, over the page. */
@Composable
private fun ColumnScope.Page(open: OpenPage, model: ScreenModel, content: PageContent) {
    if (open.tabs.isNotEmpty()) PageTabRow(open.tabs, open.tab, model.browser::showTab)
    PageWebView(
        content = content,
        onLink = pageLinkFollower(model),
        modifier = Modifier.weight(1f).fillMaxWidth(),
        onScroll = model.browser::scrolled,
    )
}

private val EntryTab.title: Int
    get() = when (this) {
        EntryTab.OVERVIEW -> R.string.tab_overview
        EntryTab.DETAILS -> R.string.tab_details
        EntryTab.STATS -> R.string.tab_stats
        EntryTab.LORE -> R.string.tab_lore
    }

/** The tabs, on what lies under them: the pane's ground or the panel. */
@Composable
private fun PageTabRow(tabs: List<EntryTab>, shown: EntryTab, onChoose: (EntryTab) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = tabs.indexOf(shown).coerceAtLeast(0),
        containerColor = if (LocalSkin.current.id == SkinId.FLAT) {
            TabRowDefaults.primaryContainerColor
        } else {
            Color.Transparent
        },
    ) {
        tabs.forEach { tab ->
            Tab(selected = tab == shown, onClick = { onChoose(tab) }, text = { Text(stringResource(tab.title)) })
        }
    }
}
