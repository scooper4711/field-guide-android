import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// What the screens show and what the user does to it, as plain Kotlin: no Android here, so its tests run anywhere.
plugins {
    alias(libs.plugins.kotlin.jvm)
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
    api(project(":catalog"))
    api(libs.coroutines.core)
    testImplementation(kotlin("test"))
    testImplementation(libs.coroutines.test)
    testImplementation(testFixtures(project(":catalog")))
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
