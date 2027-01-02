import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("tabletopkit.code-limits")
}

/**
 * Copies what Field Guide's importer wrote on the Mac (`make import` in the field-guide checkout) into the app's
 * assets: the catalog, its pictures, fonts and licenses, the pages' stylesheet, the list of
 * sourcebooks and the painted skins. None of it is
 * in this repo. The catalog's number comes with it.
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

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bookList: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val number: RegularFileProperty

    @get:Internal
    abstract val skins: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val skinFiles: ConfigurableFileCollection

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
            from(bookList) { into("books") }
            from(number)
            from(skins) { into("skins") }
        }
        // The app copies the catalog out of its assets once per version of it.
        output.file("catalog.version").get().asFile.writeText("${catalog.length()}-${catalog.lastModified()}")
    }
}

/**
 * Stops a build that asks Android for another permission than these, also when a library brought it. A new one goes
 * here with its reason, and into PRIVACY.md where it matters to the user. INTERNET is missing on purpose.
 */
abstract class CheckPermissions : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val allowed: SetProperty<String>

    @TaskAction
    fun check() {
        val tag = Regex("""<uses-permission[^>]*?android:name="([^"]+)"""")
        val asked = tag.findAll(manifest.get().asFile.readText()).map { it.groupValues[1] }.toSet()
        val wanted = allowed.get()
        check(asked == wanted) { "Permissions not agreed on: ${asked - wanted}; no longer asked for: ${wanted - asked}" }
    }
}

val permissions = setOf(
    // Reading books goes on while another app is in front: a service that says so, of the kind for files.
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_DATA_SYNC",
    // Its notification, which Android asks the user about from version 13 on.
    "android.permission.POST_NOTIFICATIONS",
    // The processor stays awake while a book is read with the screen off, never longer than BooksOfTheUser.kt says.
    "android.permission.WAKE_LOCK",
    // AndroidX's own, by which the app keeps its broadcasts to itself. It gives access to nothing.
    "io.github.scooper4711.fieldguide.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
)

/**
 * The Field Guide checkout whose import is shipped: beside this one, or where `-PfieldGuide=<path>` says.
 * `-PfieldGuide=sample` ships the sample catalog instead, which needs no import: CI builds with it.
 * `checkCatalog` in catalog/build.gradle.kts, `checkBookList` and `catalogNumber` in books/build.gradle.kts and
 * `checkSkins` in skins/build.gradle.kts make the same choice: change them together.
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
    // No app is built from a catalog with a category or a filter the app doesn't know.
    dependsOn(":catalog:checkCatalog")
    // Nor with a list of books it can't use.
    dependsOn(":books:checkBookList")
    // Nor a release from a catalog that no other can be compared with.
    dependsOn(":books:catalogNumber")
    // Nor with painted skins it can't draw.
    dependsOn(":skins:checkSkins")
    if (shipsSample.get()) dependsOn(":skins:sampleSkins")
    generated = fieldGuide.map { it.dir("Generated") }
    data.from(generated.map { folder ->
        folder.asFileTree.matching { include("catalog.sqlite", "Images/**", "Fonts/**", "Licenses/**") }
    })
    stylesheet = fieldGuide.map { it.file("Sources/FieldGuideUI/Resources/entry.css") }
    bookList = fieldGuide.map { it.file("Sources/SourcebookLore/Resources/sourcebooks.json") }
    number = rootProject.layout.projectDirectory.file("books/build/catalog-number/catalog.number")
    skins = rootProject.layout.projectDirectory.dir(
        fieldGuideChoice.map { if (it == "sample") "skins/build/sample-skins" else "$it/Generated/SkinArt" },
    )
    skinFiles.from(skins.map { it.asFileTree })
    output = layout.buildDirectory.dir("catalogAssets")
}

/**
 * The release key, from outside the repo: the keystore's path and its password in the environment, as the release
 * workflow's secrets give them and `make release` reads them from the login keychain (the kit's make-release-key.sh
 * made both). A PKCS12 keystore has one password for the store and the key. Without them a release build is unsigned,
 * as CI's is.
 */
val releaseKeystore = providers.environmentVariable("FIELD_GUIDE_KEYSTORE")
val releaseKeystorePassword = providers.environmentVariable("FIELD_GUIDE_KEYSTORE_PASSWORD")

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

    signingConfigs {
        if (releaseKeystore.isPresent) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = releaseKeystorePassword.get()
                keyAlias = "field-guide"
                keyPassword = releaseKeystorePassword.get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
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
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(catalogAssets, CatalogAssets::output)
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val checked = tasks.register<CheckPermissions>("check${name}Permissions") {
            manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            allowed = permissions
        }
        // The APK, and the bundle that Google Play takes.
        tasks.matching { it.name in setOf("assemble$name", "bundle$name") }.configureEach { dependsOn(checked) }
    }
}

// BackupRulesTest reads these as files. Gradle has to know, or it takes an old result for a changed rule.
tasks.withType<Test>().configureEach {
    inputs.files("src/main/AndroidManifest.xml", fileTree("src/main/res/xml"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(project(":browser"))
    implementation(project(":pdf"))
    implementation(project(":skins"))
    implementation(project(":kit-skin-compose"))
    implementation(project(":kit-about-compose"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    testImplementation(libs.kotlin.test.junit)
}
