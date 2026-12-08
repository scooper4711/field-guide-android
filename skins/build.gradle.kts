import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The painted skins as plain Kotlin: tabletop-kit's skin data read strictly, and the arithmetic of drawing it. No Android here.
plugins {
    alias(libs.plugins.kotlin.jvm)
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
    implementation(libs.serialization.json)
    testImplementation(kotlin("test"))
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

/** The kit's format fixture as a skins file without art: what `-PfieldGuide=sample` ships in the app. */
tasks.register<Copy>("sampleSkins") {
    description = "Writes a skins file for a build without Field Guide's import."
    from("src/test/resources/tabletop-kit/skin-format.json")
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
    mainClass = "io.github.scooper4711.fieldguide.skins.SkinCheckKt"
    // A release is never Flat: strict whenever the release key is given (as the app reads it), or -PreleaseSkins.
    val isRelease = providers.environmentVariable("FIELD_GUIDE_KEYSTORE").isPresent ||
        providers.gradleProperty("releaseSkins").isPresent
    argumentProviders.add { listOf(folder.get().asFile.path) + if (isRelease) listOf("release") else emptyList() }
}
