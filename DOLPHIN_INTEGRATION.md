# Dolphin integration — single APK

## Target

Ship Nintendo 64 (Lemuroid/Libretro) and Nintendo GameCube + Wii (Dolphin) in the same N64 Plus APK. A separately installed Dolphin app is not an acceptable final architecture.

## Verified upstream architecture

- N64 Plus currently builds the Lemuroid Android application from a CI checkout of `Swordfish90/Lemuroid`.
- The N64 Plus repository declares the official Dolphin repository as `third_party/dolphin`, pinned to commit `44a1e006d172b426c489581ee1c362b82438438d`; the build workflow now initializes it recursively and prepares its Android frontend as part of the Lemuroid build.
- Dolphin's Android frontend is a native Android application, not a Libretro core. At the pinned revision its Android module uses the application plugin, its own `DolphinApplication`, launcher activities, JNI/native C++ build, compile/target SDK 37, NDK `30.0.15729638`, and ABI filters for `arm64-v8a` and `x86_64`.
- Lemuroid upstream starts at AGP 8.4.0 and Kotlin 2.0.21, while pinned Dolphin uses AGP 9.2.1 and Kotlin 2.4.0. `scripts/prepare_lemuroid_toolchain.py` adapts the CI checkout to AGP 8.9.1, Kotlin 2.4.0, Gradle 8.11.1, compile/build SDK 37, and minSdk 24. The embedded module uses NDK 30.0.15729638 and CMake 3.31.6 (Dolphin's declared minimum is 3.25.0+). This is a compatibility configuration under CI validation, not yet a confirmed successful build.
- `DolphinApplication.onCreate()` performs essential native initialization (`System.loadLibrary("main")`), USB adapter setup, activity tracking, and Dolphin directory initialization. A library manifest cannot replace the host application's `Application` class, so this initialization must be moved behind a host-callable initializer and the Dolphin singleton/context references must be adapted before the frontend can run inside Lemuroid.
- Consequently, adding Dolphin to Lemuroid's core list or copying its APK cannot produce a unified app.

## Host Application bootstrap adaptation

The repository now contains the first source-level adapter for this boundary:

- `dolphin-adapter/DolphinRuntime.kt` replaces Dolphin's `Application` subclass with an idempotent runtime object initialized by the host.
- `scripts/prepare_dolphin_frontend.py` copies Dolphin's Android `app/src/main` into `:dolphin-frontend`, converts the module from `com.android.application` to `com.android.library`, removes its Application and launcher ownership, adapts `DolphinApplication` and application-specific `BuildConfig` references, and wires the module into `:lemuroid-app`. It inserts `DolphinRuntime.initialize(this)` into Lemuroid's existing `LemuroidApplication.onCreate()` in the main process.
- The runtime preserves Dolphin's initialization order: activity lifecycle tracking, JNI library load, USB manager setup for GameCube/Wii adapters, and asynchronous Dolphin directory initialization.
- The Lemuroid `:game` process is intentionally excluded from this first initialization path; Dolphin's activities are to run in the main process unless the final manifest architecture explicitly changes.

The adapter is now part of the CI preparation path. The generated library is ARM64-only and its CMake root points to the pinned Dolphin checkout. `scripts/inject_n64plus.py` also adds a Dolphin button to the Lemuroid home screen which explicitly launches Dolphin's embedded `ui.main.MainActivity` in the same app process. This is source-level integration; successful compilation, packaging and real-device execution still require validation.

## Integration architecture

1. Pin a reviewed Dolphin revision (do not track an unpinned moving branch). **Done:** commit `44a1e006d172b426c489581ee1c362b82438438d`.
2. Build Dolphin's native libraries for the supported Android ABIs in the N64 Plus CI pipeline, using Dolphin's own CMake configuration and required submodules/dependencies. **Configured in CI; build not yet verified.**
3. Convert/adapt Dolphin's Android frontend into an embeddable Android library. **Source conversion and Gradle inclusion are automated; compilation/packaging still pending.**
4. Keep one application ID, one launcher, and one APK. **A home-screen entry now launches Dolphin's embedded library Activity.** Per-game launch/storage flow remains Dolphin's own frontend behavior and must be validated; do not copy copyrighted game files.
5. Bridge N64 Plus controller routing to Dolphin's controller subsystem, including touch controls, physical gamepads, and Bluetooth controllers. Dolphin-specific controller mapping remains independent of Libretro port mapping.
6. Add lifecycle, audio focus, save-state, storage-permission, orientation, and process/native-crash handling.
7. Build and test on arm64 hardware. Verify at least one GameCube title and one Wii title, graphics backends, audio, suspend/resume, controller input, and return-to-library behavior.

## Build and release gates

- The N64 Plus GitHub Actions workflow now checks out Dolphin recursively, transforms its Android frontend into `:dolphin-frontend`, and requests a single debug APK containing both projects. A successful build has not yet been observed.
- No GameCube/Wii support may be advertised until Dolphin native libraries and the embedded Android frontend are both packaged in the same APK and real-device tests pass.
- Do not use a stub Activity, external-app intent, or separate Dolphin APK as a substitute for this requirement.
- Preserve upstream Dolphin licensing and notices, and audit all redistributed dependencies before release.

## Current status

The official Dolphin submodule remains pinned at `44a1e006d172b426c489581ee1c362b82438438d`. CI now checks out its Android source, prepares `:dolphin-frontend` as an Android library, wires it into Lemuroid, moves initialization into the single host Application, and adds a home-screen entry to Dolphin's frontend. The module is configured for `arm64-v8a` with CMake 3.31.6 and NDK 30.0.15729638.

The Actions pipeline has passed Dolphin/Lemuroid checkout and Android SDK installation in a recent attempt, but setup-gradle stopped on an unrelated wrapper JAR nested in the SDL sample project. The workflow now removes only that unused sample wrapper from the CI workspace while retaining Gradle wrapper validation. The latest run is the validation attempt for that adjustment. No successful Gradle build, final APK, native library packaging, or on-device GameCube/Wii test is confirmed yet.

No GameCube/Wii support should be advertised as working until the single APK builds, contains `libmain.so` for `arm64-v8a`, launches the embedded frontend, and passes real-device testing.
