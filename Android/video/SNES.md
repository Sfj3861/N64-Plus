# SNES video path (bsnes/libretro)

The SNES core in this repository is bsnes' libretro target:
`SNES/bsnes/target-libretro/libretro.cpp` and `program.cpp`.

## Actual core output
`Program::videoFrame()` renders the frame into `videoOut` and calls
`video_cb(videoOut, filterWidth, filterHeight, filterWidth << 2)`.
The core requests `RETRO_PIXEL_FORMAT_XRGB8888` during initialization.
The fourth callback argument is the row pitch in **bytes**.

## Android bridge added here
- `LibretroVideoBridge.cpp`: resolves the loaded core's
  `retro_set_video_refresh` symbol and registers a callback. It copies each
  frame row using the supplied pitch, then forwards XRGB8888 pixels to Kotlin.
- `LibretroVideoBridge.kt`: loads `libn64plus_video.so` and exposes
  `attachCore(coreHandle, surface)`.
- `EmulatorVideoSurface.kt`: accepts XRGB8888 integer pixels and displays
  them in an aspect-preserving Android SurfaceView.

## Integration contract
1. Build `LibretroVideoBridge.cpp` into an Android shared library named
   `n64plus_video`, linking Android log if desired and the system `dl`
   library. Add the bsnes target-libretro include directory so
   `libretro.h` resolves.
2. Load the SNES libretro core with `dlopen(..., RTLD_NOW)`.
3. Create and attach `EmulatorVideoSurface` to the Activity's view hierarchy.
4. Call `LibretroVideoBridge.attachCore(coreHandle, surface)` before starting
   the core's emulation loop.
5. The frontend must still provide the other libretro callbacks (environment,
   audio, input) and call `retro_init`, `retro_load_game`, and `retro_run`
   as appropriate.

This is the SNES video callback integration layer only. The repository does
not yet include an Android Activity, CMake/Gradle app project, libretro core
loader, or ROM loading flow, so an APK cannot yet be built from this branch
and end-to-end rendering has not been device-tested. The JNI callback copies
each frame to avoid retaining a pointer to bsnes' reusable framebuffer.
