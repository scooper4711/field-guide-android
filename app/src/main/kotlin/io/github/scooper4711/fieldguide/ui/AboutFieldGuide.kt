package io.github.scooper4711.fieldguide.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.tabletopkit.about.AboutDialog
import io.github.scooper4711.tabletopkit.about.AboutInfo

/** The kit's About screen with what is Field Guide's own; the licenses are those the import copied. */
@Composable
fun AboutFieldGuide(onDismiss: () -> Unit) {
    val info = AboutInfo(
        appName = stringResource(R.string.app_name),
        tagline = stringResource(R.string.about_tagline),
        credits = stringArrayResource(R.array.about_credits).toList(),
        contactUrl = stringResource(R.string.url_contact),
        privacyUrl = stringResource(R.string.url_privacy),
        tipUrl = stringResource(R.string.url_tip),
        licensesFolder = "licenses",
    )
    AboutDialog(info, onDismiss)
}
