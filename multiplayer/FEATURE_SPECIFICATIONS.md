# N64 Plus feature specifications

## Bluetooth multi-device controller (planned)
- One Android device is the emulator host; other Android devices act as controllers over Bluetooth.
- Use Bluetooth Classic RFCOMM as an initial transport, with a pairing/connection UI and a controller layout consistent with Lemuroid.
- Host receives button-down/button-up events and maps them to Libretro input state.
- Requirements: Android runtime permissions for nearby Bluetooth devices, reconnection, disconnect handling, per-controller mapping, and tests.
- This is not implemented yet; Bluetooth support in Android for ordinary external gamepads does not itself make another phone a controller.

## FPS overlay (planned)
- Measure the emulator/core frame cadence, not display refresh rate or device FPS.
- Avoid fabricating values; if the core exposes no reliable timing metric, report the limitation.
- Add a toggle and overlay in the game screen, styled consistently with Lemuroid.

## Integer render scale (planned; not a filter)
- Add a setting for integer scale factors 1x through 10x.
- This is a render-resolution / pixel-grid scaling option, not a shader or post-processing filter.
- Must investigate Libretro/GLRetroView rendering and device GPU limits first. The setting should preserve aspect ratio and use nearest-neighbor sampling where appropriate.
- The factor is a requested scale and may be capped by the core/device output limits; 10x is not guaranteed to be available for every game/device.
- This feature is not implemented yet.
