// The catalog and its queries, as plain Kotlin: no Android here, so its tests run on the Mac in seconds.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    `java-test-fixtures`
}

dependencies {
    implementation(libs.sqlite.bundled)
    implementation(libs.serialization.json)
    testFixturesImplementation(libs.sqlite.bundled)
}

/** The folder a build copies from, with the sample catalog: what `-PfieldGuide=sample` ships in the app. */
tasks.register<JavaExec>("sampleFieldGuide") {
    description = "Writes the sample catalog and its files, for a build without Field Guide's import."
    val folder = layout.buildDirectory.dir("sample-field-guide")
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.catalog.SampleFieldGuideKt"
    argumentProviders.add { listOf(folder.get().asFile.path) }
    outputs.dir(folder)
}

tasks.register<JavaExec>("checkCatalog") {
    description = "Fails when the catalog a build ships names a system, category or filter the app lacks."
    // The catalog the app's build chooses (`fieldGuide` in app/build.gradle.kts: change both together): Field
    // Guide's beside this checkout, the one in `-PfieldGuide=<path>`, or the sample's with `-PfieldGuide=sample`.
    // Local values: the configuration cache can't keep the script's own.
    val choice = providers.gradleProperty("fieldGuide").orElse("../field-guide")
    val catalog = rootProject.layout.projectDirectory.file(
        choice.map { (if (it == "sample") "catalog/build/sample-field-guide" else it) + "/Generated/catalog.sqlite" },
    )
    if (choice.get() == "sample") dependsOn("sampleFieldGuide")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.catalog.CatalogCheckKt"
    argumentProviders.add { listOf(catalog.get().asFile.path) }
}
