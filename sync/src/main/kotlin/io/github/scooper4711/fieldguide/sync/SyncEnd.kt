package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.tabletopkit.drive.DriveError
import io.github.scooper4711.tabletopkit.drive.Pause
import io.github.scooper4711.tabletopkit.drive.Removal
import java.time.Instant

/** How the sync stands on this device, without asking Drive. */
sealed interface SyncStanding {
    data object Off : SyncStanding

    /** @property syncedAt when a sync last ended well, or null for never */
    data class On(val syncedAt: Instant?) : SyncStanding

    /** Turned off, and files in Drive are still to be removed: it goes on at the next sync. */
    data object Removing : SyncStanding

    /**
     * This device's note can't be read. Nothing is sent or fetched until the user turns sync on again or has the files
     * removed. It may have been a removal that wasn't done yet, so the user is to be offered both.
     */
    data object Unknown : SyncStanding
}

/** What came of a sync, or of turning it on. **None of these means that lore is deleted on the device.** */
sealed interface SyncEnd {
    /** Sync is off, and nothing was asked of Google. */
    data object Off : SyncEnd

    data class Done(val report: SyncReport) : SyncEnd

    /** Only the user can say what now. Turning sync on again goes on with the folder that is there. */
    data class Paused(val why: Pause) : SyncEnd

    /** As [SyncStanding.Unknown]. */
    data object Unknown : SyncEnd

    /** Sync was turned off meanwhile. */
    data object Stopped : SyncEnd

    /** The next sync tries again. What was fetched and sent before stays. Never `OtherAccount`: that is a pause. */
    data class Failed(val why: DriveError.Code) : SyncEnd

    /** The device couldn't store something: it is full, for example. */
    data object NotSaved : SyncEnd

    /** The files in Drive that were still to be removed are gone, as far as they were this device's to remove. */
    data class Removed(val how: Removal) : SyncEnd
}

/**
 * @property received how many readings came to this device
 * @property sent how many went to Drive
 * @property isDriveFull whether lore stayed here because the user's Drive has no room
 * @property isFolderTooFull whether nothing was sent because the folder holds more files than the app looks at
 * @property hasLaterFormat whether there is lore that only a later version of the app can read
 */
data class SyncReport(
    val received: Int = 0,
    val sent: Int = 0,
    val isDriveFull: Boolean = false,
    val isFolderTooFull: Boolean = false,
    val hasLaterFormat: Boolean = false,
)
