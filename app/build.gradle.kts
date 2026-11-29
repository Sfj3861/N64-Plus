plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.sfj.n64plus"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    defaultConfig {
        applicationId = "com.sfj.n64plus"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.4.0-snes-playable"
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild { cmake { cppFlags += "-std=c++17" } }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    // Extract native libraries into nativeLibraryDir. The frontend loads the
    // Libretro core by filesystem path via dlopen(), not directly from the APK.
    packaging { jniLibs { useLegacyPackaging = true } }
}
dependencies { implementation("androidx.documentfile:documentfile:1.0.1") }