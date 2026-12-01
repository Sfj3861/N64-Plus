# N64 Plus development roadmap

All additions must follow the upstream Lemuroid UI/UX and reuse its components wherever possible.

## Status
- [x] Lemuroid source is fetched by the CI workflow and branded as N64 Plus.
- [x] Build workflow exists (latest workflow changes still need validation).
- [x] Multiplayer UI prototype (host/controller role selection).
- [x] Signaling server prototype (Node.js/WebSocket; not deployed).
- [x] Upstream Lemuroid save-state slots and quick save/load exist in its game menu and ViewModel; N64 Plus currently inherits this functionality, pending APK validation.
- [ ] Validate the injected multiplayer UI in an APK.
- [ ] WebRTC P2P transport, signaling client, ICE exchange, RTCDataChannel controller events and input integration.
- [ ] Authorized homebrew ROM catalog, download manager, integrity checks, and import into the library's ROM directory.
- [ ] Emulator/core-derived game FPS overlay (not device display refresh rate).\n- [ ] Bluetooth-connected phone/tablet controllers, input mapping and multi-device pairing.\n- [ ] Integer render scale 1x–10x (actual render resolution/pixel grid, not a filter); investigate core/GPU limits.
- [ ] Dedicated settings and polish for N64 Plus features.
- [ ] Full regression tests and release build.

## Legal catalog scope
Downloads are limited to homebrew, public-domain, or explicitly authorized ROMs. No unauthorized commercial ROM distribution.

## Multiplayer server
The signaling prototype is under `multiplayer-server/`. It is not deployed; production configuration, secure deployment and TURN support remain outstanding.
