package io.github.scooper4711.fieldguide.books

import java.io.File

/**
 * The number that orders catalogs by age, which a [Reading] keeps: Field Guide's version first, then its build. The
 * build alone won't do, since a fix for an older version can have a higher one than the next version.
 */
object CatalogNumber {
    /** The number of a catalog that is no published bundle, such as one from a checkout: older than every other. */
    const val NONE = 0

    private const val PLACES = 9

    /** Each part has a fixed width in the number, so one that is too long doesn't match. */
    private val TAG = Regex("""bundle-(\d)\.(0|[1-9]\d?)\.(\d)-([1-9]\d{0,4})""")

    /** The number of the bundle released as `tag`: 203000797 for "bundle-2.3.0-797". */
    fun of(tag: String): Int {
        val match = requireNotNull(TAG.matchEntire(tag)) {
            "A catalog bundle's tag is bundle-<0-9>.<0-99>.<0-9>-<1-99999>, not \"$tag\""
        }
        val (major, minor, patch, build) = match.destructured
        return (major + minor.padStart(2, '0') + patch + build.padStart(PLACES - 4, '0')).toInt()
    }

    /** The number of the bundle whose tag `file` holds, for a build that ships only published bundles. */
    fun ofBundle(file: File): Int {
        require(file.isFile) { "A release needs a published catalog bundle: there is no tag at $file" }
        return of(file.readText().removeSuffix("\n"))
    }

    /** As [ofBundle], and [NONE] when there is no such file. */
    fun ofAnyCatalog(file: File): Int = if (file.exists()) ofBundle(file) else NONE

    /** Writes a build's number. Its arguments: the tag's file, the number's, and "release" when it needs a tag. */
    fun write(arguments: List<String>) {
        val (tag, output) = arguments.map(::File)
        output.writeText("${if (RELEASE in arguments.drop(2)) ofBundle(tag) else ofAnyCatalog(tag)}")
    }

    private const val RELEASE = "release"
}

/** Writes the number of the catalog a build ships: `./gradlew :books:catalogNumber` runs it. */
fun main(arguments: Array<String>) = CatalogNumber.write(arguments.toList())
