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
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LICENSES = "licenses"

/** The credits, which match the Apple apps' About screen, less what this app leaves out. */
private val credits = listOf(
    "An unofficial, free, offline compendium browser for Pathfinder and Starfinder.",
    "Compendium text comes from the pf2e system for Foundry VTT and is used under the ORC License and the Open " +
        "Game License 1.0a.",
    "The deities' religious symbols are from Paizo's Community Use Package, used under the Community Use Policy.",
    "The Pathfinder Society and Starfinder Society emblems are trademarks of Paizo Inc.",
    "Item and spell icons are Rexard game dev assets, used under license.",
    "The categories' symbols are Material Symbols by Google, used under the Apache License 2.0.",
    "The Roboto Condensed font is by Google, used under the Apache License 2.0, and the Gelasio font by the " +
        "Gelasio Project Authors, used under the SIL Open Font License 1.1.",
    "The action icons are Paizo's Pathfinder-Icons font, used unaltered under the Paizo Compatibility License.",
)

/**
 * Where a tip can be left. The Apple apps leave this link out of their App Store builds, since Apple restricts
 * links to outside payment pages (guideline 3.1.1); the Android app has it.
 */
private const val DONATION_URL = "https://ko-fi.com/coop207627"

private const val DONATION_NOTE = "The app is free and always will be. If it saves you time and you would like " +
    "to say thanks, you can leave a tip on Ko-fi. A donation is entirely optional and unlocks nothing."

/** The app's credits and the licenses the import copied; a license's name opens its text. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val assets = context.assets
    val licenses = remember { licenseFiles(assets) }
    var shown by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Field Guide") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                credits.forEach { Text(it, Modifier.padding(bottom = 8.dp)) }
                Text(DONATION_NOTE)
                TextButton(onClick = { openOutside(context, DONATION_URL) }) { Text("Leave a Tip on Ko-fi") }
                licenses.forEach { file -> TextButton(onClick = { shown = file }) { Text(title(of = file)) } }
            }
        },
    )
    shown?.let { file ->
        // Read once per license and off the main thread, not each time the dialog is drawn.
        val text by produceState(initialValue = "", file) {
            value = withContext(Dispatchers.IO) { licenseText(assets, file) }
        }
        LicenseDialog(title(of = file), text, onDismiss = { shown = null })
    }
}

@Composable
private fun LicenseDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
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

private fun licenseText(assets: AssetManager, file: String): String = try {
    assets.open("$LICENSES/$file").bufferedReader().use { it.readText() }
} catch (_: IOException) {
    "This license's text couldn't be read."
}
