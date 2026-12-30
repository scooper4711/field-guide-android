package io.github.scooper4711.fieldguide.ui

import android.content.res.Resources
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.RunProgress

// The words for how far the reading is, for the screen and the notification.

fun RunProgress.titleText(resources: Resources): String =
    if (title.isEmpty()) resources.getString(R.string.reading_looking)
    else resources.getString(R.string.reading_book, title)

/** The page and the book, or nothing while neither is known. */
fun RunProgress.placeText(resources: Resources): String = when {
    count == 0 -> ""
    pages == 0 -> resources.getString(R.string.reading_place_book, number, count)
    else -> resources.getString(R.string.reading_place, page, pages, number, count)
}
