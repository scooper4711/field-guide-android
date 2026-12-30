// Opens the user's own PDFs and gives their pages' lines to `lore`, in a process of its own: see pdf/README.md. The
// only module that declares the PDF library.
plugins {
    alias(libs.plugins.android.library)
    id("tabletopkit.code-limits")
    jacoco
}

android {
    namespace = "io.github.scooper4711.fieldguide.pdf"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        debug { enableUnitTestCoverage = true }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { unitTests.isReturnDefaultValues = true }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    api(project(":lore"))
    // Only for what `BookPages` asks: see pdf/README.md.
    api(project(":books"))
    implementation(libs.pdfbox.android) {
        // Only certificate-encrypted PDFs need it, and those are reported as protected.
        exclude(group = "org.bouncycastle")
    }
    testImplementation(libs.kotlin.test.junit)
    androidTestImplementation(libs.kotlin.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}

// The library's font tables are Android assets, which a test on the JDK doesn't see: it looks for them among the
// classes' resources then.
afterEvaluate {
    // Only now: the Android plugin sets the test's class path itself, over anything added before.
    tasks.named<Test>("testDebugUnitTest") {
        classpath += configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
            attributes.attribute(Attribute.of("artifactType", String::class.java), "android-assets")
            lenient(true)
        }.files
    }
}

// The calls into Android, which only the instrumented tests can make: the classes of BookOpener.kt, ReaderService.kt
// and DescriptorFile.kt. What decides anything is elsewhere, and measured.
val onlyOnAndroid = listOf(
    "BookOpener", "DeviceDisk", "ReaderProcess", "ReaderService", "SentOrder",
    "DescriptorFile", "DescriptorPipe", "DescriptorFileKt",
)
val measured = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
    onlyOnAndroid.forEach { exclude("**/$it.class", "**/$it$*.class") }
}
val measurement = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec",
)

jacoco { toolVersion = libs.versions.jacoco.get() }

/** The Android plugin decides where the classes lie. If it moved them, nothing would be measured, and nothing fail. */
fun Task.failWithoutClasses() {
    val classes = measured
    doFirst { check(!classes.isEmpty) { "No classes to measure: did the Android plugin move them?" } }
}

val jacocoTestReport = tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    classDirectories.from(measured)
    sourceDirectories.from("src/main/kotlin")
    executionData.from(measurement)
    reports.xml.required = true
    failWithoutClasses()
}

val holdCoverage = tasks.register<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    description = "Fails under 80% of lines or branches, as the plain Kotlin modules do."
    dependsOn(jacocoTestReport)
    classDirectories.from(measured)
    executionData.from(measurement)
    violationRules.rule {
        listOf("LINE", "BRANCH").forEach { counted ->
            limit { counter = counted; value = "COVEREDRATIO"; minimum = "0.80".toBigDecimal() }
        }
    }
    failWithoutClasses()
}
tasks.named("check") { dependsOn(holdCoverage) }

/** Keeps the PDF library behind this module: no other one may name it in its build file. */
val holdLibrary = tasks.register("checkOnlyThisModuleHasTheLibrary") {
    val others = rootProject.layout.projectDirectory.asFileTree.matching {
        include("*/build.gradle.kts", "build.gradle.kts")
        exclude("pdf/**")
    }
    inputs.files(others)
    doLast {
        val users = others.files.filter { "pdfbox" in it.readText() }
        check(users.isEmpty()) { "Only `pdf` may declare the PDF library, not $users" }
    }
}
tasks.named("check") { dependsOn(holdLibrary) }
