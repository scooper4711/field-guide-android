// What the screens show and what the user does to it, as plain Kotlin: no Android here, so its tests run anywhere.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    api(project(":catalog"))
    api(project(":books"))
    api(libs.coroutines.core)
    implementation(libs.serialization.json)
    testImplementation(libs.coroutines.test)
    testImplementation(testFixtures(project(":catalog")))
}
