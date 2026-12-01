# N64 Plus feature specifications

## Bluetooth multi-device controller
- One Android device runs the emulator (host); additional Android devices act as gamepads.
- Transport: Bluetooth Classic RFCOMM with explicit Android pairing and connection status.
- N64 layout includes D-pad, A/B, Z, L/R, Start, C-button directions and an analog stick.
- The host translates button-down/button-up events into Libretro key events and analog movement into Libretro motion events on ports 1–3.
- Android 12+ Bluetooth connection permission, disconnect cleanup and clean shutdown are implemented in the prototype.
- Status: source implementation present; latest build and physical-device tests pending.

## FPS overlay
- Display measured emulator/core frame cadence, not display refresh rate or device FPS.
- The monitor counts LibretroDroid FrameRendered events.
- An in-game control toggles the FPS chip.
- Status: source integration present; build and on-device accuracy validation pending.

## 3D render-resolution adaptation (not a filter)
- Applies to the N64 Mupen64Plus-Next core using GLideN64's EnableNativeResFactor option.
- The factor is calculated from the measured game viewport in pixels, preserving a uniform scale.
- EnableNativeResTexrects is enabled to keep supported 2D texture rectangles at native resolution.
- No post-processing shader, image filter or final-frame zoom is used.
- Other cores are left unchanged unless they expose an equivalent documented internal 3D render-target control.
- Status: source implementation present; build and per-game device validation pending.

## Authorized ROM catalog
- Initial entry: µCity 1.3 for Game Boy Color, including the compatibility ROM variant.
- The author's project identifies the game as free and GPLv3+; both release assets have pinned SHA-256 checksums.
- Downloads are stored in Lemuroid's internal ROM directory and verified before they are retained.
- Status: catalog prototype present; library refresh and download testing pending. Expand only with individually verified rights.
