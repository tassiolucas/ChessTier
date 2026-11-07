// Read-only Worker in front of the voice pack bucket (binding VOICE_BUCKET).
import { matchesEtag, parseObjectPath, parseRange } from "./routing.js";

const SECURITY_HEADERS = { "X-Content-Type-Options": "nosniff" };

function plain(status, text, extra = {}) {
  return new Response(text, {
    status,
    headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "public, max-age=60", ...SECURITY_HEADERS, ...extra },
  });
}

function objectHeaders(route, object) {
  return {
    "Content-Type": route.contentType,
    "Cache-Control": route.cacheControl,
    ETag: object.httpEtag,
    "Accept-Ranges": "bytes",
    ...SECURITY_HEADERS,
  };
}

function rangeResponse(route, object, requested) {
  const offset = object.range?.offset ?? 0;
  const length = object.range?.length ?? object.size - offset;
  const headers = {
    ...objectHeaders(route, object),
    "Content-Length": String(length),
    "Content-Range": `bytes ${offset}-${offset + length - 1}/${object.size}`,
  };
  return new Response(object.body, { status: 206, headers });
}

async function serve(request, env, route) {
  const wantsBody = request.method === "GET";
  const ifNoneMatch = request.headers.get("If-None-Match");
  const range = wantsBody ? parseRange(request.headers.get("Range")) : null;

  const object = wantsBody
    ? await env.VOICE_BUCKET.get(route.key, range ? { range } : undefined)
    : await env.VOICE_BUCKET.head(route.key);
  if (object === null) return plain(404, "Not found");

  if (ifNoneMatch && matchesEtag(ifNoneMatch, object.httpEtag)) {
    return new Response(null, { status: 304, headers: objectHeaders(route, object) });
  }
  if (!wantsBody) {
    return new Response(null, { status: 200, headers: { ...objectHeaders(route, object), "Content-Length": String(object.size) } });
  }
  if (range) return rangeResponse(route, object, range);
  return new Response(object.body, { status: 200, headers: { ...objectHeaders(route, object), "Content-Length": String(object.size) } });
}

export default {
  async fetch(request, env) {
    if (request.method !== "GET" && request.method !== "HEAD") {
      return plain(405, "Method not allowed", { Allow: "GET, HEAD" });
    }
    const route = parseObjectPath(new URL(request.url).pathname);
    if (!route) return plain(404, "Not found");
    try {
      return await serve(request, env, route);
    } catch {
      return plain(502, "Storage unavailable", { "Cache-Control": "no-store" });
    }
  },
};
