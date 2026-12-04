plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.xenoorigin.xenion"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.xenoorigin.xenion"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-m1"
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
}
