/**
 * GLauncher Relay Server — WebSocket Edition
 * Compatible con Render.com (solo HTTP/WS, sin TCP dinámico).
 *
 * Protocolo WebSocket en /relay:
 *  - Host  → query: ?role=host
 *    · Servidor asigna código de 6 chars y responde JSON: { type:"room", code:"ABCD12" }
 *    · Cuando llega un jugador, servidor envía al host: { type:"peer", peerId:"uuid" }
 *    · Host retransmite frames binarios/texto para ese peerId con header peerId+":"+payload
 *
 *  - Jugador → query: ?role=join&room=CODE
 *    · Servidor responde JSON: { type:"joined", peerId:"uuid" }
 *    · A partir de ahí, mensajes binarios/texto son retransmitidos al host del room
 *    · El host responde y el servidor retransmite de vuelta al jugador
 *
 * Los mensajes entre host ↔ jugadores llevan un framing mínimo:
 *   frame = peerId(36 bytes fijos UUID) + payload
 * Para mensajes de texto JSON de señalización se usa el canal de texto WS.
 * Para datos de Minecraft (binarios) se usa el canal binario con framing.
 */

import { createServer } from "http";
import { WebSocketServer } from "ws";
import { randomUUID } from "crypto";

const PORT = parseInt(process.env.PORT || "10000", 10);

// rooms: code → { host: ws, peers: Map<peerId, ws> }
const rooms = new Map();

function makeCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let code = "";
  for (let i = 0; i < 6; i++) code += chars[Math.floor(Math.random() * chars.length)];
  return rooms.has(code) ? makeCode() : code;
}

// --- HTTP server (health check requerido por Render) ---
const httpServer = createServer((req, res) => {
  if (req.url === "/" || req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({
      status: "ok",
      service: "GLauncher Relay",
      rooms: rooms.size,
      uptime: Math.floor(process.uptime())
    }));
  } else {
    res.writeHead(404);
    res.end("Not found");
  }
});

// --- WebSocket server en /relay ---
const wss = new WebSocketServer({ server: httpServer, path: "/relay" });

wss.on("connection", (ws, req) => {
  const url = new URL(req.url, "http://localhost");
  const role = url.searchParams.get("role");

  if (role === "host") {
    handleHost(ws);
  } else if (role === "join") {
    const code = (url.searchParams.get("room") || "").toUpperCase().trim();
    handleJoin(ws, code);
  } else {
    ws.close(1008, "role inválido");
  }
});

// ——— HOST ———————————————————————————————————————————
function handleHost(ws) {
  const code = makeCode();
  const peers = new Map(); // peerId → ws del jugador

  rooms.set(code, { host: ws, peers });
  console.log(`[Relay] Nueva sala: ${code}`);

  // Notificar código al host
  send(ws, { type: "room", code });

  ws.on("message", (data, isBinary) => {
    if (!isBinary) {
      // Señalización JSON del host (ej. ping, cierre voluntario)
      return;
    }
    // Binario: primeros 36 bytes = peerId destino, resto = payload MC
    if (data.length < 37) return;
    const peerId = data.slice(0, 36).toString("utf8");
    const payload = data.slice(36);
    const peerWs = peers.get(peerId);
    if (peerWs && peerWs.readyState === 1) {
      peerWs.send(payload, { binary: true });
    }
  });

  ws.on("close", () => {
    console.log(`[Relay] Host cerró sala ${code}`);
    rooms.delete(code);
    for (const [, peerWs] of peers) {
      peerWs.close(1001, "host desconectado");
    }
  });

  ws.on("error", () => rooms.delete(code));
}

// ——— JUGADOR ————————————————————————————————————————
function handleJoin(ws, code) {
  const room = rooms.get(code);
  if (!room) {
    send(ws, { type: "error", message: "Sala no encontrada: " + code });
    ws.close(1008, "sala no encontrada");
    return;
  }

  const peerId = randomUUID();
  room.peers.set(peerId, ws);
  console.log(`[Relay] Jugador ${peerId.slice(0, 8)} unido a sala ${code}`);

  // Notificar al jugador su peerId
  send(ws, { type: "joined", peerId });

  // Notificar al host que llegó un peer
  if (room.host.readyState === 1) {
    send(room.host, { type: "peer", peerId });
  }

  ws.on("message", (data, isBinary) => {
    const freshRoom = rooms.get(code);
    if (!freshRoom || freshRoom.host.readyState !== 1) return;

    if (isBinary) {
      // Framing: peerId(36) + payload para que el host sepa de quién viene
      const peerBuf = Buffer.from(peerId, "utf8"); // 36 bytes
      const frame = Buffer.concat([peerBuf, data]);
      freshRoom.host.send(frame, { binary: true });
    }
    // mensajes de texto del jugador se ignoran (sólo el host toma decisiones)
  });

  ws.on("close", () => {
    console.log(`[Relay] Jugador ${peerId.slice(0, 8)} salió de sala ${code}`);
    room.peers.delete(peerId);
    if (room.host.readyState === 1) {
      send(room.host, { type: "peer_left", peerId });
    }
  });

  ws.on("error", () => room.peers.delete(peerId));
}

function send(ws, obj) {
  if (ws.readyState === 1) {
    ws.send(JSON.stringify(obj));
  }
}

httpServer.listen(PORT, () => {
  console.log(`[Relay] GLauncher Relay escuchando en puerto ${PORT}`);
  console.log(`[Relay] WebSocket en wss://<host>/relay`);
});
