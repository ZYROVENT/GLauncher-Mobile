/**
 * Interpreta `Range: bytes=...` contra el tamaño real del audio.
 *
 * Devuelve `{ start, end }`, `null` si no hay rango (se sirve todo) o
 * `{ invalid: true }` si el rango no se puede satisfacer (HTTP 416).
 *
 * @param {string | undefined} header
 * @param {number} total
 */
export function parseRangeHeader(header, total) {
  if (!header) return null;
  const match = /^bytes=(\d*)-(\d*)$/.exec(String(header).trim());
  if (!match) return null;

  const hasStart = match[1] !== "";
  const hasEnd = match[2] !== "";
  if (!hasStart && !hasEnd) return null;

  let start;
  let end;
  if (!hasStart) {
    // bytes=-N  => últimos N bytes
    const suffix = Number(match[2]);
    if (suffix <= 0) return { invalid: true };
    start = Math.max(0, total - suffix);
    end = total - 1;
  } else {
    start = Number(match[1]);
    end = hasEnd ? Math.min(Number(match[2]), total - 1) : total - 1;
  }

  if (!Number.isFinite(start) || !Number.isFinite(end) || start > end || start >= total) {
    return { invalid: true };
  }
  return { start, end };
}
