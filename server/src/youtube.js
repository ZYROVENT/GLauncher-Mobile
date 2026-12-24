/**
 * Resolución de audio de YouTube para GLauncher.
 *
 * Se habla con la API interna `youtubei` usando clientes móviles (iOS y
 * Android): devuelven las URLs de `googlevideo` ya firmadas, sin `signatureCipher`
 * y sin descargar ningún archivo.
 *
 * El cliente WEB sí devuelve firmas cifradas, por eso no se usa para resolver;
 * solo para buscar, donde no hace falta firmar nada.
 */

const API_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8";
const PLAYER_URL = `https://www.youtube.com/youtubei/v1/player?key=${API_KEY}&prettyPrint=false`;
const SEARCH_URL = `https://www.youtube.com/youtubei/v1/search?key=${API_KEY}&prettyPrint=false`;

const TTL_MS = 20 * 60 * 1000;
const MAX_BITRATE = 192_000;
const REQUEST_TIMEOUT_MS = 15_000;

/** Error con código HTTP para devolver algo útil al cliente. */
export class ApiError extends Error {
  constructor(status, code, details) {
    super(details || code);
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

/**
 * Clientes que entregan URLs directas. Se prueban en orden: si YouTube rechaza
 * uno, se pasa al siguiente.
 */
const CLIENTS = [
  {
    name: "IOS",
    version: "20.10.4",
    userAgent:
      "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
    device:
      '"deviceModel":"iPhone16,2","osName":"iPhone","osVersion":"18.3.2.22D82"',
  },
  {
    name: "ANDROID",
    version: "20.10.38",
    userAgent: "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip",
    device:
      '"androidSdkVersion":30,"osName":"Android","osVersion":"11"',
  },
];

const cache = new Map(); // videoId -> { track, expires }

export function clearCache(videoId) {
  if (videoId) cache.delete(videoId);
  else cache.clear();
}

function playerBody(videoId, client) {
  return JSON.stringify({
    context: {
      client: {
        clientName: client.name,
        clientVersion: client.version,
        hl: "es",
        gl: "ES",
        ...JSON.parse(`{${client.device}}`),
      },
    },
    videoId,
    contentCheckOk: true,
    racyCheckOk: true,
  });
}

async function postJson(url, body, userAgent) {
  const response = await fetch(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "User-Agent": userAgent,
    },
    body,
    signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
  });
  const text = await response.text();
  if (!response.ok) {
    throw new ApiError(502, "youtube_http", `YouTube respondió ${response.status}`);
  }
  try {
    return JSON.parse(text);
  } catch {
    throw new ApiError(502, "youtube_json", "YouTube devolvió una respuesta ilegible");
  }
}

/**
 * Devuelve la mejor pista de audio del vídeo.
 *
 * Prefiere AAC en MP4 (lo reproduce cualquier Android) y, si no hay, Opus.
 *
 * @param {string} videoId
 * @param {{ force?: boolean, signal?: AbortSignal }} [options]
 * @returns {Promise<{ videoId: string, title: string, author: string,
 *   duration: number, url: string, mimeType: string, container: string,
 *   bitrate: number, isOpus: boolean, expiresAt: number }>}
 */
export async function resolveAudio(videoId, { force = false } = {}) {
  if (!/^[A-Za-z0-9_-]{11}$/.test(videoId)) {
    throw new ApiError(400, "invalid_id", "El id del vídeo no es válido");
  }
  if (force) cache.delete(videoId);

  const hit = cache.get(videoId);
  if (hit && hit.expiresAt > Date.now()) return hit.track;

  let lastError = null;
  for (const client of CLIENTS) {
    try {
      const track = await resolveWith(client, videoId);
      cache.set(videoId, { track, expiresAt: Date.now() + TTL_MS });
      return track;
    } catch (error) {
      lastError = error;
    }
  }
  if (lastError instanceof ApiError) throw lastError;
  throw new ApiError(502, "no_audio", "YouTube no devolvió audio para este vídeo");
}

async function resolveWith(client, videoId) {
  const json = await postJson(
    PLAYER_URL,
    playerBody(videoId, client),
    client.userAgent,
  );

  const status = json?.playabilityStatus?.status ?? "";
  if (status !== "OK") {
    const reason = json?.playabilityStatus?.reason || `YouTube rechazó el vídeo (${status || "sin estado"})`;
    throw new ApiError(422, "not_playable", reason);
  }

  const formats = json?.streamingData?.adaptiveFormats ?? [];
  const audios = formats.filter(
    (format) =>
      String(format.mimeType || "").startsWith("audio/") &&
      String(format.url || "").startsWith("http"),
  );
  if (audios.length === 0) {
    throw new ApiError(422, "no_audio", "YouTube no devolvió audio para este vídeo");
  }

  const chosen = choose(audios);
  const mimeType = String(chosen.mimeType || "").split(";")[0];
  const details = json?.videoDetails ?? {};

  return {
    videoId,
    title: details.title || "",
    author: details.author || "",
    duration: Number(details.lengthSeconds || 0) || Math.round(Number(chosen.approxDurationMs || 0) / 1000),
    url: chosen.url,
    mimeType: mimeType || "audio/mp4",
    container: mimeType.includes("mp4") ? "m4a" : "webm",
    bitrate: Number(chosen.bitrate || 0),
    contentLength: Number(chosen.contentLength || 0),
    isOpus: /opus|webm/i.test(chosen.mimeType || ""),
    expiresAt: Date.now() + TTL_MS,
  };
}

function choose(audios) {
  const isMp4 = (format) => /mp4/i.test(format.mimeType || "");
  const bitrate = (format) => Number(format.bitrate || 0);
  const sorted = [...audios].sort(
    (a, b) => Number(isMp4(b)) - Number(isMp4(a)) || Math.min(bitrate(b), MAX_BITRATE) - Math.min(bitrate(a), MAX_BITRATE),
  );
  return sorted.find((format) => isMp4(format) && bitrate(format) > 0 && bitrate(format) <= MAX_BITRATE) ?? sorted[0];
}

/**
 * Busca vídeos en YouTube.
 * @param {string} query
 * @param {number} [limit]
 */
export async function search(query, limit = 20) {
  const clean = String(query || "").trim();
  if (!clean) throw new ApiError(400, "empty_query", "Falta el texto a buscar");

  const body = JSON.stringify({
    context: {
      client: { clientName: "WEB", clientVersion: "2.20240726.00.00", hl: "es", gl: "ES" },
    },
    query: clean,
  });

  const json = await postJson(
    SEARCH_URL,
    body,
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36",
  );

  const renderers = [];
  collectVideoRenderers(json, renderers);

  const seen = new Set();
  const tracks = [];
  for (const renderer of renderers) {
    const id = renderer?.videoId;
    if (typeof id !== "string" || id.length !== 11 || seen.has(id)) continue;
    seen.add(id);
    const title = runsText(renderer.title) || "Sin título";
    const author =
      runsText(renderer.ownerText) ||
      runsText(renderer.longBylineText) ||
      runsText(renderer.shortBylineText) ||
      "YouTube";
    const seconds = parseClock(renderer?.lengthText?.simpleText);
    tracks.push({
      id,
      title,
      author,
      duration: seconds,
      thumbnail: `https://i.ytimg.com/vi/${id}/mqdefault.jpg`,
    });
    if (tracks.length >= limit) break;
  }
  return tracks;
}

function runsText(node) {
  if (!node) return "";
  if (Array.isArray(node.runs) && node.runs.length > 0) return node.runs[0].text || "";
  return node.simpleText || "";
}

function collectVideoRenderers(node, out) {
  if (!node || typeof node !== "object") return;
  if (Array.isArray(node)) {
    for (const item of node) collectVideoRenderers(item, out);
    return;
  }
  if (node.videoRenderer) out.push(node.videoRenderer);
  for (const value of Object.values(node)) collectVideoRenderers(value, out);
}

function parseClock(text) {
  if (typeof text !== "string") return 0;
  const parts = text.split(":").map((part) => Number(part));
  if (parts.some((part) => !Number.isFinite(part))) return 0;
  return parts.reduce((total, part) => total * 60 + part, 0);
}
