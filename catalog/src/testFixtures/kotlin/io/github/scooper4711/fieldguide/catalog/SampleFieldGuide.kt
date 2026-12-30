package io.github.scooper4711.fieldguide.catalog

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText

/**
 * The part of a Field Guide checkout that a build copies from, with the sample catalog in place of the import:
 * `Generated/catalog.sqlite`, its pictures and licenses, the pages' stylesheet, and a list of
 * made-up sourcebooks.
 */
object SampleFieldGuide {
    fun write(folder: Path) {
        val generated = folder.resolve("Generated")
        val catalog = generated.createDirectories().resolve("catalog.sqlite")
        catalog.deleteIfExists()
        SampleCatalog.write(catalog.absolutePathString())
        writeIcon(generated.resolve("Images/rexard").createDirectories().resolve("sample.png"))
        generated.resolve("Fonts").createDirectories()
        generated.resolve("Licenses").createDirectories().resolve("Sample.txt")
            .writeText("The sample catalog's words are this project's own, under the MIT License.\n")
        folder.resolve("Sources/FieldGuideUI/Resources").createDirectories().resolve("entry.css").writeText(STYLE)
        folder.resolve("Sources/SourcebookLore/Resources").createDirectories().resolve("sourcebooks.json")
            .writeText(BOOKS)
    }

    private fun writeIcon(file: Path) {
        val icon = BufferedImage(ICON_SIDE, ICON_SIDE, BufferedImage.TYPE_INT_RGB)
        repeat(ICON_SIDE) { x -> repeat(ICON_SIDE) { y -> icon.setRGB(x, y, ICON_COLOR) } }
        Files.newOutputStream(file).use { ImageIO.write(icon, "png", it) }
    }

    private const val ICON_SIDE = 64
    private const val ICON_COLOR = 0x8A1C1C
    private const val STYLE = """
:root { --text: #1c1b1a; --link: #8a1c1c; }
@media (prefers-color-scheme: dark) { :root { --text: #ece6da; --link: #e39b8a; } }
body { font: 17px sans-serif; color: var(--text); padding: 16px; }
a { color: var(--link); }
.entry-header img.art { float: right; width: 64px; }
"""
    private const val BOOKS = """
{
  "bestiaries": [{"isNewEdition": true, "title": "Teapot Core"}],
  "books": [{"title": "Teapot Core", "aliases": [], "supplies": ["deityLore", "creatureLore", "detailsLore"]}],
  "creatures": {},
  "deities": {},
  "samples": [{"game": "pf2e", "book": {"title": "Sample Teapots", "aliases": [], "supplies": ["creatureLore"]}}]
}
"""
}

/** Writes the sample Field Guide folder to the path given: `./gradlew :catalog:sampleFieldGuide` runs it. */
fun main(arguments: Array<String>) {
    val folder = requireNotNull(arguments.firstOrNull()) { "Writing the sample Field Guide folder needs its path" }
    SampleFieldGuide.write(Path.of(folder))
}
