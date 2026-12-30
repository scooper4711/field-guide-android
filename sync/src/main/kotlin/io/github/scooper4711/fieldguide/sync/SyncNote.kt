package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.tabletopkit.drive.KnownFolder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What this device knows about the folder in Drive. It holds Google's number for the account, so it never leaves the
 * device: not in a backup, a log or an error.
 *
 * @property refused the Drive IDs of files that were damaged or too big, so that they aren't fetched at every sync
 * @property refusedBy the app's version that refused them: a later one may be able to read them
 * @property syncedAt when a sync last ended well, in ISO 8601; empty for never
 */
@Serializable
internal data class SyncNote(
    val state: State,
    val owner: String,
    val mark: String,
    val refused: Set<String> = emptySet(),
    val refusedBy: Int = 0,
    val syncedAt: String = "",
) {
    val known get() = KnownFolder(owner, mark)

    fun refusedFor(version: Int): Set<String> = if (refusedBy == version) refused else emptySet()

    override fun toString(): String = "SyncNote($state)"

    @Serializable
    enum class State {
        @SerialName("on")
        On,

        /** Turned off, and files in Drive are still to be removed. */
        @SerialName("removing")
        Removing,
    }
}
