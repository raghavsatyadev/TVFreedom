import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(appkit.plugins.kotlin.multiplatform)
    alias(appkit.plugins.kotlin.multiplatform.library)
    alias(appkit.plugins.compose.multiplatform)
    alias(appkit.plugins.compose.compiler)
    alias(appkit.plugins.kotlin.serialization)
}

val repoRoot = rootProject.projectDir.parentFile

kotlin {
    compilerOptions { optIn.add("androidx.compose.material3.ExperimentalMaterial3Api") }
    android {
        namespace = "io.github.raghavsatyadev.tvfreedom.shared"
        compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }
        minSdk = libs.versions.minSdk.get().toInt()
        withHostTest {}
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(appkit.bundles.compose.mp)
            implementation(appkit.compose.constraint.mp)
            implementation(appkit.bundles.lifecycle.mp)
            implementation(appkit.navigation3.ui.mp)
            implementation(appkit.navigationevent.compose)
            implementation(appkit.kotlinx.coroutines.core)
            implementation(appkit.kotlinx.serialization.json)
            implementation(libs.okio)
            implementation(appkit.kotlinx.datetime)
            // Local, opt-in crash and bug reports; api so the app modules can initialize and host it.
            api(appkit.bundles.appkit.diagnostics)
            // AppKit: Dark/Light theme (circular reveal, toggle, Google Sans Flex) and shared UI.
            api(appkit.bundles.appkit.theme)
            api(appkit.bundles.appkit.ui)
            api(appkit.bundles.appkit.energy)
            api(appkit.appkit.onboarding)
            api(appkit.bundles.appkit.updater.play.clean)
            api(appkit.appkit.settings.transfer)
        }
        androidMain.dependencies {
            implementation(appkit.androidx.activity.compose)
            implementation(appkit.androidx.compose.ui)
            implementation(appkit.androidx.compose.foundation)
            implementation(appkit.androidx.compose.material3)
            implementation(appkit.lifecycle.viewmodel.compose)
            implementation(appkit.lifecycle.runtime.compose)
            implementation(appkit.kotlinx.coroutines.android)
            implementation(libs.libadb)
            implementation(libs.conscrypt)
            implementation(libs.bcpkix)
            implementation(libs.mlkit.genai.prompt)
            implementation(libs.anthropic)
            implementation(appkit.ktor.client.core)
            implementation(appkit.ktor.client.okhttp)
            // Android runs ahead of CMP: androidx Navigation 3 alpha and Compose Animation alpha bring
            // SharedContentConfig / DeferredTransitionBehavior.SeekToTarget for predictive back.
            implementation(appkit.bundles.navigation)
            implementation(appkit.lifecycle.viewmodel.navigation3)
            implementation(appkit.androidx.compose.animation)
        }
        getByName("androidHostTest").dependencies {
            implementation(appkit.junit)
            // PlannerTest parses JSON; commonMain's implementation deps don't reach this test set.
            implementation(appkit.kotlinx.serialization.json)
        }
    }
}

compose.resources {
    packageOfResClass = "io.github.raghavsatyadev.tvfreedom.resources"
}

// The tests read data/, lists/ and the goldens from the repo, the same inputs tools/make_golden.py uses.
tasks.withType<Test>().configureEach { systemProperty("tvfreedom.repo", repoRoot.path) }

// Lets Android Studio and the android CLI render the @Previews in commonMain.
dependencies { androidRuntimeClasspath(appkit.androidx.compose.ui.tooling) }

// CMP maps foundation/animation to an older androidx release than compose-ui; mixed Compose versions
// crash R8 builds (NoClassDefFoundError: ComposeUiFlags). Android configurations only, so other
// targets keep the Compose Multiplatform versions they expect.
val composeUi: String = appkit.versions.compose.ui.get()
val alignedComposeGroups =
    setOf("androidx.compose.animation", "androidx.compose.foundation", "androidx.compose.runtime", "androidx.compose.ui")
configurations.matching { it.name.startsWith("android", ignoreCase = true) }.configureEach {
    resolutionStrategy.eachDependency {
        val alignRipple = requested.group == "androidx.compose.material" && requested.name.startsWith("material-ripple")
        if (requested.group in alignedComposeGroups || alignRipple) {
            useVersion(composeUi)
            because("one androidx Compose version across CMP and androidx tooling")
        }
    }
}
