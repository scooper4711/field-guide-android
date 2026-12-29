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
