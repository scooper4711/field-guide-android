// Keeps what the user's own books gave: one file for each reading of a book, and one about this device. No Android
// here, so its tests run anywhere. See books/README.md.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":lore"))
    implementation(project(":kit-files"))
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
