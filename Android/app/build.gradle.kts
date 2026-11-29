plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "org.safjran.n64plus"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.safjran.n64plus"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-beta"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild { cmake { cppFlags += listOf("-std=c++17") } }
    }
    buildTypes { release { isMinifyEnabled = false } }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("main").java.srcDir("../video")
    externalNativeBuild {
        cmake {
            path = file("../video/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}
