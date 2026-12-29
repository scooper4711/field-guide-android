package io.github.scooper4711.fieldguide.books

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The fields of Field Guide's `sourcebooks.json`.

@Serializable
internal class SourcebookListRecord(
    private val books: List<SourcebookRecord>,
    private val deities: Map<String, SourcesRecord>,
    private val creatures: Map<String, CreatureSourceRecord> = emptyMap(),
    private val volumes: Map<String, List<String>> = emptyMap(),
    private val bestiaries: List<BestiaryRecord> = emptyList(),
    private val samples: List<SampleRecord> = emptyList(),
) {
    fun list() = SourcebookList(
        sold = books.map { it.book() },
        deities = deities.mapValues { it.value.sources() },
        creatures = creatures.mapValues { CreatureSource(it.value.name, it.value.book) },
        volumes = volumes,
        bestiaries = bestiaries.map { Bestiary(it.title, it.isNewEdition) },
        samples = samples.map { Sample(it.game, it.book.book()) },
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): SourcebookListRecord = json.decodeFromString(serializer(), text)
    }
}

@Serializable
internal class SourcebookRecord(
    private val title: String,
    private val sku: String = "",
    private val aliases: List<String> = emptyList(),
    private val downloadURL: String = "",
    private val supplies: List<String>,
    private val isLegacy: Boolean = false,
) {
    fun book() = Sourcebook(title, sku, aliases, downloadURL, supplies.mapNotNull(known::get).toSet(), isLegacy)
}

private val known = mapOf(
    "deityLore" to Sourcebook.Supply.DeityLore,
    "creatureLore" to Sourcebook.Supply.CreatureLore,
    "detailsLore" to Sourcebook.Supply.DetailsLore,
)

@Serializable
internal class SourcesRecord(
    private val stats: String = "",
    private val prose: String = "",
    private val intercession: String = "",
) {
    fun sources() = LoreSources(stats, prose, intercession)
}

@Serializable
internal class CreatureSourceRecord(val name: String, val book: String)

@Serializable
internal class BestiaryRecord(val title: String, val isNewEdition: Boolean = false)

@Serializable
internal class SampleRecord(val game: String, val book: SourcebookRecord)
