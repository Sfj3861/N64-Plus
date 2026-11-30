"use strict";

const http = require("node:http");
const crypto = require("node:crypto");
const { WebSocketServer, WebSocket } = require("ws");

const PORT = Number(process.env.PORT || 8080);
const rooms = new Map();
const CODE_LENGTH = 6;
const ROOM_TTL_MS = 15 * 60 * 1000;
const MAX_MESSAGE_BYTES = 64 * 1024;

function newCode() {
  let code;
  do { code = String(crypto.randomInt(0, 10 ** CODE_LENGTH)).padStart(CODE_LENGTH, "0"); }
  while (rooms.has(code));
  return code;
}

function send(ws, value) {
  if (ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(value));
}

function removePeer(room, role) {
  const peer = room[role];
  if (!peer) return;
  room[role] = null;
  try { peer.close(1000, "peer disconnected"); } catch {}
  const other = room[role === "host" ? "controller" : "host"];
  send(other, { type: "peer-left" });
  if (!room.host && !room.controller) rooms.delete(room.code);
}

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "content-type": "application/json" });
    return res.end(JSON.stringify({ ok: true, service: "n64-plus-signaling", activeRooms: rooms.size }));
  }
  res.writeHead(404);
  res.end("Not found");
});

const wss = new WebSocketServer({ noServer: true, maxPayload: MAX_MESSAGE_BYTES });
server.on("upgrade", (req, socket, head) => {
  if (req.url !== "/signal") {
    socket.write("HTTP/1.1 404 Not Found\r\n\r\n");
    socket.destroy();
    return;
  }
  wss.handleUpgrade(req, socket, head, ws => wss.emit("connection", ws, req));
});

wss.on("connection", ws => {
  let role = null;
  let room = null;
  let authenticated = false;

  const authTimer = setTimeout(() => {
    if (!authenticated) ws.close(4001, "authentication timeout");
  }, 10000);

  ws.on("message", raw => {
    let msg;
    try { msg = JSON.parse(raw.toString()); } catch { return send(ws, { type: "error", error: "invalid-json" }); }
    if (!msg || typeof msg.type !== "string") return;

    if (!authenticated) {
      if (msg.type === "create") {
        role = "host";
        const code = newCode();
        room = { code, host: ws, controller: null, expiresAt: Date.now() + ROOM_TTL_MS };
        rooms.set(code, room);
        authenticated = true;
        clearTimeout(authTimer);
        return send(ws, { type: "created", code, expiresInSeconds: ROOM_TTL_MS / 1000 });
      }
      if (msg.type === "join" && typeof msg.code === "string" && /^\d{6}$/.test(msg.code)) {
        const found = rooms.get(msg.code);
        if (!found || found.expiresAt < Date.now()) return send(ws, { type: "error", error: "room-not-found" });
        if (found.controller) return send(ws, { type: "error", error: "room-full" });
        role = "controller";
        room = found;
        room.controller = ws;
        authenticated = true;
        clearTimeout(authTimer);
        send(ws, { type: "joined", code: room.code });
        send(room.host, { type: "peer-joined" });
        return;
      }
      return send(ws, { type: "error", error: "send-create-or-join" });
    }

    if (!room || room.expiresAt < Date.now()) {
      send(ws, { type: "error", error: "room-expired" });
      return removePeer(room || {}, role);
    }

    const allowed = new Set(["offer", "answer", "ice", "ready", "button"]);
    if (!allowed.has(msg.type)) return send(ws, { type: "error", error: "unsupported-message" });
    if (msg.type === "button") {
      // Button events are intended for the established WebRTC DataChannel,
      // not the signaling socket. Reject them here to keep game input P2P.
      return send(ws, { type: "error", error: "send-input-over-webrtc-datachannel" });
    }
    const target = room[role === "host" ? "controller" : "host"];
    if (!target) return send(ws, { type: "error", error: "peer-not-connected" });
    send(target, { type: msg.type, payload: msg.payload, from: role });
  });

  ws.on("close", () => {
    clearTimeout(authTimer);
    if (room && role) removePeer(room, role);
  });
  ws.on("error", () => {
    clearTimeout(authTimer);
    if (room && role) removePeer(room, role);
  });
});

setInterval(() => {
  const now = Date.now();
  for (const [code, room] of rooms) {
    if (room.expiresAt <= now) {
      send(room.host, { type: "room-expired" });
      send(room.controller, { type: "room-expired" });
      removePeer(room, "host");
      removePeer(room, "controller");
      rooms.delete(code);
    }
  }
}, 30000).unref();

server.listen(PORT, "0.0.0.0", () => {
  console.log(`N64 Plus signaling listening on :${PORT}`);
});
