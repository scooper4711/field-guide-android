package io.github.scooper4711.fieldguide.skins

import io.github.scooper4711.tabletopkit.skins.Contrast
import io.github.scooper4711.tabletopkit.skins.SkinCatalog
import io.github.scooper4711.tabletopkit.skins.SkinCheck
import io.github.scooper4711.tabletopkit.skins.SkinDemands
import io.github.scooper4711.tabletopkit.skins.SkinId
import io.github.scooper4711.tabletopkit.skins.SkinSlot

/** Field Guide's own slot: an entry's name over its page. Only Starship has a face for it. */
val SkinSlot.Companion.HEADING: SkinSlot get() = SkinSlot("fieldGuideHeading")

/** What Field Guide asks of the skins it ships: the faces its screens draw, and pages that read on their panel. */
object FieldGuideSkins : SkinDemands {
    override val advice = "Run `make import` in the field-guide checkout, or add to the app what it lacks."

    private val drawnInEverySkin = listOf(
        SkinSlot.BACKGROUND, SkinSlot.PANEL, SkinSlot.POPOVER, SkinSlot.LEVEL,
        SkinSlot.BANNER_ROW, SkinSlot.BANNER_ROW_SELECTED,
    )

    /** What a diagram's lines need against what they are drawn on (WCAG 1.4.11). */
    private const val DIAGRAM_EDGE_CONTRAST = 3.0

    /** The slots the app paints in a skin: the screens draw these, and the build checks they have faces. */
    override fun drawn(id: SkinId): List<SkinSlot> = when (id) {
        SkinId.FLAT -> emptyList()
        SkinId.PARCHMENT -> drawnInEverySkin
        SkinId.STARSHIP -> drawnInEverySkin + SkinSlot.HEADING
    }

    /**
     * A page's text, muted text and links must read on the panel and the popover it is drawn on, and a light panel's
     * stronger diagram lines must stand out from it (3:1). `entry.css`'s own colors aren't checked here: Field
     * Guide's tests check them.
     */
    override fun problems(catalog: SkinCatalog, id: SkinId): List<String> {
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
}

/**
 * Checks the art folder at the path given and fails with what it found: `./gradlew :skins:checkSkins` runs it.
 * A second argument, `release`, also fails a folder without art: a signed build, or `-PreleaseSkins`.
 */
fun main(arguments: Array<String>) = SkinCheck(FieldGuideSkins).run(arguments)
