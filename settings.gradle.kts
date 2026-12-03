pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

plugins {
    // https://github.com/ben-manes/gradle-versions-plugin
    id("io.github.ben-manes.versions.settings") version "0.67.0"
}

rootProject.name = "Locawa"

include(":app")
