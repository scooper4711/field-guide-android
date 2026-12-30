package io.github.scooper4711.fieldguide.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.SourcebooksModel
import io.github.scooper4711.fieldguide.browser.BookState
import io.github.scooper4711.fieldguide.browser.ChosenFolder
import io.github.scooper4711.fieldguide.browser.RunMessage
import io.github.scooper4711.fieldguide.browser.RunProgress
import io.github.scooper4711.fieldguide.browser.SourcebooksState

/** Where the user's books come from, how far the reading is, and what it came to. */
@Composable
fun BookSource(state: SourcebooksState, model: SourcebooksModel) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.books_intro))
        SourceButtons(hasFolder = state.folder != null, model)
        // Since Android 11. Its own words there don't say what to do.
        if (state.folder == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Small(stringResource(R.string.books_download_folder))
        }
        state.folder?.let { Folder(it, model::stopReadingFolder) }
        state.progress?.let { Progress(it, model::cancel) }
        // That the folder is gone stands at the folder already.
        state.message?.takeUnless { it == RunMessage.FolderGone && state.folder != null }
            ?.let { Text(it.text(), color = MaterialTheme.colorScheme.primary) }
        // Here and not under the list, whose end is hundreds of books away.
        if (state.rows.any { it.state == BookState.Processed }) {
            RemoveLore(isEnabled = state.progress == null, onRemove = model::removeLore)
        }
    }
}

@Composable
private fun SourceButtons(hasFolder: Boolean, model: SourcebooksModel) {
    val ask = rememberNotificationQuestion()
    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { chosen ->
        if (chosen != null) {
            ask()
            model.chooseFolder(chosen)
        }
    }
    val files = rememberLauncherForActivityResult(OpenMultipleDocuments()) { chosen ->
        if (chosen.isNotEmpty()) {
            ask()
            model.add(chosen)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // The first thing to do stands out until it is done; then it is one of several.
        if (hasFolder) OutlinedButton(onClick = { folder.launch(null) }) { ChooseFolder() }
        else Button(onClick = { folder.launch(null) }) { ChooseFolder() }
        OutlinedButton(onClick = { files.launch(arrayOf("application/pdf")) }) {
            Text(stringResource(R.string.books_add))
        }
        if (hasFolder) OutlinedButton(onClick = model::checkAgain) { Text(stringResource(R.string.books_check)) }
    }
}

@Composable
private fun ChooseFolder() = Text(stringResource(R.string.books_choose_folder))

/** Asks for Android 13's permission to show the notification. The books are read whatever the answer is. */
@Composable
private fun rememberNotificationQuestion(): () -> Unit {
    val question = rememberLauncherForActivityResult(RequestPermission()) {}
    return { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) question.launch(POST_NOTIFICATIONS) }
}

@Composable
private fun Folder(folder: ChosenFolder, onStop: () -> Unit) {
    Column {
        if (folder.isThere) Text(stringResource(R.string.books_folder, folder.name.orEmpty()))
        else Text(stringResource(R.string.books_folder_gone), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onStop) { Text(stringResource(R.string.books_stop)) }
        Small(stringResource(R.string.books_stop_note))
    }
}

@Composable
private fun Progress(progress: RunProgress, onCancel: () -> Unit) {
    val resources = LocalResources.current
    Column {
        Text(progress.titleText(resources))
        Small(progress.placeText(resources))
        val bar = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        if (progress.pages == 0) LinearProgressIndicator(bar)
        else LinearProgressIndicator({ progress.page.toFloat() / progress.pages }, bar)
        TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
    }
}

/** The button that removes every book's lore, after a question. Grayed out while books are read. */
@Composable
fun RemoveLore(isEnabled: Boolean, onRemove: () -> Unit) {
    var asks by remember { mutableStateOf(false) }
    TextButton(onClick = { asks = true }, enabled = isEnabled) {
        Text(stringResource(R.string.books_remove))
    }
    if (!asks) return
    AlertDialog(
        onDismissRequest = { asks = false },
        text = { Text(stringResource(R.string.books_remove_question)) },
        confirmButton = {
            TextButton(onClick = {
                asks = false
                onRemove()
            }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { asks = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
