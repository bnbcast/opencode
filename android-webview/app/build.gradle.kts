plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bnbcast.opencodewebview"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bnbcast.opencodewebview"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            // Debug-signed by default so CI artifacts are sideloadable.
            // For a Play/store release, add a signingConfig backed by secrets.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// Deliberately zero third-party dependencies: no AndroidX, no analytics,
// no crash reporters, no ads. Everything is platform APIs only.
dependencies {}
