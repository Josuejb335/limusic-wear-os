import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val limusicAppId: String =
    rootProject
        .file("local.properties")
        .takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
        ?.getProperty("limusic.appId")
        ?.takeIf { it.isNotBlank() }
        ?: "com.limusic.android"

android {
    namespace = "com.simohypers.limusic.wear"
    compileSdk = 37

    defaultConfig {
        // Must match :androidApp so Wearable Data Layer API can communicate between phone and watch.
        applicationId = limusicAppId
        minSdk = 26
        targetSdk = 36
        versionCode = 100
        versionName = "0.1.0"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.md",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }
}

kotlin {
    jvmToolchain(21)
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    coreLibraryDesugaring(libs.desugaring)

    // Shared core modules (NO :composeApp, NO :media3, NO :data)
    implementation(projects.common)
    implementation(projects.domain)
    implementation(projects.ktorExt)
    implementation(projects.kotlinYtmusicScraper)
    implementation(projects.wearProtocol)

    // AndroidX & Lifecycle
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.guava)
    implementation(libs.coroutines.play.services)
    implementation(libs.work.runtime.ktx)

    // Wear Compose Material 3 (do NOT mix with mobile Material 3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.navigation)
    implementation(libs.wear.remote.interactions)
    implementation(libs.play.services.wearable)
    debugImplementation(libs.wear.compose.ui.tooling)

    // Media3 (lightweight: audio only, no FFmpeg, no video, no Cast, no Car App)
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.okhttp3.okhttp)

    // Slim local storage (Room + DataStore)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    // Small artwork loader
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}
