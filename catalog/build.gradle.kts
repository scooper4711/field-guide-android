import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The catalog and its queries, as plain Kotlin: no Android here, so its tests run on the Mac in seconds.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
    jacoco
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(libs.sqlite.bundled)
    implementation(libs.serialization.json)
    testImplementation(kotlin("test"))
    testFixturesImplementation(libs.sqlite.bundled)
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    reports {
        csv.required = true
        xml.required = true
    }
}

// The bar for changed code is 80% of lines and of branches; the module as a whole is held to it.
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit { counter = "LINE"; value = "COVEREDRATIO"; minimum = "0.80".toBigDecimal() }
            limit { counter = "BRANCH"; value = "COVEREDRATIO"; minimum = "0.80".toBigDecimal() }
        }
    }
}

tasks.check { dependsOn(tasks.jacocoTestCoverageVerification) }

/** The folder a build copies from, with the sample catalog: what `-PfieldGuide=sample` ships in the app. */
tasks.register<JavaExec>("sampleFieldGuide") {
    description = "Writes the sample catalog and its files, for a build without Field Guide's import."
    val folder = layout.buildDirectory.dir("sample-field-guide")
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass = "io.github.scooper4711.fieldguide.catalog.SampleFieldGuideKt"
    argumentProviders.add { listOf(folder.get().asFile.path) }
    outputs.dir(folder)
}
