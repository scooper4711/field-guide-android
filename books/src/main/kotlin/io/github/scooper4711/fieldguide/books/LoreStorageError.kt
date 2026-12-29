package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.tabletopkit.files.StorageError

/** The app's lore couldn't be written or removed. */
class LoreStorageError(operation: String, failure: String) : StorageError(operation, failure)
