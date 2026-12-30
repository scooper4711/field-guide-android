// Keeps what the user's own books gave: one file for each reading of a book, and one about this device. No Android
// here, so its tests run anywhere. See books/README.md.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":lore"))
    api(project(":kit-files"))
    implementation(libs.serialization.json)
    testImplementation(testFixtures(project(":lore")))
}

tasks.register<JavaExec>("checkBookList") {
    description = "Fails when the app can't use the list of books a build ships."
    // The list the app's build chooses, as `checkCatalog` in catalog/build.gradle.kts chooses the catalog: change them
    // together.
    val choice = providers.gradleProperty("fieldGuide").orElse("../field-guide")
    val list = rootProject.layout.projectDirectory.file(
        choice.map {
            (if (it == "sample") "catalog/build/sample-field-guide" else it) +
                "/Sources/SourcebookLore/Resources/sourcebooks.json"
        },
    )
    if (choice.get() == "sample") dependsOn(":catalog:sampleFieldGuide")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.books.BookListCheckKt"
    argumentProviders.add { listOf(list.get().asFile.path) }
}

tasks.register<JavaExec>("catalogNumber") {
    description = "Writes the number that orders the catalog a build ships among the others; a release must have one."
    // The same choice as above. Only scripts/fetch-bundle.sh writes the tag, so a checkout has none.
    val choice = providers.gradleProperty("fieldGuide").orElse("../field-guide")
    val tag = rootProject.layout.projectDirectory.file(
        choice.map { (if (it == "sample") "catalog/build/sample-field-guide" else it) + "/catalog-bundle.tag" },
    ).get().asFile
    val number = layout.buildDirectory.file("catalog-number/catalog.number").get().asFile
    if (choice.get() == "sample") dependsOn(":catalog:sampleFieldGuide")
    inputs.files(tag)
    outputs.file(number)
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.books.CatalogNumberKt"
    args(tag.path, number.path)
    // -PreleaseSkins says what a release never ships: Flat, and a catalog without a number.
    if (providers.gradleProperty("releaseSkins").isPresent) args("release")
}
