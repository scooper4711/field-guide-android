package io.github.scooper4711.fieldguide.skins

import java.io.File
import kotlin.system.exitProcess

/**
 * Whether the skins a build ships can be drawn. The app falls back to Flat on a skin it can't draw, without a word:
 * a build checks first, so a change in Field Guide or the kit doesn't take the painted look away unnoticed.
 */
object SkinCheck {
    const val FILE = "skins.json"

    private const val ADVICE = "Run `make import` in the field-guide checkout, or add to the app what it lacks."

    private val painted = listOf(SkinId.PARCHMENT, SkinId.STARSHIP)

    /** The names of the pieces in an art folder: its pictures without their extension. */
    fun art(folder: File): Set<String> =
        folder.listFiles().orEmpty().filter { it.extension == "png" }.map { it.nameWithoutExtension }.toSet()

    /**
     * What stops a build from shipping the art folder, in lines for whoever runs the build; none when it can be
     * shipped. A folder without any art makes a Flat app, as on a Mac without the art packs: its skins file, if
     * there, only has to be readable.
     */
    fun report(folder: File): List<String> {
        val art = art(folder)
        val file = File(folder, FILE)
        val problems = when {
            file.isFile -> problemsIn(file, art)
            art.isEmpty() -> emptyList()
            else -> listOf("Skin art in $folder has no $FILE beside it")
        }
        return if (problems.isEmpty()) problems else problems + ADVICE
    }

    /**
     * What stops a release from shipping the art folder: as [report], and a release is never Flat. Without the art a
     * bundle would make a Flat app that passes every other check, with one line of output to say so.
     */
    fun releaseReport(folder: File): List<String> =
        if (art(folder).isEmpty()) listOf("No skin art in ${folder.path}: a release must not be Flat", ADVICE)
        else report(folder)

    private fun problemsIn(file: File, art: Set<String>): List<String> {
        val catalog = try {
            SkinData.read(file.readText())
        } catch (failure: SkinDataException) {
            return listOf("${file.path}: ${failure.message}")
        }
        if (art.isEmpty()) return emptyList()
        return painted.flatMap { id ->
            missingFaces(catalog, id) + undrawableFaces(catalog, id) + unreadablePages(catalog, id) +
                missingArt(catalog, id, art)
        }
    }

    private fun missingFaces(catalog: SkinCatalog, id: SkinId): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return SkinSlot.drawn(id).filterNot { it in faces }
            .map { "The ${id.rawName} skin has no face for \"${it.rawName}\", which the app draws" }
    }

    /**
     * What the app doesn't draw yet, as none of the faces it paints has it today: frames, words placed in an area
     * (a standing's) and paint that runs under the system's bars. Port the kit's drawing of it first.
     */
    private val undrawable = listOf<Pair<String, (SkinFace) -> Boolean>>(
        "a frame" to { it.frame != null },
        "words placed in an area" to { it.wordsArea != null },
        "paint that runs under the system's bars" to { it.runsUnderSafeArea },
    )

    private fun undrawableFaces(catalog: SkinCatalog, id: SkinId): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return SkinSlot.drawn(id).flatMap { slot ->
            val face = faces[slot] ?: return@flatMap emptyList()
            undrawable.filter { (_, has) -> has(face) }.map { (what, _) ->
                "The ${id.rawName} skin's face for \"${slot.rawName}\" has $what, which the app can't draw yet"
            }
        }
    }

    /**
     * A page's text, muted text and links must read on the panel and the popover it is drawn on, and a light panel's
     * stronger diagram lines must stand out from it (3:1). `entry.css`'s own colors aren't checked here: Field
     * Guide's tests check them.
     */
    private fun unreadablePages(catalog: SkinCatalog, id: SkinId): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return listOf(SkinSlot.PANEL, SkinSlot.POPOVER).flatMap { slot ->
            val face = faces[slot] ?: return@flatMap emptyList()
            val colors = PageColors(face)
            val inks = listOf(colors.text, colors.muted, colors.link)
                .filter { Contrast.ratio(it, face.ground) < Contrast.READABLE }
            val edges = if (colors.isDark) emptyList() else PageColors.LIGHT_DIAGRAM_EDGES.values
                .filter { Contrast.ratio(it, face.ground) < DIAGRAM_EDGE_CONTRAST }
            (inks + edges).map { "The ${id.rawName} skin's \"${slot.rawName}\" doesn't read in ${it.hexString}" }
        }
    }

    /** What a diagram's lines need against what they are drawn on (WCAG 1.4.11). */
    private const val DIAGRAM_EDGE_CONTRAST = 3.0

    private fun missingArt(catalog: SkinCatalog, id: SkinId, art: Set<String>): List<String> =
        catalog.missingPieces(id, art).map { "The ${id.rawName} skin names the piece \"$it\", which has no picture" }
}

/**
 * Checks the art folder at the path given and fails with what it found: `./gradlew :skins:checkSkins` runs it.
 * A second argument, `release`, also fails a folder without art: a signed build, or `-PreleaseSkins`.
 */
fun main(arguments: Array<String>) {
    val folder = File(requireNotNull(arguments.firstOrNull()) { "Checking skins needs the art folder's path" })
    val isRelease = arguments.getOrNull(1) == RELEASE_ARGUMENT
    val report = if (isRelease) SkinCheck.releaseReport(folder) else SkinCheck.report(folder)
    if (report.isNotEmpty()) {
        report.forEach(System.err::println)
        exitProcess(1)
    }
    if (SkinCheck.art(folder).isEmpty()) println("No skin art in ${folder.path}: the app will be Flat")
}

/** The argument that makes [main] check for a release. */
const val RELEASE_ARGUMENT = "release"
