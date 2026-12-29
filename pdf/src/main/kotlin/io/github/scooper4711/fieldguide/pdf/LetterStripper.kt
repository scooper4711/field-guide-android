package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDSimpleFont
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.Letter
import io.github.scooper4711.fieldguide.lore.PageLines
import io.github.scooper4711.fieldguide.lore.Stretch
import io.github.scooper4711.fieldguide.lore.TextPage
import io.github.scooper4711.fieldguide.lore.TextRun
import java.util.IdentityHashMap

/**
 * Hands each page's letters to [PageLines] in the order PDFBox reads them, and the page to `use` with its number,
 * counted from 1. PDFBox passes over a page with nothing on it, so numbers can be missing.
 *
 * This is the one place where a PDF's coordinates are turned: PDFBox counts down from the crop box's top, a [Box] up
 * from the page's foot.
 */
internal class LetterStripper(private val use: (Int, TextPage) -> Unit) : PDFTextStripper() {
    private var lines = PageLines(Box(0.0, 0.0, 0.0, 0.0))

    // Looked up once a page: asking the page or the font for each letter took two thirds of a book's reading time.
    private var crop = PDRectangle()
    private val fontNames = IdentityHashMap<PDFont, String>()

    init {
        sortByPosition = false
    }

    override fun startPage(page: PDPage) {
        crop = page.cropBox
        fontNames.clear()
        lines = PageLines(frame(page))
    }

    override fun writeString(text: String, positions: List<TextPosition>) {
        for (position in positions) lines.add(letter(position))
    }

    override fun writeWordSeparator() = lines.addSpace()

    override fun writeLineSeparator() = lines.endLine()

    override fun endPage(page: PDPage) = use(currentPageNo, lines.page())

    private fun letter(position: TextPosition): Letter {
        val name = fontNames.getOrPut(position.font) { position.font.name.orEmpty().replaceFirst(SUBSET, "") }
        val run = TextRun(text(position), name, position.fontSizeInPt.toDouble())
        val along = Stretch(position.xDirAdj.toDouble(), position.widthDirAdj.toDouble(), position.dir.toInt())
        return Letter(run, place(position), along)
    }

    /** The letter's box: as wide as the letter, as high as its font reaches above and below the line. */
    private fun place(position: TextPosition): Box {
        val size = position.fontSizeInPt
        val font = position.font.fontDescriptor
        val above = font?.let { it.ascent / EM * size } ?: (size * ABOVE)
        val below = font?.let { it.descent / EM * size } ?: (size * -BELOW)
        val isLevel = position.dir == 0f
        val left = if (isLevel) position.xDirAdj else position.x
        val down = if (isLevel) position.yDirAdj else position.y
        val width = if (isLevel) position.widthDirAdj else size
        return box(crop.lowerLeftX + left, crop.upperRightY - down + below, width, above - below)
    }

    /** What the letter stands for: some fonts name their joined letters but don't say what they mean. */
    private fun text(position: TextPosition): String {
        val code = position.characterCodes.singleOrNull()
        val name = (position.font as? PDSimpleFont)?.encoding?.let { encoding -> code?.let(encoding::getName) }
        return joinedLetters[name] ?: position.unicode.orEmpty()
    }

    companion object {
        /** The page's media box, which the rules measure from. */
        fun frame(page: PDPage): Box = page.mediaBox.run { box(lowerLeftX, lowerLeftY, width, height) }

        private fun box(left: Float, bottom: Float, width: Float, height: Float) =
            Box(left.toDouble(), bottom.toDouble(), width.toDouble(), height.toDouble())

        /** What a font that is only partly in the PDF has before its name. */
        private val SUBSET = Regex("^[A-Z]{6}\\+")
        private val joinedLetters =
            mapOf("f_i" to "fi", "f_l" to "fl", "f_f" to "ff", "f_f_i" to "ffi", "f_f_l" to "ffl")

        /** A font counts its heights in thousandths of its size. */
        private const val EM = 1000f

        /** A font's reach where the PDF doesn't say it, as parts of its size. */
        private const val ABOVE = 0.8f
        private const val BELOW = 0.2f
    }
}
