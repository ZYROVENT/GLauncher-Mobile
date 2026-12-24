/**
 * GLauncher Music API
 *
 * El dispositivo no habla con YouTube: pide el audio a este servidor y aquí se
 * resuelve y se reenvía el stream (con soporte de Range, que es lo que necesita
 * ExoPlayer para buscar dentro de la canción).
 *
 * Endpoints:
 *   GET /health
 *   GET /api/music/search?q=bad%20bunny&limit=20
 *   GET /api/music/resolve?id=VIDEO_ID
 *   GET /api/music/track/VIDEO_ID
 *   GET /api/music/stream/VIDEO_ID      (audio proxeado, acepta Range)
 *   GET /api/music/stream?id=VIDEO_ID
 */

import express from "express";
import { Readable } from "node:stream";
import { pipeline } from "node:stream/promises";
import { ApiError, resolveAudio, search } from "./youtube.js";
import { parseRangeHeader } from "./range.js";

const PORT = Number(process.env.PORT || 8787);
const PUBLIC_BASE = String(process.env.PUBLIC_BASE_URL || "").replace(/\/+$/, "");
const VERSION = "1.0.0";

const AGENTE_AUDIO =
  "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Mobile Safari/537.36";

const app = express();
app.disable("x-powered-by");

app.use((req, res, next) => {
  res.set("Access-Control-Allow-Origin", "*");
  res.set("Access-Control-Allow-Headers", "Range, Content-Type, Accept, Authorization");
  res.set("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
  res.set("Access-Control-Expose-Headers", "Content-Range, Content-Length, Accept-Ranges");
  if (req.method === "OPTIONS") return res.sendStatus(204);
  next();
});

app.use((req, res, next) => {
  const started = Date.now();
  res.on("finish", () => {
    console.log(`${req.method} ${req.originalUrl} -> ${res.statusCode} (${Date.now() - started} ms)`);
  });
  next();
});

function baseUrl(req) {
  if (PUBLIC_BASE) return PUBLIC_BASE;
  return `${req.protocol}://${req.get("host")}`;
}

function videoIdOf(req) {
  const raw = req.params.id || req.query.id || req.query.v || "";
  return String(raw).replace(/\.(m4a|mp3|webm|aac)$/i, "");
}

app.get("/health", (req, res) => {
  res.json({
    ok: true,
    service: "glauncher-music-api",
    version: VERSION,
    uptime: Math.round(process.uptime()),
  });
});

app.get("/api/music/search", async (req, res, next) => {
  try {
    const limit = Math.min(Math.max(Number(req.query.limit) || 20, 1), 40);
    const tracks = await search(req.query.q, limit);
    res.json({ count: tracks.length, tracks });
  } catch (error) {
    next(error);
  }
});

app.get("/api/music/resolve", async (req, res, next) => {
  try {
    const id = videoIdOf(req);
    const track = await resolveAudio(id, { force: req.query.force === "1" });
    res.json({ ...track, streamUrl: `${baseUrl(req)}/api/music/stream/${id}` });
  } catch (error) {
    next(error);
  }
});

app.get("/api/music/track/:id", async (req, res, next) => {
  try {
    const id = videoIdOf(req);
    const track = await resolveAudio(id);
    res.json({
      id: track.videoId,
      title: track.title,
      author: track.author,
      duration: track.duration,
      mimeType: track.mimeType,
      bitrate: track.bitrate,
      streamUrl: `${baseUrl(req)}/api/music/stream/${id}`,
    });
  } catch (error) {
    next(error);
  }
});

/**
 * googlevideo rechaza rangos abiertos (`bytes=0-`) y peticiones de más de ~1 MB,
 * así que se piden trozos cerrados de este tamaño y se encadenan.
 */
const CHUNK_BYTES = 1000 * 1000;
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** Abre la URL de googlevideo con un rango cerrado. */
function openUpstream(track, start, end) {
  return fetch(track.url, {
    headers: {
      Range: `bytes=${start}-${end}`,
      "User-Agent": AGENTE_AUDIO,
      Referer: "https://www.youtube.com/",
      Origin: "https://www.youtube.com",
    },
    redirect: "follow",
  });
}

/**
 * Pide un trozo con reintentos: si la URL caducó (403) se resuelve otra vez y
 * si YouTube limita las peticiones se espera un poco antes de insistir.
 */
async function openChunk(track, videoId, start, end) {
  let lastStatus = 0;
  for (let attempt = 0; attempt < 3; attempt += 1) {
    if (attempt > 0) {
      await sleep(400 * attempt);
      const fresh = await resolveAudio(videoId, { force: true });
      track.url = fresh.url;
    }
    const upstream = await openUpstream(track, start, end);
    if (upstream.status === 403 || upstream.status === 410 || upstream.status === 429) {
      lastStatus = upstream.status;
      await upstream.body?.cancel().catch(() => {});
      continue;
    }
    if (upstream.status !== 206 && upstream.status !== 200) {
      const status = upstream.status;
      await upstream.body?.cancel().catch(() => {});
      throw new ApiError(502, "upstream_failed", `googlevideo respondió ${status}`);
    }
    return upstream;
  }
  throw new ApiError(502, "upstream_failed", `googlevideo respondió ${lastStatus || 403}`);
}

/** Descubre el tamaño del audio pidiendo el primer byte. */
async function probeTotal(track) {
  const upstream = await openUpstream(track, 0, 0);
  if (upstream.status !== 206 && upstream.status !== 200) {
    await upstream.body?.cancel().catch(() => {});
    throw new ApiError(502, "upstream_failed", `googlevideo respondió ${upstream.status}`);
  }
  const contentRange = upstream.headers.get("content-range");
  await upstream.body?.cancel().catch(() => {});
  return Number(contentRange?.split("/")[1] || upstream.headers.get("content-length") || 0);
}

/** Escribe un trozo respetando la contrapresión del cliente. */
async function writeChunk(res, upstream) {
  try {
    await pipeline(Readable.fromWeb(upstream.body), res, { end: false });
    return true;
  } catch {
    return false;
  }
}

async function streamHandler(req, res, next) {
  try {
    const id = videoIdOf(req);
    const track = await resolveAudio(id);

    // Modo por defecto: 302 a la URL ya resuelta. Es instantáneo, no gasta
    // ancho de banda del servidor y ExoPlayer la sigue sin problema.
    // Con `?proxy=1` el servidor reenvía los bytes él mismo (ver README: YouTube
    // limita a ~1 MB por URL y el proxy puede cortarse en canciones largas).
    if (req.query.proxy !== "1") {
      res.set("Cache-Control", "no-store");
      return res.redirect(track.url);
    }

    // El propio JSON de YouTube trae el tamaño; solo se sondea si no viniera.
    const total = track.contentLength > 0
      ? track.contentLength
      : await probeTotal(track).catch(async () => {
          const fresh = await resolveAudio(id, { force: true });
          track.url = fresh.url;
          return probeTotal(track);
        });

    const requested = parseRangeHeader(req.headers.range, total);
    if (requested?.invalid) {
      res.status(416).set("Content-Range", `bytes */${total}`);
      return res.end();
    }

    const start = requested ? requested.start : 0;
    const end = requested ? requested.end : total - 1;

    if (req.method === "HEAD") {
      res.status(requested ? 206 : 200);
      res.set({
        "Content-Type": track.mimeType,
        "Accept-Ranges": "bytes",
        "Content-Length": String(end - start + 1),
        "X-Audio-Container": track.container,
      });
      if (requested) res.set("Content-Range", `bytes ${start}-${end}/${total}`);
      return res.end();
    }

    // El primer trozo se pide ANTES de enviar cabeceras: si YouTube lo rechaza
    // todavía se puede responder con una redirección limpia a la URL directa,
    // que ExoPlayer sigue sin problema.
    let first;
    try {
      first = await openChunk(track, id, start, Math.min(start + CHUNK_BYTES - 1, end));
    } catch (error) {
      const fresh = await resolveAudio(id, { force: true }).catch(() => track);
      console.warn(`proxy no disponible (${error.message}); redirigiendo a googlevideo`);
      res.status(302).set("Cache-Control", "no-store");
      return res.redirect(fresh.url);
    }

    res.status(requested ? 206 : 200);
    res.set({
      "Content-Type": track.mimeType,
      "Accept-Ranges": "bytes",
      "Content-Length": String(end - start + 1),
      "Cache-Control": "public, max-age=3600",
      "X-Audio-Container": track.container,
    });
    if (requested) res.set("Content-Range", `bytes ${start}-${end}/${total}`);
    res.flushHeaders();

    let position = start;
    let upstream = first;
    while (position <= end) {
      if (res.destroyed) return;
      const chunkEnd = Math.min(position + CHUNK_BYTES - 1, end);
      if (!upstream) {
        upstream = await openChunk(track, id, position, chunkEnd).catch(() => null);
        if (!upstream) {
          // Ya se enviaron bytes: no se puede redirigir, se corta la conexión
          // para que el reproductor vuelva a pedir desde donde iba.
          console.warn("proxy interrumpido a mitad del audio");
          return res.destroy();
        }
      }

      const moved = await writeChunk(res, upstream);
      upstream = null;
      if (!moved) return;
      position = chunkEnd + 1;
    }

    return res.end();
  } catch (error) {
    next(error);
  }
}

app.get("/api/music/stream/:id", streamHandler);
app.get("/api/music/stream", streamHandler);

app.use((req, res) => {
  res.status(404).json({ error: "not_found", path: req.originalUrl });
});

app.use((error, req, res, _next) => {
  const status = error instanceof ApiError ? error.status : 500;
  const code = error instanceof ApiError ? error.code : "internal_error";
  if (status >= 500) console.error(`${code}:`, error.message);
  if (res.headersSent) return res.destroy();
  res.status(status).json({ error: code, message: error.message });
});

const server = app.listen(PORT, () => {
  console.log(`GLauncher Music API v${VERSION} escuchando en http://localhost:${PORT}`);
  console.log("  GET /api/music/search?q=...");
  console.log("  GET /api/music/stream/VIDEO_ID");
});

for (const signal of ["SIGINT", "SIGTERM"]) {
  process.on(signal, () => {
    console.log(`\n${signal}: cerrando...`);
    server.close(() => process.exit(0));
  });
}
