plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Copies what Field Guide's importer wrote on the Mac (`make import` in the field-guide checkout) into the app's
 * assets: the catalog, its pictures, fonts and licenses, the pages' stylesheet and the Society emblems. None of it
 * is in this repo.
 */
abstract class CatalogAssets : DefaultTask() {
    @get:Internal
    abstract val generated: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val data: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val stylesheet: RegularFileProperty

    /** The Society emblems at their largest size; a Field Guide without them gives an app without them. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val emblems: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun copy() {
        val catalog = generated.file("catalog.sqlite").get().asFile
        check(catalog.isFile) { "No catalog at $catalog: run `make import` in the field-guide checkout first" }
        files.sync {
            into(output)
            exclude("**/.DS_Store")
            from(catalog)
            from(generated.dir("Images")) { into("images") }
            from(generated.dir("Fonts")) { into("fonts") }
            from(generated.dir("Licenses")) { into("licenses") }
            from(stylesheet) { into("style") }
            from(emblems) {
                into("emblems")
                rename { it.replace(EMBLEM_SIZE, "") }
            }
        }
        // The app copies the catalog out of its assets once per version of it.
        output.file("catalog.version").get().asFile.writeText("${catalog.length()}-${catalog.lastModified()}")
    }

    companion object {
        /** What the name of an emblem's largest file ends in on the iPad; the app's files go without. */
        const val EMBLEM_SIZE = "@3x"
    }
}

/**
 * The Field Guide checkout whose import is shipped: beside this one, or where `-PfieldGuide=<path>` says.
 * `-PfieldGuide=sample` ships the sample catalog instead, which needs no import: CI builds with it.
 */
val fieldGuideChoice = providers.gradleProperty("fieldGuide").orElse("../field-guide")
val shipsSample = fieldGuideChoice.map { it == "sample" }
val fieldGuide = rootProject.layout.projectDirectory
    .dir(fieldGuideChoice.map { if (it == "sample") "catalog/build/sample-field-guide" else it })

/** The build's number is the number of commits, as in the Apple apps; 1 where there is no history. */
val commitCount = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 1 }

val catalogAssets = tasks.register<CatalogAssets>("catalogAssets") {
    if (shipsSample.get()) dependsOn(":catalog:sampleFieldGuide")
    generated = fieldGuide.map { it.dir("Generated") }
    data.from(generated.map { folder ->
        folder.asFileTree.matching { include("catalog.sqlite", "Images/**", "Fonts/**", "Licenses/**") }
    })
    stylesheet = fieldGuide.map { it.file("Sources/FieldGuideUI/Resources/entry.css") }
    emblems.from(fieldGuide.map { folder ->
        folder.dir("Sources/FieldGuideUI/Resources").asFileTree
            .matching { include("organized-play-*${CatalogAssets.EMBLEM_SIZE}.png") }
    })
    output = layout.buildDirectory.dir("catalogAssets")
}

android {
    namespace = "io.github.scooper4711.fieldguide"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.scooper4711.fieldguide"
        minSdk = 29
        targetSdk = 37
        versionCode = commitCount.get()
        versionName = providers.fileContents(rootProject.layout.projectDirectory.file("VERSION"))
            .asText.get().trim()
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // The launcher icon is the iOS icon as a plain picture until the adaptive icon of issue #5.
        disable += "IconLauncherShape"
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(catalogAssets, CatalogAssets::output)
    }
}

dependencies {
    implementation(project(":browser"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
}
