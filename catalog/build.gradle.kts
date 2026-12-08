import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The catalog and its queries, as plain Kotlin: no Android here, so its tests run on the Mac in seconds.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
    jacoco
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

// What ships in the app sees only Java 8's library: Android 10, the oldest the app runs on, has that and little
// of what came after, and neither this module's tests nor the app's Lint would notice a newer method.
tasks.named<KotlinCompile>("compileKotlin") {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
        freeCompilerArgs.add("-Xjdk-release=1.8")
    }
}

// There is no Java here, but Gradle wants the two compilers of a source set to agree.
tasks.named<JavaCompile>("compileJava") {
    sourceCompatibility = "1.8"
    targetCompatibility = "1.8"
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
