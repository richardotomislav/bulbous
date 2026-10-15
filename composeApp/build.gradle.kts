import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.gradle.api.tasks.bundling.Zip

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.baselineprofile)
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.addAll(listOf("-Xexpect-actual-classes"))
        }
    }
    
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.addAll(listOf("-Xexpect-actual-classes"))
        }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.glance.appwidget)
            implementation(libs.glance.material3)
            implementation(libs.koin.android)
            implementation(libs.kotlinx.coroutinesJdk9)
            // ART consumes the bundled baseline-prof.txt at install time.
            implementation(libs.androidx.profileinstaller)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.materialIconsExtended)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutinesCore)
            implementation(libs.kotlinx.serializationJson)
            implementation(libs.koin.core)
            implementation(libs.haze)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutinesTest)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
        }
        jvmTest.dependencies {
            // Header layout at the maximum font scale is measurable off-device (#37).
            implementation(libs.compose.uiTest)
        }
    }
}

android {
    namespace = "com.rtapps.bulbous"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.rtapps.bulbous"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // Strip the Play dependency-metadata block from artifacts (smaller, reproducible).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildTypes {
        getByName("release") {
            // R8 code shrinking + resource shrinking. Keep rules for the reflection
            // boundaries (kotlinx.serialization, Glance actions) live in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    debugImplementation(libs.compose.uiTooling)
    // Baseline profile producer: :baselineprofile's generator output lands in
    // src/androidMain/generated/baselineProfiles and ships in release builds.
    "baselineProfile"(project(":baselineprofile"))
}

// Compose compiler diagnostics, opt-in: ./gradlew ... -PcomposeReports
// Reports land in build/compose_reports (skippability/restartability per composable)
// and build/compose_metrics (module-level stats).
composeCompiler {
    if (project.hasProperty("composeReports")) {
        reportsDestination = layout.buildDirectory.dir("compose_reports")
        metricsDestination = layout.buildDirectory.dir("compose_metrics")
    }
}

compose.desktop {
    application {
        mainClass = "com.rtapps.bulbous.MainKt"

        buildTypes.release.proguard {
            optimize.set(true)
            // Keep stack traces readable and serialization intact on desktop.
            obfuscate.set(false)
            configurationFiles.from(project.file("desktop-proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Bulbous"
            packageVersion = "1.0.0"
            // Trimmed JRE image: output of :composeApp:suggestRuntimeModules.
            // Re-run that task after adding dependencies that touch new JDK modules.
            modules("java.instrument", "jdk.unsupported")
        }
    }
}

tasks.register<Zip>("packagePortable") {
    group = "compose desktop"
    description = "Creates a portable ZIP distribution of the desktop application."
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    archiveFileName.set("Bulbous-portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks.register<Zip>("packagePortableRelease") {
    group = "compose desktop"
    description = "Creates a portable ZIP distribution of the release desktop application."
    dependsOn("createReleaseDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main-release/app"))
    archiveFileName.set("Bulbous-portable-release.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
