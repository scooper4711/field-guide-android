package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.browser.AddedPdf
import io.github.scooper4711.fieldguide.browser.BookState
import io.github.scooper4711.fieldguide.browser.SourcebookRow

/** A book of the list: its title, what it may hold, and how it stands. */
@Composable
fun SourcebookItem(row: SourcebookRow, onTryAgain: (BookFile) -> Unit) {
    BookItem(row.book.title, row.suppliesText(), row.state) { row.file?.let(onTryAgain) }
}

/** A PDF the user added of which something has to be said, by its file's name. */
@Composable
fun AddedPdfItem(pdf: AddedPdf, onTryAgain: (BookFile) -> Unit) {
    BookItem(pdf.file.name, holds = "", pdf.state) { onTryAgain(pdf.file) }
}

@Composable
private fun BookItem(title: String, holds: String, state: BookState, onTryAgain: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        // One item for a screen reader, with its button apart.
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (holds.isNotEmpty()) Small(holds)
            if (state == BookState.Processed) Check(stringResource(R.string.books_processed)) else Small(state.text())
        }
        if (state.canTryAgain) TextButton(onClick = onTryAgain) { Text(stringResource(R.string.try_again)) }
    }
}

/** A line of small print. */
@Composable
fun Small(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
