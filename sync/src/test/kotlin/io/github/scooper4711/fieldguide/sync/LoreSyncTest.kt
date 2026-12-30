package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.ReadingFormat
import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.NOW
import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.key
import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.put
import io.github.scooper4711.fieldguide.sync.MadeUpDevice.Companion.reading
import io.github.scooper4711.tabletopkit.drive.DriveError
import io.github.scooper4711.tabletopkit.drive.DriveFile
import io.github.scooper4711.tabletopkit.drive.DriveFolder
import io.github.scooper4711.tabletopkit.drive.DriveList
import io.github.scooper4711.tabletopkit.drive.MadeUpDrive
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class LoreSyncTest {
    private val drive = MadeUpDrive()
    private val tablet = MadeUpDevice(drive)
    private val phone = MadeUpDevice(drive)
    private val teapot = reading("Teapot")
    private val lamp = reading("Lamp")

    @AfterTest
    fun cleanUp() = listOf(tablet, phone).forEach { it.cleanUp() }

    private fun done(received: Int = 0, sent: Int = 0) = SyncEnd.Done(SyncReport(received, sent))
    private fun lores() = drive.names.filter { it.startsWith("fg-lore-") }
    private fun packed(text: String) = ByteArrayOutputStream()
        .also { bytes -> GZIPOutputStream(bytes).use { it.write(text.toByteArray()) } }.toByteArray()

    @Test
    fun whatOneDeviceReadsTheOtherOneHas() = runTest {
        tablet.lore.keepOwn(teapot)
        assertEquals(done(sent = 1), tablet.sync.turnOn())
        assertEquals(done(received = 1), phone.sync.turnOn())
        assertEquals(setOf(key("Teapot")), phone.titles)
        assertEquals(SyncStanding.On(NOW), phone.sync.standing())
        phone.lore.keepOwn(lamp)
        assertEquals(done(sent = 1), phone.sync.sync())
        assertEquals(done(received = 1), tablet.sync.sync())
        assertEquals(done() to done(), tablet.sync.sync() to phone.sync.sync())
        assertEquals(2, lores().size)
    }

    /** The promise of the switch: without it, not even a token is asked for. */
    @Test
    fun whileSyncIsOffNothingIsAskedOfGoogle() = runTest {
        tablet.lore.keepOwn(teapot)
        assertEquals(SyncEnd.Off, tablet.sync.sync())
        tablet.sync.turnOff()
        assertEquals(SyncStanding.Off, tablet.sync.standing())
        assertEquals(0 to 0, tablet.foldersMade to drive.calls.size)
    }

    /** So one person's lore can't get into another person's Drive through a shared tablet. */
    @Test
    fun loreFromElsewhereIsNeverSentOn() = runTest {
        drive.put(teapot)
        phone.sync.turnOn()
        drive.empty()
        assertEquals(done(), phone.sync.turnOn())
        assertEquals(listOf("fg-folder-1.json"), drive.names)
        assertEquals(setOf(key("Teapot")), phone.titles)
    }

    @Test
    fun theBetterReadingWinsOnBothSidesAndNothingIsRemoved() = runTest {
        val better = reading("Teapot", rules = 2)
        drive.put(teapot)
        tablet.lore.keepOwn(better)
        assertEquals(done(sent = 1), tablet.sync.turnOn())
        phone.lore.keepOwn(teapot)
        assertEquals(done(received = 1), phone.sync.turnOn())
        assertEquals(better.name, phone.lore.readings().values.single())
        assertEquals(listOf(teapot, better).map { it.name.fileName }, lores())
    }

    @Test
    fun theSameLoreFromANewerCatalogIsNeitherSentNorFetched() = runTest {
        drive.put(teapot)
        tablet.lore.keepOwn(reading("Teapot", catalog = 8))
        assertEquals(done(), tablet.sync.turnOn())
    }

    @Test
    fun aDamagedFileIsRefusedOnceAndTheNextBestIsTaken() = runTest {
        val better = reading("Teapot", rules = 3)
        val broken = drive.put(better.name.fileName, byteArrayOf(1, 2))
        drive.put(teapot)
        assertEquals(done(received = 1), phone.sync.turnOn())
        assertEquals(teapot.name, phone.lore.readings().values.single())
        drive.forgetCalls()
        phone.restart()
        assertEquals(done(), phone.sync.sync())
        assertTrue(drive.calls.none { broken.id in it })
        // Good lore is sent although a damaged file has the better name.
        val middle = reading("Teapot", rules = 2)
        phone.lore.keepOwn(middle)
        assertEquals(done(sent = 1), phone.sync.sync())
        assertContains(drive.names, middle.name.fileName)
    }

    @Test
    fun aLaterVersionOfTheAppTriesARefusedFileAgain() = runTest {
        val broken = drive.put(teapot.name.fileName, byteArrayOf(1, 2))
        phone.sync.turnOn()
        phone.version = 2
        phone.restart()
        drive.forgetCalls()
        phone.sync.sync()
        assertEquals(1, drive.calls.count { broken.id in it })
    }

    @Test
    fun aFileThatIsTooBigIsPassedOver() = runTest {
        drive.put(reading("Teapot", rules = 2).name.fileName, ByteArray(ReadingFormat.MOST_PACKED + 1))
        drive.put(teapot)
        assertEquals(done(received = 1), phone.sync.turnOn())
    }

    /** Else every sync would put another copy beside it. */
    @Test
    fun loreForALaterVersionOfTheAppIsLeftAlone() = runTest {
        val later = packed("""{"format": "field-guide-lore", "version": 2}""")
        drive.put(reading("Teapot", rules = 2).name.fileName, later)
        drive.put("fg-lore-2-anything")
        phone.lore.keepOwn(teapot)
        repeat(2) {
            val end = if (it == 0) phone.sync.turnOn() else phone.sync.sync()
            assertEquals(SyncEnd.Done(SyncReport(hasLaterFormat = true)), end)
        }
        assertEquals(2, lores().size)
    }

    @Test
    fun withAFullDriveLoreStillComesIn() = runTest {
        drive.put(lamp)
        phone.lore.keepOwn(teapot)
        phone.sync.turnOn()
        phone.lore.keepOwn(reading("Kettle"))
        drive.put(reading("Spoon"))
        drive.room = 0
        assertEquals(SyncEnd.Done(SyncReport(received = 1, isDriveFull = true)), phone.sync.sync())
        drive.room = Int.MAX_VALUE
        assertEquals(done(sent = 1), phone.sync.sync())
    }

    /** What isn't in the list may be there all the same, and would be sent again and again. */
    @Test
    fun withAListThatWasCutNothingIsSent() = runTest {
        phone.lore.keepOwn(teapot)
        drive.put(lamp)
        phone.folder = { real ->
            object : DriveFolder by real {
                override suspend fun list() = DriveList(real.list().files, isWhole = false)
            }
        }
        assertEquals(SyncEnd.Done(SyncReport(received = 1, isFolderTooFull = true)), phone.sync.turnOn())
        assertEquals(1, lores().size)
    }

    @Test
    fun aSyncThatFailsKeepsWhatCameAndTheNextOneGoesOn() = runTest {
        listOf(teapot, lamp).forEach { drive.put(it) }
        var reads = 0
        phone.folder = { real ->
            object : DriveFolder by real {
                override suspend fun read(file: DriveFile, maximumBytes: Long): ByteArray {
                    reads += 1
                    if (reads == 2) throw DriveError(DriveError.Code.Offline)
                    return real.read(file, maximumBytes)
                }
            }
        }
        assertEquals(SyncEnd.Failed(DriveError.Code.Offline), phone.sync.turnOn())
        assertEquals(1 to SyncStanding.On(null), phone.lore.readings().size to phone.sync.standing())
        assertEquals(done(received = 1), phone.sync.sync())
    }

    @Test
    fun aFileThatIsGoneByNowIsPassedOver() = runTest {
        val gone = drive.put(reading("Teapot", rules = 2))
        drive.put(teapot)
        phone.folder = { real ->
            object : DriveFolder by real {
                override suspend fun list() = real.list().also { real.remove(gone) }
            }
        }
        assertEquals(done(received = 1), phone.sync.turnOn())
    }

    @Test
    fun loreThatCannotBeStoredIsAnEndOfItsOwn() = runTest {
        phone.note.mkdirs()
        assertEquals(SyncEnd.NotSaved, phone.sync.turnOn())
        assertEquals(SyncEnd.NotSaved, phone.sync.removeFromDrive())
    }

    @Test
    fun aDeviceWithoutRoomKeepsItsSyncOn() = runTest {
        drive.put(teapot)
        phone.loreFolder.writeText("in the way")
        assertEquals(SyncEnd.NotSaved, phone.sync.turnOn())
        phone.loreFolder.delete()
        assertEquals(done(received = 1), phone.sync.sync())
    }

    @Test
    fun aBrokenReadingOfOurOwnIsNotSent() = runTest {
        phone.lore.keepOwn(teapot)
        phone.loreFolder.resolve(teapot.name.fileName).writeText("broken")
        assertEquals(done(), phone.sync.turnOn())
        assertEquals(emptyList(), lores())
    }

    /** The two modules can't see each other's limit. */
    @Test
    fun whatTheAppStoresFitsIntoDrive() =
        assertTrue(ReadingFormat.MOST_PACKED <= DriveFolder.MAXIMUM_BYTES)
}
