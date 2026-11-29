# Android video frontend prototype

This branch introduces a standalone Android `SurfaceView` video sink at
`Android/video/EmulatorVideoSurface.kt`.

## Frame contract
- Input: tightly packed RGBA8888 pixels (4 bytes per pixel), row-major.
- `submitFrame(rgba, width, height)` copies a frame to an Android Bitmap and presents it on the surface.
- The view preserves aspect ratio and letterboxes with black.
- This is a frontend rendering component, **not yet connected to any emulator core**.

## Integration required
The app must instantiate `EmulatorVideoSurface` from its Activity and add it to the UI.
A JNI/native bridge or core-specific adapter must copy/convert each core frame into RGBA8888 and call
`submitFrame`. The current repository tree does not contain an app Activity/build configuration for
this prototype, so the component cannot yet be built into an APK or tested on-device.
