# N64 Plus development roadmap

All additions should follow the upstream Lemuroid UI/UX and reuse its components wherever possible.

## Status
- [x] Lemuroid source is fetched by the CI workflow and branded as N64 Plus.
- [x] Build workflow exists (latest workflow changes still need validation).
- [x] Multiplayer role-selection UI prototype exists.
- [x] Upstream Lemuroid save-state slots and quick save/load are inherited; APK validation is pending.
- [ ] Bluetooth RFCOMM transport, controller UI, permissions, and Libretro input integration.
- [ ] Emulator/core-derived FPS overlay (never device refresh rate).
- [ ] 3D render-resolution / viewport adaptation for compatible 3D cores only.
- [ ] Authorized homebrew/public-domain ROM catalog, download manager, integrity checks, and import into the library.
- [ ] Dedicated settings, regression tests, and release build.

## Graphics scope
- 3D resolution adaptation changes the render target or viewport where the core supports it; it is not an image filter.
- 2D image scaling and filters remain the responsibility of Lemuroid's existing functionality.

## Legal catalog scope
Downloads are limited to homebrew, public-domain, or explicitly authorized ROMs. No unauthorized commercial ROM distribution.

## Multiplayer
A connected Bluetooth phone is not considered a functional controller until its button events are mapped into the active Libretro player input state.
