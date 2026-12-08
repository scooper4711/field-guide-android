package io.github.scooper4711.fieldguide.skins

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkinCheckTest {
    private val folder = createTempDirectory("skins").toFile()
    private val drawn = listOf("background", "panel", "popover", "level", "bannerRow", "bannerRowSelected")

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun passesAFolderWithEverythingTheAppDraws() {
        writeSkins(parchment = drawn, starship = drawn + "fieldGuideHeading")
        writeArt("fixture-front", "fixture-rail", "fixture-stud-inside", "fixture-row", "fixture-ring", "fixture-stud")
        assertEquals(emptyList(), SkinCheck.report(folder))
    }

    @Test
    fun namesTheFacesAndPicturesThatAreMissing() {
        writeSkins(parchment = drawn - "popover", starship = drawn)
        writeArt("fixture-front", "fixture-rail", "fixture-stud-inside", "fixture-row", "fixture-ring")
        val report = SkinCheck.report(folder)
        val expected = listOf(
            "The parchment skin has no face for \"popover\", which the app draws",
            "The parchment skin names the piece \"fixture-stud\", which has no picture",
            "The starship skin has no face for \"fieldGuideHeading\", which the app draws",
        )
        assertEquals(expected, report.dropLast(1))
    }

    @Test
    fun asksOnlyForAReadableFileWhereThereIsNoArt() {
        File(folder, SkinCheck.FILE).writeText(fixture("skin-format.json"))
        assertEquals(emptyList(), SkinCheck.report(folder))
    }

    @Test
    fun refusesAFileTheReaderRefuses() {
        File(folder, SkinCheck.FILE).writeText("""{"format": 2}""")
        assertTrue("unsupported format 2" in SkinCheck.report(folder).first())
    }

    @Test
    fun refusesArtWithoutItsSkinsFile() {
        writeArt("parchment-panel")
        assertTrue("has no skins.json" in SkinCheck.report(folder).first())
    }

    @Test
    fun passesAFolderThatIsNotThere() {
        assertEquals(emptyList(), SkinCheck.report(File(folder, "absent")))
    }

    private fun writeArt(vararg names: String) {
        names.forEach { File(folder, "$it.png").writeText("") }
    }

    /** The format fixture with, in each skin, a face of its own under every slot named. */
    private fun writeSkins(parchment: List<String>, starship: List<String>) {
        val root = Json.parseToJsonElement(fixture("skin-format.json")).jsonObject
        val faces = root.getValue("skins").jsonObject.getValue("parchment").jsonObject.getValue("faces").jsonObject
        // The row names pictures; the chip draws only lines.
        fun table(slots: List<String>, face: String) =
            JsonObject(mapOf("faces" to JsonObject(slots.associateWith { faces.getValue(face) })))
        val skins = mapOf("parchment" to table(parchment, "row"), "starship" to table(starship, "chip"))
        val extras = mapOf(
            "extraPieces" to Json.parseToJsonElement("[]"),
            "extraPiecesBySkin" to JsonObject(emptyMap()),
            "skins" to JsonObject(skins),
        )
        File(folder, SkinCheck.FILE).writeText(JsonObject(root + extras).toString())
    }
}
