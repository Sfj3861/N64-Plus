# Android Libretro video host (SNES prototype)

## Native host implemented

- Loads an Android Libretro core from an absolute `.so` path with `dlopen`.
- Resolves required Libretro API symbols and validates `RETRO_API_VERSION`.
- Registers environment, video, audio and input callbacks before `retro_init()`.
- Negotiates `RETRO_PIXEL_FORMAT_XRGB8888`, matching the bsnes libretro renderer.
- Loads a ROM by filesystem path, then calls `retro_run()` on a dedicated worker.
- Forwards each real core frame (respecting the Libretro byte pitch) to `EmulatorVideoSurface`.
- Uses the core's reported frame rate when supplied, with a 60 Hz fallback.
- Stops the worker before unloading the game, deinitializing and closing the shared library.
- Exposes `lastError()` so the Android UI can show why core startup failed.

## Build the native bridge

This directory contains an Android CMake target. It uses the vendored Libretro header at `SNES/bsnes/target-libretro/libretro.h`.

Configure it from an Android Gradle module using `externalNativeBuild`, or build it directly with the Android NDK:

```sh
cmake -S Android/video -B build/android-video \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-24
cmake --build build/android-video
```

A GitHub Actions workflow also checks that the native bridge compiles for `arm64-v8a`.

The GitHub Actions Android build now compiles the vendored bsnes Libretro target with the NDK for arm64-v8a, renames the resulting `libretro.so` to `libbsnes.so`, and packages it in the APK under `lib/arm64-v8a/`. The Activity loads this packaged core automatically; users only select a ROM.

## Kotlin integration

Place `EmulatorVideoSurface.kt` and `LibretroVideoBridge.kt` in the app module under package `org.safjran.n64plus.video`. Add the native CMake target to the app's Gradle `externalNativeBuild` configuration and ensure the resulting `libn64plus_video.so` is packaged for the device ABI.

Example from an Activity or emulator screen:

```kotlin
val videoSurface = EmulatorVideoSurface(this)
setContentView(videoSurface)

val started = LibretroVideoBridge.startSnes(
    coreSoPath,                 // absolute path to the Android bsnes .so
    romPath,                    // absolute path to an extracted SNES ROM
    filesDir.absolutePath,      // writable system/save directory
    videoSurface
)

if (!started) {
    val reason = LibretroVideoBridge.lastError()
    // Show reason in the app UI.
}

// On exit:
LibretroVideoBridge.stopSnes()
```

The ROM must be accessible as a normal filesystem file. For special bsnes content types (for example Game Boy or BS-X), the required BIOS files must be present in the supplied data directory.

## Current limitations

- Input currently returns neutral state; controller/keyboard mapping is not implemented.
- Audio callbacks currently discard samples; Android audio output is not implemented.
- Core option values, content archives, save states and several optional environment interfaces are not implemented.
- A minimal Android app module and Activity now exist: the bsnes core is intended to be bundled in the APK, so users select an extracted ROM, start the core and view its output surface.
- The workflow builds and packages the bsnes core for arm64-v8a; the APK build must pass before the packaged binary is considered verified.
- CI is being extended to build a debug APK and package the arm64 native bridge. No physical-device runtime test has been performed.

**Status:** the Android app shell and native frame path are implemented in source. The build workflow is validating the APK; actual on-device video is not yet verified. Do not treat this prototype as a working APK yet.
