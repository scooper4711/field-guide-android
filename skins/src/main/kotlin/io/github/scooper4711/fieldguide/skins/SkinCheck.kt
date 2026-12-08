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

    private val drawnInEverySkin = listOf(
        SkinSlot.BACKGROUND, SkinSlot.PANEL, SkinSlot.POPOVER, SkinSlot.LEVEL, SkinSlot.BANNER_ROW,
        SkinSlot.BANNER_ROW_SELECTED,
    )

    private val drawn = mapOf(
        SkinId.PARCHMENT to drawnInEverySkin,
        SkinId.STARSHIP to drawnInEverySkin + SkinSlot.HEADING,
    )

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

    private fun problemsIn(file: File, art: Set<String>): List<String> {
        val catalog = try {
            SkinData.read(file.readText())
        } catch (failure: SkinDataException) {
            return listOf("${file.path}: ${failure.message}")
        }
        if (art.isEmpty()) return emptyList()
        return drawn.flatMap { (id, slots) -> missingFaces(catalog, id, slots) + missingArt(catalog, id, art) }
    }

    private fun missingFaces(catalog: SkinCatalog, id: SkinId, slots: List<SkinSlot>): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return slots.filterNot { it in faces }
            .map { "The ${id.rawName} skin has no face for \"${it.rawName}\", which the app draws" }
    }

    private fun missingArt(catalog: SkinCatalog, id: SkinId, art: Set<String>): List<String> =
        catalog.missingPieces(id, art).map { "The ${id.rawName} skin names the piece \"$it\", which has no picture" }
}

/** Checks the art folder at the path given and fails with what it found: `./gradlew :skins:checkSkins` runs it. */
fun main(arguments: Array<String>) {
    val folder = File(requireNotNull(arguments.firstOrNull()) { "Checking skins needs the art folder's path" })
    val report = SkinCheck.report(folder)
    if (report.isNotEmpty()) {
        report.forEach(System.err::println)
        exitProcess(1)
    }
    if (SkinCheck.art(folder).isEmpty()) println("No skin art in ${folder.path}: the app will be Flat")
}
