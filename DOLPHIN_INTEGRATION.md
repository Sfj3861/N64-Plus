# Dolphin integration — single APK

## Target

Ship Nintendo 64 (Lemuroid/Libretro) and Nintendo GameCube + Wii (Dolphin) in the same N64 Plus APK. A separately installed Dolphin app is not an acceptable final architecture.

## Verified upstream architecture

- N64 Plus currently builds the Lemuroid Android application from a CI checkout of `Swordfish90/Lemuroid`.
- The N64 Plus repository declares the official Dolphin repository as `third_party/dolphin`, but the current build workflow does not initialize that submodule or compile Dolphin.
- Dolphin's Android frontend is a native Android application, not a Libretro core. Its Android module uses the application plugin, its own `DolphinApplication`, launcher activities, JNI/native C++ build, and ABI filters for `arm64-v8a` and `x86_64`.
- Consequently, adding Dolphin to Lemuroid's core list or copying its APK cannot produce a unified app.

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

Planning and upstream architecture inspection only. Dolphin is **not integrated** in the APK yet.
