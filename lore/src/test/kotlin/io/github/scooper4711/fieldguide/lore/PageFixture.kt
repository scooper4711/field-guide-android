package io.github.scooper4711.fieldguide.lore

/** Pages set by hand, as Field Guide's `PDFFixture` draws them: a line's place is its left end and its baseline. */
internal object PageFixture {
    const val REGULAR = "Fixture-Regular"
    const val BOLD = "Fixture-Bold"
    private const val BODY = 9.0
    private const val LETTER_WIDTH = 0.5

    fun page(vararg lines: TextLine) = TextPage(Box(0.0, 0.0, 612.0, 792.0), lines.toList())

    fun text(text: String, left: Number, baseline: Number, size: Number = BODY, font: String = REGULAR) =
        line(left.toDouble(), baseline.toDouble(), TextRun(text, font, size.toDouble()))

    fun bold(text: String, left: Number, baseline: Number, size: Number = BODY) = text(text, left, baseline, size, BOLD)

    /** A bold label and its value. */
    fun stat(label: String, value: String, left: Number, baseline: Number) =
        line(left.toDouble(), baseline.toDouble(), TextRun("$label ", BOLD, BODY), TextRun(value, REGULAR, BODY))

    private fun line(left: Double, baseline: Double, vararg runs: TextRun): TextLine {
        val height = runs.maxOf { it.size }
        val width = runs.sumOf { it.text.length * it.size * LETTER_WIDTH }
        return TextLine(runs.toList(), Box(left, baseline, width, height))
    }
}
