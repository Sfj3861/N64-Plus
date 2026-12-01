# N64 Plus development roadmap

All additions should follow upstream Lemuroid UI/UX and reuse its components wherever possible.

## Current implementation status
- [x] Lemuroid source is fetched by CI and branded as N64 Plus.
- [x] Bluetooth Classic RFCOMM transport, host/controller screens, N64 digital controls, C-button directions and analog stick input bridge are implemented in source.
- [x] Emulator FPS monitor and in-game show/hide overlay are implemented using LibretroDroid frame-render events.
- [x] N64 GLideN64 internal 3D resolution adaptation is implemented using the core's native-resolution factor and native-resolution 2D texrect option.
- [x] Legal homebrew catalog prototype downloads µCity GBC and its compatibility build, then verifies SHA-256 before retaining the file in Lemuroid's ROM directory.
- [ ] Validate the latest full Android build and fix any compile errors.
- [ ] Test Bluetooth with multiple physical Android devices and verify button mapping in actual games.
- [ ] Verify FPS readings against known core frame rates and test the overlay on-device.
- [ ] Test N64 3D resolution adaptation across device sizes, orientations and games; add safe fallback for unsupported cores.
- [ ] Verify downloaded ROMs appear in the library after refresh; expand the catalog only with individually verified redistribution rights.
- [ ] Add regression tests, settings polish, and release build.

## Graphics scope
- N64 Mupen64Plus-Next / GLideN64 uses the mupen64plus-EnableNativeResFactor core option to select an internal render resolution based on the actual game viewport.
- The mupen64plus-EnableNativeResTexrects option is enabled so supported 2D texture rectangles remain at native resolution.
- This is a core render-buffer option, not a post-processing shader or image filter. Other cores are not automatically modified.
- If the active core does not expose a compatible option, the feature must leave its settings untouched.

## Legal catalog scope
- Downloads are limited to homebrew, public-domain, or explicitly authorized ROMs.
- The initial catalog contains µCity 1.3 for Game Boy Color and its compatibility variant, published by its author under GPLv3+.
- Each downloadable file is checked against its published SHA-256 digest.
- No unauthorized commercial ROM distribution.

## Multiplayer
- The host forwards Bluetooth button and analog events into Libretro ports 1–3, leaving port 0 for the host's own controller.
- Disconnected devices have their pressed buttons and analog axes released.
- A connected phone is not considered verified until tested against the active core on real devices.

Release rule: do not label or publish a beta until all requested functions pass build and device validation.
