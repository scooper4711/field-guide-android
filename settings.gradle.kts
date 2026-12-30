pluginManagement {
    // tabletop-kit-android's conventions (`tabletopkit.kotlin-module`), from the `kit` submodule.
    includeBuild("kit/build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "field-guide-android"
include(":catalog", ":browser", ":skins", ":lore", ":books", ":sync", ":pdf", ":app")

// What the Tableside Toolkit's Android apps share, built as part of this build with this build's versions.
include(":kit-skins", ":kit-skin-compose", ":kit-about-compose", ":kit-files", ":kit-http", ":kit-drive")
project(":kit-skins").projectDir = file("kit/skins")
project(":kit-skin-compose").projectDir = file("kit/skin-compose")
project(":kit-about-compose").projectDir = file("kit/about-compose")
project(":kit-files").projectDir = file("kit/files")
project(":kit-http").projectDir = file("kit/http")
project(":kit-drive").projectDir = file("kit/drive")
