package io.github.scooper4711.fieldguide.skins

import io.github.scooper4711.tabletopkit.skins.HexColor
import io.github.scooper4711.tabletopkit.skins.SkinCatalog
import io.github.scooper4711.tabletopkit.skins.SkinFace
import io.github.scooper4711.tabletopkit.skins.SkinId
import io.github.scooper4711.tabletopkit.skins.SkinInk
import io.github.scooper4711.tabletopkit.skins.SkinSlot
import io.github.scooper4711.tabletopkit.skins.SkinTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FieldGuideSkinsTest {
    private val black = HexColor(0x000000)
    private val white = HexColor(0xFFFFFF)
    private val gray = HexColor(0x808080)

    @Test
    fun paintsTheHeadingOnlyInStarshipAndNothingInFlat() {
        assertEquals(emptyList(), FieldGuideSkins.drawn(SkinId.FLAT))
        assertFalse(SkinSlot.HEADING in FieldGuideSkins.drawn(SkinId.PARCHMENT))
        assertEquals(FieldGuideSkins.drawn(SkinId.PARCHMENT) + SkinSlot.HEADING, FieldGuideSkins.drawn(SkinId.STARSHIP))
    }

    @Test
    fun passesADarkPanelWhoseInkReads() {
        val catalog = catalog(SkinSlot.PANEL to face(ground = black, ink = white))
        assertEquals(emptyList(), FieldGuideSkins.problems(catalog, SkinId.PARCHMENT))
    }

    @Test
    fun refusesAPageWhoseInkDoesNotReadOnItsPanel() {
        val catalog = catalog(SkinSlot.PANEL to face(ground = gray, ink = white), SkinSlot.POPOVER to face(gray, black))
        val problems = FieldGuideSkins.problems(catalog, SkinId.PARCHMENT)
        assertTrue("The parchment skin's \"panel\" doesn't read in #FFFFFF" in problems, "$problems")
    }

    @Test
    fun holdsALightPanelsDiagramLinesToThreeToOne() {
        val catalog = catalog(SkinSlot.POPOVER to face(ground = gray, ink = black))
        val problems = FieldGuideSkins.problems(catalog, SkinId.PARCHMENT)
        val edge = PageColors.LIGHT_DIAGRAM_EDGES.getValue("outline-2").hexString
        assertTrue("The parchment skin's \"popover\" doesn't read in $edge" in problems, "$problems")
    }

    @Test
    fun asksNothingOfASkinWithoutAPanel() {
        assertEquals(emptyList(), FieldGuideSkins.problems(catalog(), SkinId.PARCHMENT))
        assertEquals(emptyList(), FieldGuideSkins.problems(catalog(), SkinId.STARSHIP))
    }

    private fun face(ground: HexColor, ink: HexColor) = SkinFace(emptyList(), ground, SkinInk(ink, ink, ink))

    private fun catalog(vararg faces: Pair<SkinSlot, SkinFace>) =
        SkinCatalog(mapOf(SkinId.PARCHMENT to SkinTable(SkinId.PARCHMENT, faces.toMap())))
}
