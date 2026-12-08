package io.github.scooper4711.fieldguide.catalog

import java.io.File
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

    /**
     * What stops a build from shipping the catalog at `path`, in lines for whoever runs the build: that it isn't
     * there, that it can't be read, or what it names that the app doesn't know. None when it can be shipped.
     */
    fun report(path: String): List<String> {
        if (!File(path).isFile) {
            return listOf("No catalog at $path: run `make import` in the field-guide checkout first")
        }
        return try {
            Catalog(path).use(::problemsIn)
        } catch (failure: CatalogException) {
            listOf("${failure.message}: ${failure.cause?.message}")
        }
    }

    /** Why a catalog of schema `version` can't be read by this app, or null when it can. */
    fun schemaProblem(version: Int): String? = when (version) {
        Catalog.SCHEMA -> null
        0 -> "The catalog has no schema number: it was imported before Field Guide wrote one. " +
            "Run `make import` in the field-guide checkout again."
        else -> "The catalog's schema is $version, and the app reads ${Catalog.SCHEMA}: build with the Field Guide " +
            "version it was written for, or port the change and raise Catalog.SCHEMA."
    }

    private fun problemsIn(catalog: Catalog): List<String> {
        schemaProblem(catalog.schemaVersion())?.let { return listOf(it) }
        val problems = problems(catalog.vocabulary())
        return if (problems.isEmpty()) problems else problems + ADVICE
    }

    private const val ADVICE =
        "Add what is missing to the app, or build with the Field Guide version it was written for."
}

/** Checks the catalog at the path given and fails with what it found: `./gradlew :catalog:checkCatalog` runs it. */
fun main(arguments: Array<String>) {
    val path = requireNotNull(arguments.firstOrNull()) { "Checking a catalog needs its path" }
    val report = CatalogCheck.report(path)
    if (report.isEmpty()) return
    report.forEach(System.err::println)
    exitProcess(1)
}
