package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.DetailsSection
import io.github.scooper4711.fieldguide.lore.Intercession
import io.github.scooper4711.fieldguide.lore.StatLine
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

// The fields of a reading's file. Inside `book` they are Field Guide's, name for name, so that the Apple app could read
// one: a name here never changes.

/** What says whether the rest can be read. */
@Serializable
internal class HeadRecord(val format: String, val version: Int)

@Serializable
internal class ReadingRecord(
    val format: String,
    val version: Int,
    val reader: String,
    val asked: String,
    val catalog: Int,
    val book: BookRecord,
) {
    fun reading() = Reading(book.lore(), reader, asked, catalog)

    companion object {
        fun of(reading: Reading, format: String) = ReadingRecord(
            format, ReadingName.FORMAT, reading.reader, reading.asked, reading.catalog, BookRecord.of(reading.book),
        )
    }
}

@Serializable
internal class BookRecord(
    val title: String,
    val sourceDigest: String,
    val sourceDate: String? = null,
    val readerVersion: Int,
    val importedAt: String,
    val deities: Map<String, DeityRecord>,
    val creatures: Map<String, CreatureRecord> = emptyMap(),
    val details: Map<String, DetailsRecord> = emptyMap(),
) {
    fun lore() = BookLore(
        title = title,
        sourceDigest = sourceDigest,
        edition = sourceDate?.let { Edition.of(Instant.parse(it)) } ?: Edition.undated,
        readerVersion = readerVersion,
        importedAt = Instant.parse(importedAt),
        deities = deities.mapValues { it.value.lore() },
        creatures = creatures.mapValues { it.value.lore() },
        details = details.mapValues { it.value.lore() },
    )

    companion object {
        fun of(book: BookLore) = BookRecord(
            title = book.title,
            sourceDigest = book.sourceDigest,
            sourceDate = book.edition.text.ifEmpty { null },
            readerVersion = book.readerVersion,
            importedAt = book.importedAt.truncatedTo(ChronoUnit.SECONDS).toString(),
            deities = book.deities.mapValues { DeityRecord.of(it.value) },
            creatures = book.creatures.mapValues { CreatureRecord.of(it.value) },
            details = book.details.mapValues { DetailsRecord.of(it.value) },
        )
    }
}

@Serializable
internal class LineRecord(val label: String, val text: String) {
    fun line() = StatLine(label, text)

    companion object {
        fun of(line: StatLine) = LineRecord(line.label, line.text)
    }
}

@Serializable
internal class IntercessionRecord(val introduction: List<String>, val effects: List<LineRecord>)

/** The note under an old intercession isn't kept: it is made when the lore is shown, from the list of books. */
@Serializable
internal class DeityRecord(
    val statLines: List<LineRecord>,
    val paragraphs: List<String>,
    val intercession: IntercessionRecord? = null,
) {
    fun lore() = DeityLore(
        statLines.map { it.line() },
        paragraphs,
        intercession?.let { record -> Intercession(record.introduction, record.effects.map { it.line() }) },
    )

    companion object {
        fun of(lore: DeityLore) = DeityRecord(
            lore.statLines.map(LineRecord::of),
            lore.paragraphs,
            lore.intercession?.let { IntercessionRecord(it.introduction, it.effects.map(LineRecord::of)) },
        )
    }
}

@Serializable
internal class CreatureRecord(
    val paragraphs: List<String>,
    val family: String,
    val familyParagraphs: List<String>,
) {
    fun lore() = CreatureLore(paragraphs, family, familyParagraphs)

    companion object {
        fun of(lore: CreatureLore) = CreatureRecord(lore.paragraphs, lore.family, lore.familyParagraphs)
    }
}

@Serializable
internal class DetailsRecord(val sections: List<SectionRecord>) {
    fun lore() = DetailsLore(sections.map { it.section() })

    companion object {
        fun of(lore: DetailsLore) = DetailsRecord(lore.sections.map(SectionRecord::of))
    }
}

@Serializable
internal class SectionRecord(val heading: String, val paragraphs: List<ParagraphRecord>) {
    fun section() =
        DetailsSection(heading, paragraphs.map { DetailsSection.Paragraph(it.text, it.label, it.isBullet) })

    companion object {
        fun of(section: DetailsSection) = SectionRecord(
            section.heading, section.paragraphs.map { ParagraphRecord(it.label, it.text, it.isBullet) },
        )
    }
}

@Serializable
internal class ParagraphRecord(val label: String, val text: String, val isBullet: Boolean)
