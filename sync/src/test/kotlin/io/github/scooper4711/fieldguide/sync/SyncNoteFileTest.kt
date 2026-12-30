package io.github.scooper4711.fieldguide.sync

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The note as the first version writes it. A later one has to read it, so these texts never change. */
class SyncNoteFileTest {
    private val file = Files.createTempFile("sync", ".json").toFile()
    private val on = """{"version":1,"state":"on","owner":"1001","mark":"file-1","refused":["file-2","file-3"],""" +
        """"refusedBy":4,"syncedAt":"2026-12-30T07:00:00Z"}"""
    private val removing = on.replace("\"on\"", "\"removing\"")

    @AfterTest
    fun cleanUp() {
        file.delete()
    }

    private fun note(state: SyncNote.State) =
        SyncNote(state, "1001", "file-1", setOf("file-2", "file-3"), 4, "2026-12-30T07:00:00Z")

    @Test
    fun theFirstVersionsNoteIsReadAndWrittenFieldForField() {
        for ((text, state) in listOf(on to SyncNote.State.On, removing to SyncNote.State.Removing)) {
            file.writeText(text)
            assertEquals(Noted.Known(note(state)), SyncNoteFile(file).load())
            file.writeText("")
            SyncNoteFile(file).save(note(state))
            assertEquals(text, file.readText())
        }
    }
}
