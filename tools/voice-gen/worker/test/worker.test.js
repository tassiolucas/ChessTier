import assert from "node:assert/strict";
import { test } from "node:test";
import worker from "../src/index.js";
import { parseObjectPath, parseRange } from "../src/routing.js";

const HASH = "a".repeat(64);
const MP3 = new Uint8Array([0, 1, 2, 3, 4, 5, 6, 7, 8, 9]);
const MANIFEST = new TextEncoder().encode('{"schema":1}');

/** Minimal R2 stand-in: get/head with optional {range}, records every key it is asked for. */
function fakeBucket(files, { failWith } = {}) {
  const asked = [];
  const describe = (key, bytes) => ({ size: bytes.length, httpEtag: `"etag-${key.length}"` });
  return {
    asked,
    async head(key) {
      asked.push(key);
      if (failWith) throw failWith;
      const bytes = files[key];
      return bytes ? describe(key, bytes) : null;
    },
    async get(key, options) {
      asked.push(key);
      if (failWith) throw failWith;
      const bytes = files[key];
      if (!bytes) return null;
      let offset = 0;
      let length = bytes.length;
      const r = options?.range;
      if (r) {
        offset = r.suffix !== undefined ? Math.max(0, bytes.length - r.suffix) : r.offset;
        length = r.suffix !== undefined ? bytes.length - offset : Math.min(r.length ?? bytes.length - offset, bytes.length - offset);
      }
      return { ...describe(key, bytes), body: bytes.slice(offset, offset + length), range: r ? { offset, length } : undefined };
    },
  };
}

const files = { [`sarah/1/${HASH}.mp3`]: MP3, "sarah/1/manifest.json": MANIFEST };
const call = (path, init = {}, bucket = fakeBucket(files)) =>
  worker.fetch(new Request(`https://voice.test${path}`, init), { VOICE_BUCKET: bucket });

test("serves an mp3 immutable with the right headers", async () => {
  const res = await call(`/sarah/1/${HASH}.mp3`);
  assert.equal(res.status, 200);
  assert.equal(res.headers.get("Content-Type"), "audio/mpeg");
  assert.equal(res.headers.get("Cache-Control"), "public, max-age=31536000, immutable");
  assert.equal(res.headers.get("Accept-Ranges"), "bytes");
  assert.equal(res.headers.get("Content-Length"), "10");
  assert.ok(res.headers.get("ETag"));
  assert.deepEqual(new Uint8Array(await res.arrayBuffer()), MP3);
});

test("serves the manifest as json with short cache", async () => {
  const res = await call("/sarah/1/manifest.json");
  assert.equal(res.status, 200);
  assert.equal(res.headers.get("Content-Type"), "application/json");
  assert.equal(res.headers.get("Cache-Control"), "public, max-age=300");
});

test("HEAD returns headers and no body", async () => {
  const res = await call(`/sarah/1/${HASH}.mp3`, { method: "HEAD" });
  assert.equal(res.status, 200);
  assert.equal(res.headers.get("Content-Length"), "10");
  assert.equal(await res.text(), "");
});

test("If-None-Match with the current etag gives 304", async () => {
  const first = await call("/sarah/1/manifest.json");
  const etag = first.headers.get("ETag");
  const res = await call("/sarah/1/manifest.json", { headers: { "If-None-Match": etag } });
  assert.equal(res.status, 304);
  assert.equal(res.headers.get("ETag"), etag);
  assert.equal(await res.text(), "");
});

test("If-None-Match with a stale etag gives the full body", async () => {
  const res = await call("/sarah/1/manifest.json", { headers: { "If-None-Match": '"old"' } });
  assert.equal(res.status, 200);
});

test("Range gives 206 with Content-Range", async () => {
  const res = await call(`/sarah/1/${HASH}.mp3`, { headers: { Range: "bytes=2-5" } });
  assert.equal(res.status, 206);
  assert.equal(res.headers.get("Content-Range"), "bytes 2-5/10");
  assert.equal(res.headers.get("Content-Length"), "4");
  assert.deepEqual(new Uint8Array(await res.arrayBuffer()), MP3.slice(2, 6));
});

test("suffix and open-ended ranges", async () => {
  const tail = await call(`/sarah/1/${HASH}.mp3`, { headers: { Range: "bytes=-3" } });
  assert.equal(tail.headers.get("Content-Range"), "bytes 7-9/10");
  const open = await call(`/sarah/1/${HASH}.mp3`, { headers: { Range: "bytes=8-" } });
  assert.equal(open.headers.get("Content-Range"), "bytes 8-9/10");
});

test("a malformed or multi-part Range is ignored", async () => {
  for (const range of ["bytes=0-1,4-5", "items=0-1", "bytes=5-2", "bytes=-"]) {
    const res = await call(`/sarah/1/${HASH}.mp3`, { headers: { Range: range } });
    assert.equal(res.status, 200, range);
  }
});

test("missing object is a clean 404", async () => {
  const res = await call(`/sarah/1/${"b".repeat(64)}.mp3`);
  assert.equal(res.status, 404);
});

test("paths outside the contract are 404 and never reach the bucket", async () => {
  const bad = [
    "/", "/sarah/", "/sarah/1/", "/sarah/1", "/sarah/1/other.json", "/sarah/1/manifest.json/",
    "/Sarah/1/manifest.json", "/sarah/x/manifest.json", "/sarah/01/manifest.json",
    `/sarah/1/${"A".repeat(64)}.mp3`, `/sarah/1/${"a".repeat(63)}.mp3`, `/sarah/1/${HASH}.mp3x`,
    "/sarah%2F1/1/manifest.json",
    "/sarah/1/%6danifest.json", "/sarah//1/manifest.json", "/sarah/1234567890/manifest.json",
  ];
  for (const path of bad) {
    const bucket = fakeBucket(files);
    const res = await call(path, {}, bucket);
    assert.equal(res.status, 404, path);
    assert.deepEqual(bucket.asked, [], path);
  }
});

test("only GET and HEAD are allowed", async () => {
  for (const method of ["POST", "PUT", "DELETE", "PATCH", "OPTIONS"]) {
    const res = await call("/sarah/1/manifest.json", { method });
    assert.equal(res.status, 405, method);
    assert.equal(res.headers.get("Allow"), "GET, HEAD");
  }
});

test("storage failure becomes an uncached 502 without leaking the cause", async () => {
  const res = await call("/sarah/1/manifest.json", {}, fakeBucket(files, { failWith: new Error("secret detail") }));
  assert.equal(res.status, 502);
  assert.equal(res.headers.get("Cache-Control"), "no-store");
  assert.ok(!(await res.text()).includes("secret"));
});

test("routing: key is rebuilt from the validated groups", () => {
  assert.deepEqual(parseObjectPath(`/sarah/2/${HASH}.mp3`)?.key, `sarah/2/${HASH}.mp3`);
  assert.equal(parseObjectPath("/a-b-1/0/manifest.json")?.key, "a-b-1/0/manifest.json");
});

test("routing: parseRange", () => {
  assert.deepEqual(parseRange("bytes=0-0"), { offset: 0, length: 1 });
  assert.equal(parseRange(null), null);
});
