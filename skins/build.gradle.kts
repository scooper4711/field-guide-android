// What Field Guide asks of the painted skins, as plain Kotlin: the faces it draws, a page's colors on a face, and
// the build's check. The skins themselves are tabletop-kit-android's (`kit/skins`). No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    api(project(":kit-skins"))
}

/** The kit's format fixture as a skins file without art: what `-PfieldGuide=sample` ships in the app. */
tasks.register<Copy>("sampleSkins") {
    description = "Writes a skins file for a build without Field Guide's import."
    from(rootProject.layout.projectDirectory.file("kit/skins/src/test/resources/tabletop-kit/skin-format.json"))
    rename { "skins.json" }
    into(layout.buildDirectory.dir("sample-skins"))
}

tasks.register<JavaExec>("checkSkins") {
    description = "Fails when the skins a build ships can't be drawn; for a signed build, also when it has no art."
    // The same choice as `checkCatalog` and the app's `fieldGuide`: change them together.
    val choice = providers.gradleProperty("fieldGuide").orElse("../field-guide")
    val folder = rootProject.layout.projectDirectory.dir(
        choice.map { if (it == "sample") "skins/build/sample-skins" else "$it/Generated/SkinArt" },
    )
    if (choice.get() == "sample") dependsOn("sampleSkins")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.skins.FieldGuideSkinsKt"
    // A release is never Flat: strict whenever the release key is given (as the app reads it), or -PreleaseSkins,
    // which `catalogNumber` in books/build.gradle.kts reads too.
    val isRelease = providers.environmentVariable("FIELD_GUIDE_KEYSTORE").isPresent ||
        providers.gradleProperty("releaseSkins").isPresent
    argumentProviders.add { listOf(folder.get().asFile.path) + if (isRelease) listOf("release") else emptyList() }
}
