import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Firebase is optional: the user places google-services.json here themselves (git-ignored).
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "com.muhasabah.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.muhasabah.app"
        minSdk = 26
        targetSdk = 37
        // CI (GitHub Actions) passes -PversionCode / -PversionName for every automatic release.
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 8
        versionName = (findProperty("versionName") as String?) ?: "2.6"
        // Where the app looks for updates (the latest GitHub release); -PupdateBase=… only for local tests.
        val updateBase = (findProperty("updateBase") as String?) ?: "https://github.com/MdAsifHossn/muhasabahapp/releases/latest/download/"
        buildConfigField("String", "UPDATE_BASE", "\"$updateBase\"")
        buildConfigField("String", "SITE", "\"https://amalnama.vercel.app\"")
        buildConfigField("String", "SITE_HOST", "\"amalnama.vercel.app\"")
    }

    // Release signing: your own key from ../keystore.properties (git-ignored; storeFile, storePassword,
    // keyAlias, keyPassword) when present, otherwise the debug key so the fast APK can be sideloaded.
    val keystoreFile = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystoreFile.exists()) {
            create("upload") {
                val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (keystoreFile.exists()) signingConfigs.getByName("upload") else signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // "আমলনামা টেস্ট": a second app beside the real one, talking to a website running on this PC
        // (adb reverse tcp:3100 tcp:3100). Never released; no Firebase, no self-update.
        create("localtest") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".test"
            buildConfigField("String", "SITE", "\"http://localhost:3100\"")
            buildConfigField("String", "SITE_HOST", "\"localhost\"")
            buildConfigField("String", "UPDATE_BASE", "\"http://localhost:3100/no-updates/\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// The test app's id is not in google-services.json.
tasks.matching { it.name == "processLocaltestGoogleServices" }.configureEach { enabled = false }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.okhttp.doh)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.datasource)
    implementation(libs.media3.database)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
}
