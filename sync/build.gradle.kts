// Keeps the lore of the user's devices in step through a hidden folder in their own Google Drive. No Android here, so
// its tests run anywhere, against a made-up Drive. The app doesn't use it yet: see sync/README.md.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":books"))
    api(project(":kit-drive"))
    implementation(libs.coroutines.core)
    implementation(libs.serialization.json)
    testImplementation(testFixtures(project(":kit-drive")))
    testImplementation(libs.coroutines.test)
}
