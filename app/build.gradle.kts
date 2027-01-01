import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The release key is never in the repo. Point ANYWARE_SIGNING_DIR, or signing.dir in local.properties,
// at a folder with release.jks and signing.properties. Without it, builds use the local debug key.
val signingDir: File? = (System.getenv("ANYWARE_SIGNING_DIR")
    ?: rootProject.file("local.properties").takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use(::load) }.getProperty("signing.dir") })?.let(::File)
val signingProps: Properties? = signingDir?.let { d ->
    Properties().apply { File(d, "signing.properties").inputStream().use(::load) }
}

android {
    namespace = "app.anyware"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.anyware.android"
        minSdk = 28
        targetSdk = 34
        versionCode = (System.getenv("ANYWARE_BUILD_NUMBER") ?: "1").toInt()
        versionName = "0.1.1"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        val tmdbKey = (System.getenv("TMDB_KEY") ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "TMDB_KEY", "\"$tmdbKey\"")
    }

    signingConfigs {
        if (signingProps != null) create("private") {
            storeFile = File(signingDir!!, "release.jks")
            storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias")
            keyPassword = signingProps.getProperty("storePassword")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.findByName("private") ?: signingConfigs.getByName("debug")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("private") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures { compose = true; buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":vpn"))
    implementation(project(":launcher"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.tv.material)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
