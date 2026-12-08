package io.github.scooper4711.fieldguide.catalog

import kotlin.system.exitProcess

/** The IDs a catalog's entries use for their systems, categories and filters. */
data class CatalogVocabulary(val systems: Set<String>, val categories: Set<String>, val facets: Set<String>)

/**
 * Whether the app knows everything a catalog names. The app leaves out an entry of a category it doesn't know and
 * a filter it doesn't know, without a word: a build checks first, so Field Guide's importer and this app can't
 * drift apart unnoticed.
 */
object CatalogCheck {
    /** One line for each system, category and filter in the catalog that the app doesn't know; none when it fits. */
    fun problems(vocabulary: CatalogVocabulary): List<String> {
        val systems = vocabulary.systems.filter { GameSystem.of(it) == null }
        val categories = vocabulary.categories.filter { EntryCategory.of(it) == null }
        val facets = vocabulary.facets.filter { Facet.of(it) == null }
        return systems.sorted().map { "The catalog has entries of the system \"$it\", which GameSystem lacks" } +
            categories.sorted().map { "The catalog has entries in the category \"$it\", which EntryCategory lacks" } +
            facets.sorted().map { "The catalog's entries have the filter \"$it\", which Facet lacks" }
    }
}

/** Checks the catalog at the path given and fails with what it found: `./gradlew :catalog:checkCatalog` runs it. */
fun main(arguments: Array<String>) {
    val path = requireNotNull(arguments.firstOrNull()) { "Checking a catalog needs its path" }
    val problems = Catalog(path).use { CatalogCheck.problems(it.vocabulary()) }
    if (problems.isEmpty()) return
    problems.forEach(System.err::println)
    System.err.println("Add what is missing to the app, or build with the Field Guide version it was written for.")
    exitProcess(1)
}
