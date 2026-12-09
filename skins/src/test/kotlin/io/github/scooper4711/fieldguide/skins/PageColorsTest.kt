package io.github.scooper4711.fieldguide.skins

import io.github.scooper4711.tabletopkit.skins.HexColor
import io.github.scooper4711.tabletopkit.skins.SkinFace
import io.github.scooper4711.tabletopkit.skins.SkinInk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageColorsTest {
    private val dark = PageColors(HexColor(0x112233), HexColor(0x445566), HexColor(0xAA0000), isDark = true)

    @Test
    fun becomeVariablesThatWinOverTheAppsStylesheet() {
        val expected = ":root{--text:#112233!important;--muted:#445566!important;--link:#AA0000!important;" +
            "--rule:#445566!important;--panel:transparent!important;color-scheme:dark!important}"
        assertEquals(expected, dark.stylesheet)
    }

    @Test
    fun onlyALightPageGetsTheDarkerDiagramColorsInOrder() {
        val light = dark.copy(isDark = false).stylesheet
        assertTrue("--panel:transparent!important;--area-origin:#B52838!important;--degree-critical-failure" in light)
        assertTrue("--outline-4:#676200!important;" in light)
        assertTrue(light.endsWith("color-scheme:light!important}"))
        assertFalse("--outline-4" in dark.stylesheet)
    }

    @Test
    fun takeAFacesInkAndWhetherItIsDark() {
        val ink = SkinInk(HexColor(0xFFFFFF), HexColor(0xCCCCCC), HexColor(0x00AAFF))
        val face = SkinFace(emptyList(), HexColor(0x000000), ink)
        assertEquals(PageColors(ink.primary, ink.secondary, ink.accent, isDark = true), PageColors(face))
    }

    @Test
    fun anEntrysPageHidesItsNameButNotItsGlyph() {
        val ink = SkinInk(HexColor(0x342010), HexColor(0x4F3820), HexColor(0x7A2410))
        val face = SkinFace(emptyList(), HexColor(0xD3B486), ink)
        val style = PageColors.pageStyle(face)
        assertTrue(style.startsWith(PageColors(face).stylesheet))
        assertTrue(".entry-header h1{font-size:0;letter-spacing:0;visibility:hidden}" in style)
        assertTrue(".entry-header h1 .action-glyph{font-size:25px;visibility:visible}" in style)
        assertEquals(PageColors(face).stylesheet, PageColors.peekStyle(face))
    }
}
