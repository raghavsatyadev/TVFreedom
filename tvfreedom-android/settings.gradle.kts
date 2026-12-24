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
        mavenLocal { content { includeGroup("com.github.raghavsatyadev.AppKit") } }
        maven("https://jitpack.io") // libadb-android, its spake2 dependency, AppKit
    }
    versionCatalogs { create("appkit") { from("com.github.raghavsatyadev.AppKit:catalog:0.2.27") } }
}

rootProject.buildFileName = "project.gradle.kts"

rootProject.name = "TVFreedom"

include(":composeApp", ":androidCMP", ":baselineprofile")
