# Android Libretro video host (SNES prototype)

## Implemented in this branch
- Native host loads a compatible Android Libretro core with `dlopen`.
- Resolves required Libretro functions and checks `RETRO_API_VERSION`.
- Registers environment, video, audio and input callbacks.
- Requests XRGB8888 and copies each real core frame to `EmulatorVideoSurface`.
- Loads a ROM from a filesystem path and calls `retro_run()` on a dedicated worker thread.
- Stop path joins the worker, unloads the game, deinitializes and closes the core.

## Build integration
Use this directory's `CMakeLists.txt` as an Android externalNativeBuild target. It includes the vendored header at `SNES/bsnes/target-libretro/libretro.h`. The app must also build/package the bsnes core as an Android shared library and pass its absolute path.

Example:
```kotlin
val started = LibretroVideoBridge.startSnes(
    coreSoPath, romPath, filesDir.absolutePath, videoSurface
)
if (!started) showCoreLoadError()
```
Call `LibretroVideoBridge.stopSnes()` when leaving the emulator.

## Not finished / not verified
- Input currently returns neutral state; no controller mapping yet.
- Audio callbacks currently discard samples; no Android audio output yet.
- Core options, content archives, save states and several optional environment interfaces are not implemented.
- This repository still has no standalone Android app module wired to this target. The app must package the bsnes core and invoke this bridge.
- No APK build or physical-device runtime test has been performed. Therefore this is host integration code, not a claim that video already renders on a device.
