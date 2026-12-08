plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Copies what Field Guide's importer wrote on the Mac (`make import` in the field-guide checkout) into the app's
 * assets: the catalog, its pictures, fonts and licenses, and the pages' stylesheet. None of it is in this repo.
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
        }
        // The app copies the catalog out of its assets once per version of it.
        output.file("catalog.version").get().asFile.writeText("${catalog.length()}-${catalog.lastModified()}")
    }
}

/** The Field Guide checkout whose import is shipped: beside this one, or where `-PfieldGuide=<path>` says. */
val fieldGuide = rootProject.layout.projectDirectory
    .dir(providers.gradleProperty("fieldGuide").orElse("../field-guide"))

val catalogAssets = tasks.register<CatalogAssets>("catalogAssets") {
    generated = fieldGuide.map { it.dir("Generated") }
    data.from(generated.map { folder ->
        folder.asFileTree.matching { include("catalog.sqlite", "Images/**", "Fonts/**", "Licenses/**") }
    })
    stylesheet = fieldGuide.map { it.file("Sources/FieldGuideUI/Resources/entry.css") }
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
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(catalogAssets, CatalogAssets::output)
    }
}

dependencies {
    implementation(project(":catalog"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
}
