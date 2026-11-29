# Video-first development plan

The video pipeline is the project's critical path. Controller customization and multiplayer are paused until Android graphics output is verified.

## Milestone V0 — Android surface validation
- Create a dedicated OpenGL ES 2.0 `GLSurfaceView` video host.
- Verify surface creation, resizing, lifecycle pause/resume, and continuous frame presentation.
- Add a diagnostic renderer that draws a visible test pattern. This tests the Android GPU surface, not emulation output.

## Milestone V1 — Core-to-render bridge
- Define a native video frame contract (dimensions, pixel format, stride, frame lifetime).
- Establish JNI/native integration and thread ownership.
- Confirm the selected emulator core can deliver video frames; do not assume audio output proves video output.

## Milestone V2 — SNES video
- Build and package the bsnes/libretro core for Android ABIs.
- Connect its video callback to the renderer, handling pixel format conversion and texture upload.
- Validate with user-provided, legally obtained game content and diagnostic content.

## Milestone V3 — N64 video
- Investigate the Mupen64Plus Android graphics backend and GLES integration.
- Select a supported graphics plugin/backend and connect lifecycle and surface handling.

## V4+
- Dolphin/Wii/GameCube, optimization, controller overlay, and multiplayer follow after video pipeline reliability.

## Diagnostics
Track surface lifecycle, renderer initialization, GL version, frame count, frame dimensions, dropped frames, and errors. Keep diagnostics visible in development builds.
