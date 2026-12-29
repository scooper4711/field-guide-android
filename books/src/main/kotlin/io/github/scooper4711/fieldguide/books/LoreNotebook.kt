package io.github.scooper4711.fieldguide.books

/** Writes for a run into the [LoreFolder]. A run can't go on when the device doesn't write. */
internal class LoreNotebook(private val lore: LoreFolder, private val stop: RunStop) {
    fun notes(): DeviceNotes = lore.notes()

    /** The reading of `book` that this device has, whoever made it. */
    fun held(book: Sourcebook): ReadingName? = lore.readings()[ReadingName.bookKey(book.title)]

    @Throws(RunEnded::class, TooMuchLore::class)
    fun keep(reading: Reading) = writing { lore.keepOwn(reading) }

    @Throws(RunEnded::class)
    fun remember(address: String, looked: LookedAt) = writing { lore.noteLookedAt(address, looked) }

    /** Notes how often `address` was tried; null for never. */
    @Throws(RunEnded::class)
    fun noteTries(address: String, tries: Tries?) = writing { lore.noteTries(address, tries) }

    private fun writing(action: () -> Unit) {
        try {
            action()
        } catch (_: LoreStorageError) {
            // Writing on a thread that someone interrupts fails too, and says nothing about the device.
            stop.takeInterruption()
            throw RunEnded(if (stop.isInterrupted) RunResult.End.Interrupted else RunResult.End.StorageFailed)
        }
    }
}
