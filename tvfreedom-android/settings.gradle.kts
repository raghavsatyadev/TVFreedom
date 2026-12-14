@file:Suppress("UnstableApiUsage")
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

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
        mavenLocal { content { includeGroup("com.github.raghavsatyadev.LocalDiagnostics") } }
        maven("https://jitpack.io") // libadb-android, its spake2 dependency, LocalDiagnostics
    }
}

rootProject.buildFileName = "project.gradle.kts"

rootProject.name = "TVFreedom"

include(":composeApp", ":androidCMP", ":baselineprofile")
