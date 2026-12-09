package io.github.scooper4711.fieldguide.skins

import io.github.scooper4711.tabletopkit.skins.HexColor
import io.github.scooper4711.tabletopkit.skins.SkinFace

/**
 * A face's ink as a page's colors, set after `entry.css` so they win in dark mode too: Field Guide's `PageColors`.
 */
data class PageColors(
    val text: HexColor,
    val muted: HexColor,
    val link: HexColor,
    val isDark: Boolean,
) {
    constructor(face: SkinFace) : this(face.ink.primary, face.ink.secondary, face.ink.accent, face.isDark)

    /** The stylesheet that gives a page these colors, with stronger diagram edges on a light face. */
    val stylesheet: String
        get() {
            val edges = if (isDark) "" else LIGHT_DIAGRAM_EDGES.toSortedMap()
                .entries.joinToString("") { "--${it.key}:${it.value.hexString}!important;" }
            return ":root{--text:${text.hexString}!important;--muted:${muted.hexString}!important;" +
                "--link:${link.hexString}!important;--rule:${muted.hexString}!important;" +
                "--panel:transparent!important;$edges" +
                "color-scheme:${if (isDark) "dark" else "light"}!important}"
        }

    companion object {
        /**
         * Darker tones of `entry.css`'s diagram lines and bars for a light painted panel, which is darker than Flat's
         * white: each keeps its hue and reaches 3:1 on Parchment's panel. The areas' light fills stay, since the
         * outline in a stronger tone bounds each area.
         */
        val LIGHT_DIAGRAM_EDGES = mapOf(
            "outline-2" to HexColor(0x805800), "outline-4" to HexColor(0x676200), "outline-5" to HexColor(0x1C658F),
            "area-origin" to HexColor(0xB52838), "detection-hide" to HexColor(0x00649D),
            "detection-found" to HexColor(0x9C4600), "degree-critical-success" to HexColor(0x006D4E),
            "degree-success" to HexColor(0x00649D), "degree-failure" to HexColor(0x815700),
            "degree-critical-failure" to HexColor(0x9F4400),
        )

        /**
         * What an entry's page adds on the panel: the panel's colors, and its heading's name hidden from sight and
         * TalkBack, since the painted heading shows it. The heading's action glyph stays, at `entry.css`'s size.
         */
        fun pageStyle(panel: SkinFace): String = PageColors(panel).stylesheet + HIDDEN_NAME + "body{padding:4px 0 24px}"

        /** What a linked page adds in a popover, which keeps its own heading. */
        fun peekStyle(popover: SkinFace): String = PageColors(popover).stylesheet

        private const val HIDDEN_NAME = ".entry-header h1{font-size:0;letter-spacing:0;visibility:hidden}" +
            ".entry-header h1 .action-glyph{font-size:25px;visibility:visible}"
    }
}
