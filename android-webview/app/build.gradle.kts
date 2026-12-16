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
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            // Debug-signed so CI artifacts are sideloadable (an unsigned
            // release APK cannot be installed). For a Play/store release,
            // point signingConfig at a real keystore from CI secrets instead.
            signingConfig = signingConfigs.getByName("debug")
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Deliberately zero third-party dependencies: no AndroidX, no analytics,
// no crash reporters, no ads. Everything is platform APIs only.
dependencies {}
