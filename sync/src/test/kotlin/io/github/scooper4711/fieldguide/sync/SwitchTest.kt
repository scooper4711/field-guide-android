package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.put
import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.reading
import io.github.scooper4711.tabletopkit.drive.DriveError
import io.github.scooper4711.tabletopkit.drive.DriveFile
import io.github.scooper4711.tabletopkit.drive.DriveFolder
import io.github.scooper4711.tabletopkit.drive.MadeUpDrive
import io.github.scooper4711.tabletopkit.drive.Pause
import io.github.scooper4711.tabletopkit.drive.Removal
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

/** Turning sync on and off, the pauses, and removing the files from Drive. */
class SwitchTest {
    private val drive = MadeUpDrive()
    private val tablet = MadeUpDevice(drive)
    private val phone = MadeUpDevice(drive)
    private val teapot = reading("Teapot")

    @AfterTest
    fun cleanUp() = listOf(tablet, phone).forEach { it.cleanUp() }

    private suspend fun sharedTeapot() {
        tablet.lore.keepOwn(teapot)
        tablet.sync.turnOn()
        phone.sync.turnOn()
    }

    @Test
    fun turningOffLeavesTheFilesAndTheLore() = runTest {
        sharedTeapot()
        phone.sync.turnOff()
        drive.forgetCalls()
        assertEquals(SyncEnd.Off, phone.sync.sync())
        assertEquals(1 to 2, phone.lore.readings().size to drive.names.size)
        assertEquals(emptyList(), drive.calls)
        assertFalse(phone.note.exists())
    }

    /** A file that came in after the lore was removed would bring a book back, with sync off. */
    @Test
    fun removingTheLoreDuringASyncBringsNothingBack() = runTest {
        drive.put(teapot)
        val isReading = CompletableDeferred<Unit>()
        phone.folder = { real ->
            object : DriveFolder by real {
                override suspend fun read(file: DriveFile, maximumBytes: Long): ByteArray {
                    isReading.complete(Unit)
                    awaitCancellation()
                }
            }
        }
        val sync = async { phone.sync.turnOn() }
        isReading.await()
        // One that waits for its turn already, before the switch.
        val next = async { phone.sync.sync() }
        yield()
        phone.sync.turnOff()
        phone.lore.removeAll()
        assertEquals(SyncEnd.Stopped, sync.await())
        assertEquals(SyncEnd.Stopped, next.await())
        assertEquals(emptyMap(), phone.lore.readings())
        assertEquals(SyncStanding.Off, phone.sync.standing())
    }

    @Test
    fun aCallerThatGoesAwayEndsItsSyncAndTheNextOneWorks() = runTest {
        drive.put(teapot)
        val isReading = CompletableDeferred<Unit>()
        phone.folder = { real ->
            object : DriveFolder by real {
                override suspend fun read(file: DriveFile, maximumBytes: Long): ByteArray {
                    isReading.complete(Unit)
                    awaitCancellation()
                }
            }
        }
        val caller = launch { phone.sync.turnOn() }
        isReading.await()
        caller.cancel()
        caller.join()
        assertTrue(caller.isCancelled)
        phone.folder = { it }
        assertEquals(SyncEnd.Done(SyncReport(received = 1)), phone.sync.sync())
    }

    @Test
    fun anEmptiedFolderPausesAndRemovesNothingHere() = runTest {
        sharedTeapot()
        drive.empty()
        repeat(2) { assertEquals(SyncEnd.Paused(Pause.Emptied), phone.sync.sync()) }
        assertEquals(1 to 0, phone.lore.readings().size to drive.names.size)
        assertEquals(SyncEnd.Done(SyncReport(sent = 1)), tablet.sync.turnOn())
    }

    @Test
    fun anotherAccountPausesBeforeAnythingIsSent() = runTest {
        sharedTeapot()
        drive.owner = "2002"
        drive.empty()
        assertEquals(SyncEnd.Paused(Pause.OtherAccount), tablet.sync.sync())
        assertEquals(emptyList(), drive.names)
        assertEquals(SyncEnd.Done(SyncReport(sent = 1)), tablet.sync.turnOn())
    }

    /** Another account is chosen just before the device's next call of that kind. */
    private fun MadeUpDevice.changeAccountBefore(call: String) {
        drive.otherTokens["other"] = "2002"
        folder = { real ->
            object : DriveFolder by real {
                override suspend fun add(name: String, bytes: ByteArray) = changed("add").add(name, bytes)
                override suspend fun remove(file: DriveFile) = changed("remove").remove(file)

                private fun changed(now: String) = real.also { if (now == call) token = "other" }
            }
        }
    }

    @Test
    fun anAccountThatChangesInTheMiddleOfASyncPausesAtOnce() = runTest {
        sharedTeapot()
        val before = drive.names
        tablet.lore.keepOwn(MadeUpDevice.reading("Second Book"))
        tablet.changeAccountBefore("add")
        repeat(2) { assertEquals(SyncEnd.Paused(Pause.OtherAccount), tablet.sync.sync()) }
        assertEquals(before, drive.names)
        assertEquals(2, tablet.lore.readings().size)
    }

    @Test
    fun anAccountThatChangesInTheMiddleOfARemovalIsSaidAtOnce() = runTest {
        sharedTeapot()
        val before = drive.names
        tablet.changeAccountBefore("remove")
        assertEquals(SyncEnd.Removed(Removal.OtherAccount), tablet.sync.removeFromDrive())
        assertEquals(before to SyncStanding.Off, drive.names to tablet.sync.standing())
    }

    @Test
    fun removingFromDriveTurnsSyncOffAndTheOtherDevicePauses() = runTest {
        sharedTeapot()
        assertEquals(SyncEnd.Removed(Removal.Done), tablet.sync.removeFromDrive())
        assertEquals(emptyList(), drive.names)
        assertEquals(SyncStanding.Off, tablet.sync.standing())
        assertEquals(SyncEnd.Paused(Pause.Emptied), phone.sync.sync())
        assertEquals(1 to 1, tablet.lore.readings().size to phone.lore.readings().size)
    }

    @Test
    fun aRemovalThatCouldNotFinishGoesOnAfterARestart() = runTest {
        sharedTeapot()
        drive.troubles += MadeUpDrive.Trouble.Offline
        assertEquals(SyncEnd.Failed(DriveError.Code.Offline), tablet.sync.removeFromDrive())
        // Remove Lore turns sync off too, and must not make the app forget the files in Drive.
        tablet.sync.turnOff()
        tablet.restart()
        assertEquals(SyncStanding.Removing, tablet.sync.standing())
        assertEquals(2, drive.names.size)
        assertEquals(SyncEnd.Removed(Removal.Done), tablet.sync.sync())
        assertEquals(emptyList(), drive.names)
        assertEquals(SyncStanding.Off, tablet.sync.standing())
    }

    @Test
    fun turningOnAgainFinishesTheRemovalFirst() = runTest {
        sharedTeapot()
        drive.troubles += MadeUpDrive.Trouble.Offline
        tablet.sync.removeFromDrive()
        val old = drive.folder().list().files.map { it.id }.toSet()
        assertEquals(SyncEnd.Done(SyncReport(sent = 1)), tablet.sync.turnOn())
        val new = drive.folder().list().files.map { it.id }.toSet()
        assertEquals(2 to emptySet(), new.size to (new intersect old))
        assertEquals(SyncEnd.Paused(Pause.Emptied), phone.sync.sync())
    }

    /** The files are still in the other account, and the user believes them gone. */
    @Test
    fun turningOnSaysWhenAnOldRemovalLeftFilesBehind() = runTest {
        sharedTeapot()
        drive.troubles += MadeUpDrive.Trouble.Offline
        tablet.sync.removeFromDrive()
        drive.owner = "2002"
        assertEquals(SyncEnd.Removed(Removal.OtherAccount), tablet.sync.turnOn())
        assertEquals(SyncStanding.Off to 2, tablet.sync.standing() to drive.names.size)
        assertEquals(SyncEnd.Done(SyncReport()), tablet.sync.turnOn())
    }

    @Test
    fun aNoteThatCannotBeReadSendsAndFetchesNothing() = runTest {
        val later = """{"version": 2, "state": "on", "owner": "1001", "mark": "file-1"}"""
        for (text in listOf("broken", later, """{"version": 1, "state": "on"}""")) {
            tablet.lore.keepOwn(teapot)
            tablet.note.writeText(text)
            repeat(2) {
                tablet.restart()
                assertEquals(SyncStanding.Unknown, tablet.sync.standing())
                assertEquals(SyncEnd.Unknown, tablet.sync.sync())
                tablet.sync.turnOff()
            }
            assertEquals(text, tablet.note.readText())
        }
        assertEquals(0 to 0, tablet.foldersMade to drive.calls.size)
        assertEquals(SyncEnd.Done(SyncReport(sent = 1)), tablet.sync.turnOn())
    }

    /** It may have been a removal that wasn't done. */
    @Test
    fun withoutANoteTheFilesCanStillBeRemoved() = runTest {
        sharedTeapot()
        tablet.note.writeText("broken")
        assertEquals(SyncEnd.Removed(Removal.Done), tablet.sync.removeFromDrive())
        assertEquals(emptyList(), drive.names)
        assertEquals(SyncStanding.Off, tablet.sync.standing())
    }

    @Test
    fun theAccountsNumberStaysOutOfALog() {
        val note = SyncNote(SyncNote.State.On, owner = "1001", mark = "file-1")
        assertFalse("1001" in "$note${note.known}${Noted.Known(note)}")
    }
}
