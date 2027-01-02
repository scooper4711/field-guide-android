package io.github.scooper4711.fieldguide.ui

import android.content.res.Resources
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.BookState
import io.github.scooper4711.fieldguide.browser.RunMessage
import io.github.scooper4711.fieldguide.browser.RunProgress
import io.github.scooper4711.fieldguide.browser.SourcebookRow

// The words for the user's books. How far the reading is goes to the notification too, which has no Compose.

fun RunProgress.titleText(resources: Resources): String =
    if (title.isEmpty()) resources.getString(R.string.reading_looking)
    else resources.getString(R.string.reading_book, title)

/** The page and the book, or nothing while neither is known. */
fun RunProgress.placeText(resources: Resources): String = when {
    count == 0 -> ""
    pages == 0 -> resources.getString(R.string.reading_place_book, number, count)
    else -> resources.getString(R.string.reading_place, page, pages, number, count)
}

@Composable
fun RunMessage.text(): String = when (this) {
    is RunMessage.Processed -> pluralStringResource(R.plurals.run_processed, count, count)
    is RunMessage.WithoutLore -> pluralStringResource(R.plurals.run_without_lore, count, count)
    RunMessage.NothingNew -> stringResource(R.string.run_nothing_new)
    RunMessage.TimeUp -> stringResource(R.string.run_time_up)
    RunMessage.NotSaved -> stringResource(R.string.run_not_saved)
    RunMessage.FolderGone -> stringResource(R.string.books_folder_gone)
}

/** How a book stands. */
// One line of words for each state: a list, whatever its length.
@Suppress("CyclomaticComplexMethod")
@Composable
fun BookState.text(): String = when (this) {
    BookState.Processed -> stringResource(R.string.books_processed)
    BookState.NotProcessed -> stringResource(R.string.book_not_processed)
    BookState.BeingRead -> stringResource(R.string.book_being_read)
    BookState.HasNoLore -> stringResource(R.string.book_no_lore)
    BookState.IsProtected -> stringResource(R.string.book_protected)
    BookState.CannotBeRead -> stringResource(R.string.book_unreadable)
    BookState.Failed -> stringResource(R.string.book_failed)
    BookState.Parked -> stringResource(R.string.book_parked)
    is BookState.NeedsRoom ->
        stringResource(R.string.book_needs_room, Formatter.formatShortFileSize(LocalContext.current, bytes))
    BookState.Unreachable -> stringResource(R.string.book_unreachable)
    BookState.Unknown -> stringResource(R.string.book_unknown)
    BookState.AlreadyProcessed -> stringResource(R.string.book_already)
}

/** What a book may hold: "Deity lore: 3 deities · Creature lore: 497 creatures". */
@Composable
fun SourcebookRow.suppliesText(): String {
    val counts = supplies ?: return stringResource(R.string.book_sample)
    val parts = listOf(
        R.plurals.book_deities to counts.deities, R.plurals.book_creatures to counts.creatures,
        R.plurals.book_details to counts.details,
    )
    return parts.filter { it.second > 0 }.map { (words, count) -> pluralStringResource(words, count, count) }
        .joinToString(" · ")
}
