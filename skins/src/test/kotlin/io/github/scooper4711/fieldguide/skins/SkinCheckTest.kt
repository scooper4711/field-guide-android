package io.github.scooper4711.fieldguide.skins

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
        writeArt("fixture-front")
        val report = SkinCheck.report(folder)
        val expected = listOf(
            "The parchment skin has no face for \"popover\", which the app draws",
            "The parchment skin names the piece \"fixture-row\", which has no picture",
            "The starship skin has no face for \"fieldGuideHeading\", which the app draws",
            "The starship skin names the piece \"fixture-row\", which has no picture",
        )
        assertEquals(expected, report.dropLast(1))
    }

    @Test
    fun refusesAFrameOnAFaceTheAppDraws() {
        writeSkins(parchment = drawn, starship = drawn + "fieldGuideHeading", framed = true)
        writeArt("fixture-front", "fixture-rail", "fixture-stud-inside", "fixture-row", "fixture-ring", "fixture-stud")
        val report = SkinCheck.report(folder)
        assertTrue("The parchment skin's face for \"background\" has a frame, which the app can't draw yet" in report)
        val heading = "The starship skin's face for \"fieldGuideHeading\" has a frame, which the app can't draw yet"
        assertTrue(heading in report)
    }

    @Test
    fun refusesWordsInAnAreaAndPaintUnderTheBars() {
        val changes = mapOf(
            "wordsArea" to Json.parseToJsonElement("""{"x": 1, "y": 2, "width": 3, "height": 4}"""),
            "runsUnderSafeArea" to JsonPrimitive(true),
        )
        writeSkins(parchment = drawn, starship = drawn + "fieldGuideHeading", changes = changes)
        writeArt("fixture-front", "fixture-row")
        val report = SkinCheck.report(folder)
        val level = "The parchment skin's face for \"level\" has"
        assertTrue("$level words placed in an area, which the app can't draw yet" in report, "$report")
        assertTrue("$level paint that runs under the system's bars, which the app can't draw yet" in report)
    }

    @Test
    fun refusesAPageWhoseInkDoesNotReadOnItsPanel() {
        writeSkins(parchment = drawn, starship = drawn + "fieldGuideHeading", ground = "#808080")
        writeArt("fixture-front", "fixture-rail", "fixture-stud-inside", "fixture-row", "fixture-ring", "fixture-stud")
        val report = SkinCheck.report(folder)
        assertTrue(report.any { it.startsWith("The parchment skin's \"panel\" doesn't read in #") }, "$report")
        assertTrue(report.any { it.startsWith("The starship skin's \"popover\" doesn't read in #") }, "$report")
    }

    @Test
    fun asksOnlyForAReadableFileWhereThereIsNoArt() {
        File(folder, SkinCheck.FILE).writeText(fixture("skin-format.json"))
        assertEquals(emptyList(), SkinCheck.report(folder))
    }

    @Test
    fun refusesAReleaseWithoutArt() {
        File(folder, SkinCheck.FILE).writeText(fixture("skin-format.json"))
        assertTrue("a release must not be Flat" in SkinCheck.releaseReport(folder).first())
    }

    @Test
    fun refusesAReleaseFromAFolderThatIsNotThere() {
        assertTrue("a release must not be Flat" in SkinCheck.releaseReport(File(folder, "absent")).first())
    }

    @Test
    fun checksAReleaseWithArtAsAnyBuild() {
        writeArt("parchment-panel")
        assertEquals(SkinCheck.report(folder), SkinCheck.releaseReport(folder))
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

    /**
     * The format fixture with, in each skin, a face of its own under every slot named, without its frame unless
     * [framed] says so, on [ground] when one is given, and with the [changes] to its keys.
     */
    private fun writeSkins(
        parchment: List<String>,
        starship: List<String>,
        framed: Boolean = false,
        ground: String? = null,
        changes: Map<String, JsonElement> = emptyMap(),
    ) {
        val root = Json.parseToJsonElement(fixture("skin-format.json")).jsonObject
        val faces = root.getValue("skins").jsonObject.getValue("parchment").jsonObject.getValue("faces").jsonObject
        fun face(name: String): JsonObject {
            val face = faces.getValue(name).jsonObject
            val frame = if (framed) face.getValue("frame") else JsonNull
            val grounds = ground?.let { mapOf("ground" to JsonPrimitive(it)) }.orEmpty()
            // The fixture's row has every field the app doesn't draw yet: the app's faces have none of them.
            val drawable = mapOf("frame" to frame, "wordsArea" to JsonNull, "runsUnderSafeArea" to JsonPrimitive(false))
            return JsonObject(face + drawable + grounds + changes)
        }
        // The row names pictures, and its ink reads on its ground.
        fun table(slots: List<String>, face: String) =
            JsonObject(mapOf("faces" to JsonObject(slots.associateWith { face(face) })))
        val skins = mapOf("parchment" to table(parchment, "row"), "starship" to table(starship, "row"))
        val extras = mapOf(
            "extraPieces" to Json.parseToJsonElement("[]"),
            "extraPiecesBySkin" to JsonObject(emptyMap()),
            "skins" to JsonObject(skins),
        )
        File(folder, SkinCheck.FILE).writeText(JsonObject(root + extras).toString())
    }
}
