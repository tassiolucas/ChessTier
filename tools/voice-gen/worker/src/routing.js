// Pure request parsing: no I/O, no Workers runtime. Everything the Worker trusts is decided here.

const KEY_PATTERN = /^\/([a-z0-9-]+)\/(\d+)\/(manifest\.json|[0-9a-f]{64}\.mp3)$/;

export const MANIFEST_CACHE = "public, max-age=300";
export const MP3_CACHE = "public, max-age=31536000, immutable";

/**
 * Maps a URL pathname to an R2 object key, or null for anything outside the contract.
 * The returned key is rebuilt from the matched groups, never echoed from the raw input.
 */
export function parseObjectPath(pathname) {
  const match = KEY_PATTERN.exec(pathname);
  if (!match) return null;
  const [, coachId, version, file] = match;
  if (version.length > 9 || (version.length > 1 && version.startsWith("0"))) return null;
  const isManifest = file === "manifest.json";
  return {
    key: `${coachId}/${version}/${file}`,
    contentType: isManifest ? "application/json" : "audio/mpeg",
    cacheControl: isManifest ? MANIFEST_CACHE : MP3_CACHE,
  };
}

/** Single byte range only ("bytes=a-b", "bytes=a-", "bytes=-n"); anything else means "ignore Range". */
export function parseRange(header) {
  if (!header) return null;
  const match = /^bytes=(\d*)-(\d*)$/.exec(header.trim());
  if (!match) return null;
  const [, start, end] = match;
  if (start === "" && end === "") return null;
  if (start === "") return end === "0" ? null : { suffix: Number(end) };
  const offset = Number(start);
  if (end === "") return { offset };
  const last = Number(end);
  if (last < offset) return null;
  return { offset, length: last - offset + 1 };
}

/** Normalises an If-None-Match header into bare etag values; "*" is kept as "*". */
export function parseEtagList(header) {
  if (!header) return [];
  return header
    .split(",")
    .map((part) => part.trim().replace(/^W\//, "").replace(/^"|"$/g, ""))
    .filter((part) => part.length > 0);
}

export function matchesEtag(header, etag) {
  const wanted = parseEtagList(header);
  const bare = etag.replace(/^W\//, "").replace(/^"|"$/g, "");
  return wanted.includes("*") || wanted.includes(bare);
}
