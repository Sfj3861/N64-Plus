# Dolphin integration — single APK

## Target

Ship Nintendo 64 (Lemuroid/Libretro) and Nintendo GameCube + Wii (Dolphin) in the same N64 Plus APK. A separately installed Dolphin app is not an acceptable final architecture.

## Verified upstream architecture

- N64 Plus currently builds the Lemuroid Android application from a CI checkout of `Swordfish90/Lemuroid`.
- The N64 Plus repository declares the official Dolphin repository as `third_party/dolphin`, pinned to commit `44a1e006d172b426c489581ee1c362b82438438d`; the current build workflow does not initialize that submodule or compile Dolphin.
- Dolphin's Android frontend is a native Android application, not a Libretro core. At the pinned revision its Android module uses the application plugin, its own `DolphinApplication`, launcher activities, JNI/native C++ build, compile/target SDK 37, NDK `30.0.15729638`, and ABI filters for `arm64-v8a` and `x86_64`.
- Lemuroid's current upstream build declares Android Gradle Plugin 8.4.0, while the pinned Dolphin Android version catalog declares AGP 9.2.1 and Kotlin 2.4.0. Its build also expects SDK 37 and NDK 30. Simply including the Dolphin Gradle project in Lemuroid will therefore cause a plugin/toolchain conflict; the toolchain must be deliberately aligned or Dolphin must be adapted to a compatible pinned toolchain.
- `DolphinApplication.onCreate()` performs essential native initialization (`System.loadLibrary("main")`), USB adapter setup, activity tracking, and Dolphin directory initialization. A library manifest cannot replace the host application's `Application` class, so this initialization must be moved behind a host-callable initializer and the Dolphin singleton/context references must be adapted before the frontend can run inside Lemuroid.
- Consequently, adding Dolphin to Lemuroid's core list or copying its APK cannot produce a unified app.

## Host Application bootstrap adaptation

The repository now contains the first source-level adapter for this boundary:

- `dolphin-adapter/DolphinRuntime.kt` replaces Dolphin's `Application` subclass with an idempotent runtime object initialized by the host.
- `scripts/adapt_dolphin_application.py` removes Dolphin's `android:name` Application declaration, replaces frontend calls to `DolphinApplication.getAppContext()/getAppActivity()` with `DolphinRuntime`, and inserts `DolphinRuntime.initialize(this)` into Lemuroid's existing `LemuroidApplication.onCreate()` in the main process.
- The runtime preserves Dolphin's initialization order: activity lifecycle tracking, JNI library load, USB manager setup for GameCube/Wii adapters, and asynchronous Dolphin directory initialization.
- The Lemuroid `:game` process is intentionally excluded from this first initialization path; Dolphin's activities are to run in the main process unless the final manifest architecture explicitly changes.

The adapter is now part of the CI preparation path. The workflow initializes Dolphin's recursive submodules and the preparation script materializes the Android frontend as an Android library module with an ARM64-only native build configuration. This change is source integration; successful compilation and packaging still require the Actions result.

## Integration architecture

1. Pin a reviewed Dolphin revision (do not track an unpinned moving branch).
2. Build Dolphin's native libraries for the supported Android ABIs in the N64 Plus CI pipeline, using Dolphin's own CMake configuration and required submodules/dependencies.
3. Convert/adapt Dolphin's Android frontend into an embeddable Android library or extract a dedicated emulation library + UI module. Resolve its application-level manifest entries, Application initialization, resources, Gradle plugins, dependency versions, JNI loading, and native library packaging against Lemuroid.
4. Keep one application ID, one launcher, and one APK. Add a GameCube/Wii library section in N64 Plus that launches Dolphin's embedded emulation Activity with a SAF URI / persisted content permission; do not copy copyrighted game files.
5. Bridge N64 Plus controller routing to Dolphin's controller subsystem, including touch controls, physical gamepads, and Bluetooth controllers. Dolphin-specific controller mapping remains independent of Libretro port mapping.
6. Add lifecycle, audio focus, save-state, storage-permission, orientation, and process/native-crash handling.
7. Build and test on arm64 hardware. Verify at least one GameCube title and one Wii title, graphics backends, audio, suspend/resume, controller input, and return-to-library behavior.

## Build and release gates

- The current N64 Plus GitHub Actions workflow only builds Lemuroid. It does not yet fetch or build Dolphin.
- No GameCube/Wii support may be advertised until Dolphin native libraries and the embedded Android frontend are both packaged in the same APK and real-device tests pass.
- Do not use a stub Activity, external-app intent, or separate Dolphin APK as a substitute for this requirement.
- Preserve upstream Dolphin licensing and notices, and audit all redistributed dependencies before release.

## Current status

The existing Dolphin submodule is confirmed to be the official repository at pinned commit `44a1e006d172b426c489581ee1c362b82438438d`. The frontend conversion is now automated by `scripts/prepare_dolphin_frontend.py`: CI checks out the pinned Dolphin submodule, copies its Android frontend into Lemuroid as `:dolphin-frontend`, converts the frontend manifest away from Application/launcher ownership, and wires the module into `lemuroid-app`. The host-Application adapter source and transformation script have been committed, but have not yet been applied to the CI checkout or compiled. The next implementation step is to create a compatibility branch of Dolphin's Android frontend: remove app-only Gradle configuration and launcher ownership, retain its internal Activities/resources/providers, extract `DolphinApplication` initialization into a host-callable runtime initializer, and reconcile plugin/SDK/NDK versions with Lemuroid. Only after that module builds independently should it be included in the N64 Plus application and connected to its library UI.

No GameCube/Wii support is integrated in the APK yet.
