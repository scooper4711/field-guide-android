package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.ScreenLayout

/**
 * A pane's title, with `subtitle` under it when given, and buttons after it. Before it, a Back button when there is
 * somewhere to go back to, or a button for the categories where the sidebar is hidden. In a narrow column the title
 * goes under the buttons, where it has the whole width.
 */
@Composable
fun PaneBar(
    title: String,
    onBack: (() -> Unit)?,
    onCategories: (() -> Unit)? = null,
    subtitle: String = "",
    buttons: @Composable () -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp)) {
        val fontScale = LocalDensity.current.fontScale
        if (title.isNotEmpty() && ScreenLayout.stacksPaneTitle(maxWidth.value, fontScale)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeadingButtons(onBack, onCategories)
                    Spacer(Modifier.weight(1f))
                    buttons()
                }
                PaneTitle(title, subtitle, Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeadingButtons(onBack, onCategories)
                PaneTitle(title, subtitle, Modifier.weight(1f))
                buttons()
            }
        }
    }
}

@Composable
private fun LeadingButtons(onBack: (() -> Unit)?, onCategories: (() -> Unit)?) {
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
}

/** One line, or, over a subtitle, up to two, so a long category's name stays whole in a narrow bar. */
@Composable
private fun PaneTitle(title: String, subtitle: String, modifier: Modifier) {
    val hasSubtitle = subtitle.isNotEmpty()
    Column(modifier.padding(horizontal = if (hasSubtitle) 4.dp else 12.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
             maxLines = if (hasSubtitle) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (hasSubtitle) Count(subtitle)
    }
}

/** How many entries a list has. */
@Composable
fun Count(count: String) {
    Text(count, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
