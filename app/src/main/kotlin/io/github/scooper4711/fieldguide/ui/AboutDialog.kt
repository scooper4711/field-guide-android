package io.github.scooper4711.fieldguide.ui

import android.content.res.AssetManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LICENSES = "licenses"

/** The app's notices, credits, links and the licenses the import copied; a license's name opens its text. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val licenses = remember { licenseFiles(assets) }
    var shown by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.about_done)) } },
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Notices()
                Credits()
                OutsideLinks()
                Licenses(licenses, onShow = { shown = it })
            }
        },
    )
    shown?.let { file ->
        val unreadable = stringResource(R.string.about_license_unreadable)
        // Read once per license and off the main thread, not each time the dialog is drawn.
        val text by produceState(initialValue = "", file) {
            value = withContext(Dispatchers.IO) { licenseText(assets, file) ?: unreadable }
        }
        LicenseDialog(title(of = file), text, onDismiss = { shown = null })
    }
}

/** What the app is, and the two notices Paizo requires. */
@Composable
private fun Notices() {
    listOf(R.string.about_tagline, R.string.about_community_use, R.string.about_trademark).forEach {
        Paragraph(stringResource(it))
    }
}

@Composable
private fun Credits() {
    Heading(R.string.about_credits_heading)
    stringArrayResource(R.array.about_credits).forEach { Paragraph(it) }
}

@Composable
private fun OutsideLinks() {
    Paragraph(stringResource(R.string.about_donation_note))
    OutsideLink(R.string.about_donation_link, R.string.url_donation)
    Heading(R.string.about_links_heading)
    OutsideLink(R.string.about_policy_link, R.string.url_community_use)
    OutsideLink(R.string.about_paizo_link, R.string.url_paizo)
    OutsideLink(R.string.about_contact_link, R.string.url_contact)
    OutsideLink(R.string.about_privacy_link, R.string.url_privacy)
}

@Composable
private fun Licenses(files: List<String>, onShow: (String) -> Unit) {
    if (files.isEmpty()) return
    Heading(R.string.about_licenses_heading)
    files.forEach { file -> TextButton(onClick = { onShow(file) }) { Text(title(of = file)) } }
}

@Composable
private fun Paragraph(text: String) {
    Text(text, Modifier.padding(bottom = 8.dp))
}

/** A part's title, which TalkBack can jump to. */
@Composable
private fun Heading(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
    )
}

/** A button that opens a web page in the device's browser. */
@Composable
private fun OutsideLink(label: Int, address: Int) {
    val context = LocalContext.current
    val url = stringResource(address)
    TextButton(onClick = { openOutside(context, url) }) { Text(stringResource(label)) }
}

@Composable
private fun LicenseDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.about_done)) } },
        title = { Text(title) },
        text = {
            Text(text, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
        },
    )
}

private fun title(of: String): String = of.substringBeforeLast('.')

/** The license files' names; none when the folder can't be listed. */
private fun licenseFiles(assets: AssetManager): List<String> = try {
    assets.list(LICENSES).orEmpty().sorted()
} catch (_: IOException) {
    emptyList()
}

/** The license's text; null when it can't be read. */
private fun licenseText(assets: AssetManager, file: String): String? = try {
    assets.open("$LICENSES/$file").bufferedReader().use { it.readText() }
} catch (_: IOException) {
    null
}
