# N64 Plus WebRTC signaling

This small Node.js service is the rendezvous/signaling layer. It does **not** carry gameplay input: after WebRTC negotiation, controller button events must travel through the peer-to-peer RTCDataChannel.

## Deploy

Deploy this directory as a Node 20+ web service (for example, on a host that supports persistent WebSockets):

- Build command: `npm install`
- Start command: `npm start`
- Health check: `/health`
- WebSocket endpoint: `wss://YOUR-HOST/signal`

The service keeps rooms in memory. Restarting it closes active rooms. Use a persistent WebSocket-capable instance; serverless request functions are not suitable.

## WebSocket protocol

Connect to `/signal`.

- Host: send `{"type":"create"}`; receive `{"type":"created","code":"123456"}`.
- Controller: send `{"type":"join","code":"123456"}`; receive `{"type":"joined"}`.
- Host receives `peer-joined`.
- Exchange `offer`, `answer`, and `ice` messages using a `payload` property. The server forwards these only to the other peer.
- `peer-left` and `room-expired` notify the remaining peer.

Rooms allow one host and one controller and expire after 15 minutes. Gameplay input is deliberately rejected on the signaling socket: it belongs on the encrypted WebRTC DataChannel.

## Production notes

This is a minimal rendezvous service, not a TURN relay. Configure STUN in the Android WebRTC peer connection; some restrictive NAT/firewall combinations will still require a TURN service. Add authentication, abuse protection, TLS termination, and persistent room storage before public production use.
