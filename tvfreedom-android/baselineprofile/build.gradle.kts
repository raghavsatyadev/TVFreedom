plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "io.github.raghavsatyadev.tvfreedom.baselineprofile"
    compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.compileSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":androidCMP"

    flavorDimensions += "isPlayStoreVersion"
    productFlavors {
        create("Prod") { dimension = "isPlayStoreVersion" }
        create("Git") { dimension = "isPlayStoreVersion" }
        create("Dev") { dimension = "isPlayStoreVersion" }
    }

    // Gradle Managed Device: CI (and any machine) generates profiles on a fresh AOSP emulator, so no
    // physical phone has to be attached. Rooted AOSP images let the benchmark compile the app.
    testOptions {
        managedDevices {
            localDevices.create("pixel6Api34") {
                device = "Pixel 6"
                apiLevel = 34
                systemImageSource = "aosp"
            }
        }
    }
}

baselineProfile {
    managedDevices += "pixel6Api34"
    useConnectedDevices = false
}

dependencies {
    implementation(libs.androidx.test.ext)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}

// The app's applicationId differs per flavor (Dev adds ".debug"); hand the tested one to the
// instrumentation so the benchmarks never hard-code it.
androidComponents {
    onVariants { v ->
        val artifactsLoader = v.artifacts.getBuiltArtifactsLoader()
        val targetAppIdProvider =
            v.testedApks.map { testedApk -> artifactsLoader.load(testedApk)?.applicationId ?: "" }
        v.instrumentationRunnerArguments.put("targetAppId", targetAppIdProvider)
    }
}
