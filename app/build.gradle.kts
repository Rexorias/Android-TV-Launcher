plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseStoreFile = layout.buildDirectory.file("release-signing/android-tv-launcher-release.jks")
val releaseStorePassword = System.getenv("ANDROID_TV_RELEASE_STORE_PASSWORD")
val releaseKeyPassword = System.getenv("ANDROID_TV_RELEASE_KEY_PASSWORD")
val releaseKeyAlias = System.getenv("ANDROID_TV_RELEASE_KEY_ALIAS") ?: "launcher-release"
val releaseSigningReady = !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    releaseStoreFile.get().asFile.exists()

android {
    namespace = "de.rexorias.androidtvlauncher"
    compileSdk = 35
    defaultConfig {
        applicationId = "de.rexorias.androidtvlauncher"
        minSdk = 23
        targetSdk = 35
        versionCode = 8
        versionName = "0.8-beta"
    }
    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = releaseStoreFile.get().asFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        getByName("release") {
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                isMinifyEnabled = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = JavaVersion.VERSION_17.toString() }
    packaging { resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*") }
}
dependencies {
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
}
