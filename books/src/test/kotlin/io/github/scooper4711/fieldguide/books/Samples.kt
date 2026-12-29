package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.DetailsSection
import io.github.scooper4711.fieldguide.lore.Intercession
import io.github.scooper4711.fieldguide.lore.StatLine
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Made-up books. No word here is from a real one. */
object Samples {
    val firstPrinting: String = Digest.of("the first printing")
    val secondPrinting: String = Digest.of("the second printing")
    val asked = ReadingName.key("Teapot, Lamp")
    val edition = Edition.of(Instant.parse("2026-03-01T08:30:00Z"))
    private val importedAt = Instant.parse("2026-12-29T15:00:00Z")

    val book = BookLore(
        title = "The Tin Teapot's Guide",
        sourceDigest = firstPrinting,
        edition = edition,
        readerVersion = 1,
        importedAt = importedAt,
        deities = mapOf(
            "Compendium.sample.Item.teapot" to DeityLore(
                listOf(StatLine("Edicts", "pour gently")),
                listOf("The teapot is warm & round."),
                Intercession(listOf("It whistles."), listOf(StatLine("Minor Boon", "Your tea stays hot."))),
            ),
            "Compendium.sample.Item.lamp" to DeityLore(paragraphs = listOf("The lamp says “hello”.")),
        ),
        creatures = mapOf("tinmouse" to CreatureLore(listOf("It squeaks."), "Mice", listOf("Mice are small."))),
        details = mapOf(
            "kettlefolk" to DetailsLore(
                listOf(
                    DetailsSection(
                        "Society",
                        listOf(
                            DetailsSection.Paragraph("They boil.", "Popular Edicts"),
                            DetailsSection.Paragraph("steam", isBullet = true),
                        ),
                    ),
                ),
            ),
        ),
    )
    val reading = Reading(book, "android", asked, 750)

    fun packed(text: String): ByteArray = ByteArrayOutputStream().also { bytes ->
        GZIPOutputStream(bytes).use { it.write(text.toByteArray()) }
    }.toByteArray()

    fun unpacked(bytes: ByteArray): String =
        GZIPInputStream(bytes.inputStream()).use { it.readBytes() }.decodeToString()
}
