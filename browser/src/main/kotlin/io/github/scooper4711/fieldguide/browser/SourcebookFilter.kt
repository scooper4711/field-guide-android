package io.github.scooper4711.fieldguide.browser

/** Which books the Sourcebooks screen lists. */
enum class SourcebookFilter {
    ALL, PROCESSED, NOT_PROCESSED;

    /** The rows this filter keeps whose name has the words of `search`, in order. */
    fun rows(rows: List<SourcebookRow>, search: String = ""): List<SourcebookRow> =
        rows.filter { keeps(it.state == BookState.Processed) && it.isFound(by = search) }

    private fun keeps(isProcessed: Boolean): Boolean = when (this) {
        ALL -> true
        PROCESSED -> isProcessed
        NOT_PROCESSED -> !isProcessed
    }
}
