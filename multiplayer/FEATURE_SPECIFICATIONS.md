# N64 Plus feature specifications

## Bluetooth multi-device controller
- One Android device runs the emulator (host); additional Android devices act as gamepads.
- Transport: Bluetooth Classic RFCOMM with explicit pairing and connection status.
- Controller messages represent button-down and button-up events; the host must translate them into the active Libretro player's input state.
- Support Android 12+ nearby-device runtime permissions, disconnect/reconnect, clean shutdown, and per-controller input mapping.
- The transport layer and the Libretro input bridge are separate components. A connected phone is not considered a working controller until its events reach the emulator core.
- Status: transport implementation is the first development step; UI, permission flow, and Libretro input integration remain pending.

## FPS overlay
- Display measured emulator/core frame cadence, not display refresh rate or device FPS.
- Use a reliable core or rendering callback/timing source; do not estimate from screen refresh.
- Add an in-game toggle and overlay using Lemuroid's existing UI conventions.
- If the active core does not expose a reliable measurement, show that FPS is unavailable rather than inventing a value.
- Status: investigation and implementation pending.

## 3D render-resolution adaptation (not a filter)
- Applies only to games rendered as 3D by a compatible core.
- Adapt the 3D render target / viewport to the available device display area and selected output resolution while preserving the intended aspect ratio.
- This is not a post-processing shader, image filter, or simple zoom of the already-rendered frame.
- 2D games are excluded: their image scaling and filtering remain handled by Lemuroid's existing functionality.
- Availability and maximum resolution depend on the emulator core, graphics backend, and device GPU.
- Status: concept defined; core/backend capability investigation and implementation pending.
