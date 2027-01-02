import java.util.Properties

plugins {
    alias(appkit.plugins.android.application)
    alias(appkit.plugins.compose.multiplatform)
    alias(appkit.plugins.compose.compiler)
    alias(appkit.plugins.baselineprofile)
}

// Compose HotSwan hot reload is opt-in (-Photswan=true), matching sibling apps.
if (providers.gradleProperty("hotswan").orNull == "true") {
    apply(plugin = "com.github.skydoves.compose.hotswan.compiler")
}

// Release signing comes from tvfreedom-android/secret.properties (gitignored): storeFile, storePassword, keyAlias, keyPassword.
val secretProps = Properties().apply {
    rootProject.file("secret.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

val repoRoot = rootProject.projectDir.parentFile

// lists/ in the repo is the single source of truth: copied into the APK's assets at build time.
val bundleLists by tasks.registering(Sync::class) {
    from(File(repoRoot, "lists")) { include("**/*.txt", "community.lst", "extended.lst", "showcase_verified.lst") }
    into(layout.buildDirectory.dir("generated/tvfreedomAssets/lists"))
}

// One APK per ABI; bundle tasks turn splits off (Play splits the .aab itself).
val enableAbiSplits =
    providers
        .gradleProperty("enableAbiSplits")
        .map { it.toBoolean() }
        .orElse(gradle.startParameter.taskNames.none { it.contains("bundle", ignoreCase = true) })
        .get()

android {
    namespace = "io.github.raghavsatyadev.tvfreedom"
    compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.compileSdk.get().toInt()
        versionCode = libs.versions.versionCode.get().toInt()
        versionName = libs.versions.versionName.get()
    }

    splits {
        abi {
            isEnable = enableAbiSplits
            reset()
            if (enableAbiSplits) {
                include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
                isUniversalApk = false
            }
        }
    }

    flavorDimensions += "isPlayStoreVersion"
    productFlavors {
        create("Prod") {
            dimension = "isPlayStoreVersion"
            applicationId = "io.github.raghavsatyadev.tvfreedom"
            resValue("string", "app_name", "TVFreedom")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
        }
        // The GitHub Releases build: the same app as Prod, plus installing its own updates.
        create("Git") {
            dimension = "isPlayStoreVersion"
            applicationId = "io.github.raghavsatyadev.tvfreedom"
            resValue("string", "app_name", "TVFreedom")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
        }
        create("Dev") {
            dimension = "isPlayStoreVersion"
            applicationId = "io.github.raghavsatyadev.tvfreedom.debug"
            resValue("string", "app_name", "TVFreedom [D]")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
        }
    }

    signingConfigs {
        create("release") {
            secretProps.getProperty("storeFile")?.let { storeFile = file(it) }
            storePassword = secretProps.getProperty("storePassword")
            keyAlias = secretProps.getProperty("keyAlias")
            keyPassword = secretProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            if (secretProps.getProperty("storeFile") != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo { include = false }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    androidResources { localeFilters += listOf("en") }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    sourceSets["main"].assets.directories.add(layout.buildDirectory.dir("generated/tvfreedomAssets").get().asFile.path)
    // APK self-installer (PackageInstaller / Termux F-Droid fetch) compiles only into Dev & Git, never Play Prod.
    sourceSets["Dev"].kotlin.srcDir("src/selfInstall/kotlin")
    sourceSets["Git"].kotlin.srcDir("src/selfInstall/kotlin")
    packaging {
        resources.excludes += setOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/INDEX.LIST",
            "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "org/bouncycastle/pqc/**",
            "META-INF/native-image/**", "META-INF/third_party_licenses/**")
    }
}

androidComponents {
    beforeVariants { variant ->
        if (
            (variant.flavorName == "Dev" && variant.buildType != "debug") ||
                (variant.flavorName == "Prod" && variant.buildType == "debug") ||
                (variant.flavorName == "Git" && variant.buildType == "debug")
        ) {
            variant.enable = false
        }
    }
}

// The TVFreedom app runs scripts/termux-setup.sh in Termux to install Claude Code for the user.
val bundleTermuxSetup by tasks.registering(Sync::class) {
    from(File(repoRoot, "scripts")) { include("termux-setup.sh") }
    into(layout.buildDirectory.dir("generated/tvfreedomAssets/termux"))
}

// Transient on-TV helper DEX (labels/icons + remote /dev/uhid pointer & gamepad), deleted from /data/local/tmp after use.
abstract class BuildTvHelperDexTask : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.InputDirectory
    abstract val srcDir: org.gradle.api.file.DirectoryProperty
    @get:org.gradle.api.tasks.Internal
    abstract val classesDir: org.gradle.api.file.DirectoryProperty
    @get:org.gradle.api.tasks.OutputDirectory
    abstract val outDir: org.gradle.api.file.DirectoryProperty
    @get:org.gradle.api.tasks.Input
    abstract val sdkDirPath: org.gradle.api.provider.Property<String>
    @get:org.gradle.api.tasks.Input
    abstract val compileApi: org.gradle.api.provider.Property<String>

    @org.gradle.api.tasks.TaskAction
    fun buildDex() {
        val sdkDir = File(sdkDirPath.get())
        val platformsDir = File(sdkDir, "platforms")
        val api = compileApi.get()
        val androidJar = platformsDir.listFiles()
            ?.filter { it.isDirectory && File(it, "android.jar").isFile }
            ?.sortedWith(compareByDescending<File> { it.name.startsWith("android-$api") }.thenByDescending { it.name })
            ?.firstOrNull()?.let { File(it, "android.jar") }
            ?: error("No android.jar found under ${platformsDir.path}")
        val buildTools = File(sdkDir, "build-tools").listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }?.lastOrNull()
            ?: error("No Android build-tools found under ${sdkDir.path}/build-tools")
        val isWin = System.getProperty("os.name").lowercase().contains("win")
        val d8 = File(buildTools, if (isWin) "d8.bat" else "d8")
        val javac = File(System.getProperty("java.home"), if (isWin) "bin/javac.exe" else "bin/javac")
        val cDir = classesDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        val oDir = outDir.get().asFile.apply { mkdirs() }
        val sources = srcDir.get().asFile.walkTopDown().filter { it.extension == "java" }.map { it.absolutePath }.toList()
        fun runExec(cmd: List<String>) {
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val text = proc.inputStream.bufferedReader().readText()
            if (proc.waitFor() != 0) error("Helper build failed (${cmd.first()}):\n$text")
        }
        runExec(listOf(javac.absolutePath, "-source", "8", "-target", "8", "-Xlint:-options", "-classpath", androidJar.absolutePath, "-d", cDir.absolutePath) + sources)
        val classFiles = cDir.walkTopDown().filter { it.extension == "class" }.map { it.absolutePath }.toList()
        runExec(listOf(d8.absolutePath, "--min-api", "26", "--output", oDir.absolutePath) + classFiles)
        val classesDex = File(oDir, "classes.dex")
        val targetDex = File(oDir, "tvfreedom-helper.dex")
        if (targetDex.exists()) targetDex.delete()
        check(classesDex.renameTo(targetDex)) { "d8 did not produce ${classesDex.path}" }
    }
}

val buildTvHelperDex by tasks.registering(BuildTvHelperDexTask::class) {
    srcDir.set(rootProject.layout.projectDirectory.dir("tv-helper/src"))
    classesDir.set(layout.buildDirectory.dir("intermediates/tvHelperClasses"))
    outDir.set(layout.buildDirectory.dir("generated/tvfreedomAssets/helper"))
    sdkDirPath.set(androidComponents.sdkComponents.sdkDirectory.map { it.asFile.absolutePath })
    compileApi.set(libs.versions.compileSdk)
}

// Bundle locally built v23+ A2UI TV launcher APK into assets/launcher/TVFreedomHome.apk when present.
val bundleLauncherApk by tasks.registering(Sync::class) {
    from(File(repoRoot, "launcher/app/build-tvfreedom/outputs/apk/release")) {
        include("app-release.apk")
        rename("app-release.apk", "TVFreedomHome.apk")
    }
    into(layout.buildDirectory.dir("generated/tvfreedomAssets/launcher"))
}

tasks.named("preBuild") { dependsOn(bundleLists, bundleTermuxSetup, buildTvHelperDex, bundleLauncherApk) }

// Profiles are generated by :baselineprofile (CI: baseline-profile.yml) and committed under
// androidCMP/src/main, so a normal build never launches an emulator.
baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = true
    dexLayoutOptimization = true
}

dependencies {
    implementation(projects.composeApp)
    implementation(appkit.androidx.profileinstaller)
    implementation(appkit.androidx.splashscreen)
    "baselineProfile"(project(":baselineprofile"))
    implementation(appkit.androidx.activity.compose)
    implementation(appkit.androidx.compose.ui)
    implementation(appkit.androidx.compose.foundation)
    implementation(appkit.androidx.compose.material3)
    implementation(appkit.lifecycle.viewmodel.compose)
    // GitHub self-update installer: Dev and Git only, never the Play (Prod) build.
    "DevImplementation"(appkit.appkit.updater.android.installer)
    "GitImplementation"(appkit.appkit.updater.android.installer)
}

// CMP maps foundation/animation to an older androidx release than compose-ui; mixed Compose versions
// crash R8 builds (NoClassDefFoundError: ComposeUiFlags), so keep every androidx Compose core group on one.
val composeUi: String = appkit.versions.compose.ui.get()
val alignedComposeGroups =
    setOf("androidx.compose.animation", "androidx.compose.foundation", "androidx.compose.runtime", "androidx.compose.ui")
configurations.configureEach {
    resolutionStrategy.eachDependency {
        val alignRipple = requested.group == "androidx.compose.material" && requested.name.startsWith("material-ripple")
        if (requested.group in alignedComposeGroups || alignRipple) {
            useVersion(composeUi)
            because("one androidx Compose version across CMP and androidx tooling")
        }
    }
}
